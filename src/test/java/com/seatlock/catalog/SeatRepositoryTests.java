package com.seatlock.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.seatlock.TestcontainersConfiguration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest
@Import(TestcontainersConfiguration.class)
class SeatRepositoryTests {

    private static final Instant STARTS_AT = Instant.parse("2027-01-15T13:30:00Z");

    @Autowired VenueRepository venues;
    @Autowired EventRepository events;
    @Autowired SeatRepository seats;
    @Autowired TestEntityManager entityManager;

    private Venue venue;
    private Event event;

    @BeforeEach
    void createEvent() {
        venue = venues.save(new Venue("City Hall", "Pune"));
        event = events.save(newEvent("Jazz Night"));
    }

    @Test
    void savesAndReadsBackASeat() {
        seats.save(new Seat(event, "Stalls", "A", "12A", 50_000));
        writeAndForget();

        List<Seat> found = seats.findByEventId(event.getId());

        assertThat(found).hasSize(1);
        Seat seat = found.get(0);
        assertThat(seat.getSection()).isEqualTo("Stalls");
        assertThat(seat.getRowLabel()).isEqualTo("A");
        assertThat(seat.getSeatNumber()).isEqualTo("12A");
        assertThat(seat.getPriceCents()).isEqualTo(50_000);
        assertThat(seat.getStatus()).isEqualTo(SeatStatus.AVAILABLE);
        assertThat(seat.getVersion()).isZero();
        assertThat(seat.getEvent().getStartsAt()).isEqualTo(STARTS_AT);
        assertThat(seat.getEvent().getVenue().getCity()).isEqualTo("Pune");
    }

    @Test
    void findsOnlySeatsForTheRequestedEvent() {
        Event otherEvent = events.save(newEvent("Comedy Night"));
        seats.save(new Seat(event, "Stalls", "A", "1", 50_000));
        seats.save(new Seat(event, "Stalls", "A", "2", 50_000));
        seats.save(new Seat(otherEvent, "Stalls", "A", "1", 50_000));
        writeAndForget();

        assertThat(seats.findByEventId(event.getId()))
                .extracting(Seat::getSeatNumber)
                .containsExactlyInAnyOrder("1", "2");
    }

    @Test
    void databaseRejectsTheSameSeatTwice() {
        seats.saveAndFlush(new Seat(event, "Stalls", "A", "1", 50_000));

        assertThatThrownBy(() -> seats.saveAndFlush(new Seat(event, "Stalls", "A", "1", 50_000)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("seats_event_id_section_row_label_seat_number_key");
    }

    private Event newEvent(String name) {
        return new Event(venue, name, STARTS_AT, EventStatus.ON_SALE, "INR");
    }

    /** Sends pending SQL and empties Hibernate's memory, so later reads come from the database. */
    private void writeAndForget() {
        entityManager.flush();
        entityManager.clear();
    }
}
