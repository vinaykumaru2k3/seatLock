package com.seatlock.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import tools.jackson.databind.json.JsonMapper;

/** Pins the JSON that clients depend on. A failure here means an API change, not just a refactoring. */
@JsonTest
class CatalogResponseTests {

    @Autowired JsonMapper json;

    private final Venue venue = new Venue("City Hall", "Pune");
    private final Event event = new Event(
            venue, "Jazz Night", Instant.parse("2027-01-15T13:30:00Z"), EventStatus.ON_SALE, "INR");

    @Test
    void eventJsonIncludesVenueDetailsAndNothingElse() {
        assertThat(json.readTree(json.writeValueAsString(EventResponse.from(event))))
                .isEqualTo(json.readTree("""
                        {
                          "id": null,
                          "name": "Jazz Night",
                          "venueName": "City Hall",
                          "city": "Pune",
                          "startsAt": "2027-01-15T13:30:00Z",
                          "status": "ON_SALE",
                          "currency": "INR"
                        }
                        """));
    }

    @Test
    void seatJsonHidesTheVersion() {
        Seat seat = new Seat(event, "Stalls", "A", "12A", 50_000);

        assertThat(json.readTree(json.writeValueAsString(SeatResponse.from(seat))))
                .isEqualTo(json.readTree("""
                        {
                          "id": null,
                          "section": "Stalls",
                          "rowLabel": "A",
                          "seatNumber": "12A",
                          "status": "AVAILABLE",
                          "priceCents": 50000
                        }
                        """));
    }
}
