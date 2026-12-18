package com.seatlock.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import com.seatlock.TestcontainersConfiguration;
import jakarta.persistence.EntityManagerFactory;
import java.time.Instant;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * Calls the real endpoints (controller, service, repository, PostgreSQL) and checks the JSON.
 *
 * <p>Hibernate statistics are switched on so one test can count the SQL statements a request runs.
 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class EventCatalogApiTests {

    private static final MediaType PROBLEM_JSON = MediaType.APPLICATION_PROBLEM_JSON;

    @Autowired MockMvcTester mvc;
    @Autowired VenueRepository venues;
    @Autowired EventRepository events;
    @Autowired SeatRepository seats;
    @Autowired EntityManagerFactory entityManagerFactory;

    private Venue cityHall;
    private Venue arena;
    private Event jazz;
    private Event draft;

    /** Every test starts from the same small catalogue. Children are deleted before parents (foreign keys). */
    @BeforeEach
    void createCatalogue() {
        seats.deleteAllInBatch();
        events.deleteAllInBatch();
        venues.deleteAllInBatch();

        cityHall = venues.save(new Venue("City Hall", "Pune"));
        arena = venues.save(new Venue("Riverside Arena", "Mumbai"));
        jazz = events.save(new Event(cityHall, "Jazz Night", at("2027-01-15T13:30:00Z"), EventStatus.ON_SALE, "INR"));
        events.save(new Event(arena, "Rock Festival", at("2027-01-22T12:00:00Z"), EventStatus.ON_SALE, "INR"));
        events.save(new Event(arena, "Cancelled Gig", at("2027-01-29T15:00:00Z"), EventStatus.CANCELLED, "INR"));
        draft = events.save(new Event(cityHall, "Secret Show", at("2027-01-10T10:00:00Z"), EventStatus.DRAFT, "INR"));
    }

    @Test
    void listsVisibleEventsEarliestFirstWithVenueDetails() {
        assertThat(mvc.get().uri("/api/v1/events"))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {
                          "content": [
                            { "name": "Jazz Night",    "venueName": "City Hall",       "city": "Pune",   "status": "ON_SALE" },
                            { "name": "Rock Festival", "venueName": "Riverside Arena", "city": "Mumbai", "status": "ON_SALE" },
                            { "name": "Cancelled Gig", "venueName": "Riverside Arena", "city": "Mumbai", "status": "CANCELLED" }
                          ],
                          "page": 0,
                          "size": 20,
                          "totalElements": 3,
                          "totalPages": 1
                        }
                        """);
    }

    @Test
    void filtersByCityIgnoringCase() {
        assertThat(mvc.get().uri("/api/v1/events?city=pune"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.content[*].name").asArray().containsExactly("Jazz Night");
    }

    @Test
    void fromIsInclusiveAndToIsExclusive() {
        assertThat(mvc.get().uri("/api/v1/events?from=2027-01-15T13:30:00Z&to=2027-01-29T15:00:00Z"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.content[*].name").asArray().containsExactly("Jazz Night", "Rock Festival");
    }

    /**
     * Five events, two pages of 2 requested, page 1 asked for. Two events start at the same moment, so
     * only the id tie-breaker decides their order. The request must run exactly 2 SQL statements: the page
     * (with venues joined in) and the count. Without the entity graph it would be 4: one more per venue.
     */
    @Test
    void pageOneHasStableOrderAndRunsNoExtraQueriesForVenues() {
        events.deleteAllInBatch();
        Instant sameTime = at("2027-03-01T12:00:00Z");
        for (int i = 1; i <= 5; i++) {
            Venue venue = venues.save(new Venue("Venue " + i, "City " + i));
            Instant startsAt = (i == 3 || i == 4) ? sameTime : at("2027-0" + i + "-01T09:00:00Z");
            events.save(new Event(venue, "Event " + i, startsAt, EventStatus.ON_SALE, "INR"));
        }
        // Start order: Event 1 (Jan), Event 2 (Feb), Event 3 and Event 4 (both 1 Mar, by id), Event 5 (May).
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        assertThat(mvc.get().uri("/api/v1/events?page=1&size=2"))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {
                          "content": [
                            { "name": "Event 3", "venueName": "Venue 3" },
                            { "name": "Event 4", "venueName": "Venue 4" }
                          ],
                          "page": 1, "size": 2, "totalElements": 5, "totalPages": 3
                        }
                        """);
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
    }

    @Test
    void rejectsPageSizeAboveTheMaximum() {
        assertThat(mvc.get().uri("/api/v1/events?size=101"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentTypeCompatibleWith(PROBLEM_JSON)
                .bodyJson()
                .isLenientlyEqualTo("""
                        { "status": 400, "code": "VALIDATION_FAILED", "detail": "size: must be less than or equal to 100" }
                        """);
    }

    @Test
    void rejectsFromThatIsNotBeforeTo() {
        assertThat(mvc.get().uri("/api/v1/events?from=2027-02-01T00:00:00Z&to=2027-01-01T00:00:00Z"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentTypeCompatibleWith(PROBLEM_JSON)
                .bodyJson()
                .extractingPath("$.code").isEqualTo("INVALID_DATE_RANGE");
    }

    /** Spring's own error for a value it can't convert still gets our shape and a code. */
    @Test
    void rejectsADateThatIsNotAnInstant() {
        assertThat(mvc.get().uri("/api/v1/events?from=tomorrow"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentTypeCompatibleWith(PROBLEM_JSON)
                .bodyJson()
                .extractingPath("$.code").isEqualTo("BAD_REQUEST");
    }

    @Test
    void returnsTheSeatMapInIdOrderWithoutTheVersion() {
        seats.save(new Seat(jazz, "Stalls", "A", "1", 150_000));
        seats.save(new Seat(jazz, "Stalls", "A", "2", 150_000));
        seats.save(new Seat(jazz, "Balcony", "A", "1", 80_000));

        var json = assertThat(mvc.get().uri("/api/v1/events/{id}/seats", jazz.getId()))
                .hasStatusOk()
                .bodyJson();
        json.extractingPath("$.eventId").isEqualTo(jazz.getId().intValue());
        json.extractingPath("$.seats[*].section").asArray().containsExactly("Stalls", "Stalls", "Balcony");
        json.extractingPath("$.seats[*].seatNumber").asArray().containsExactly("1", "2", "1");
        json.extractingPath("$.seats[0].status").isEqualTo("AVAILABLE");
        json.doesNotHavePath("$.seats[0].version");
    }

    @Test
    void unknownEventIsA404Problem() {
        assertThat(mvc.get().uri("/api/v1/events/{id}/seats", 999_999))
                .hasStatus(HttpStatus.NOT_FOUND)
                .hasContentTypeCompatibleWith(PROBLEM_JSON)
                .bodyJson()
                .isLenientlyEqualTo("""
                        { "status": 404, "code": "EVENT_NOT_FOUND", "detail": "Event 999999 does not exist." }
                        """);
    }

    /** A draft answers exactly like a missing event, so its existence doesn't leak. */
    @Test
    void draftEventSeatsAreHiddenAs404() {
        assertThat(mvc.get().uri("/api/v1/events/{id}/seats", draft.getId()))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .extractingPath("$.code").isEqualTo("EVENT_NOT_FOUND");
    }

    private static Instant at(String instant) {
        return Instant.parse(instant);
    }
}
