package com.seatlock.catalog;

import com.seatlock.platform.web.PageResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public catalogue endpoints. Only HTTP lives here: reading parameters and choosing the URL.
 * The rules (what visitors may see, ordering, conversion to DTOs) live in {@link CatalogService}.
 */
@RestController
@RequestMapping("/api/v1/events")
class EventController {

    static final int MAX_PAGE_SIZE = 100;

    private final CatalogService catalog;

    EventController(CatalogService catalog) {
        this.catalog = catalog;
    }

    /**
     * {@code GET /api/v1/events?city=Pune&from=2027-01-01T00:00:00Z&to=2027-02-01T00:00:00Z&page=0&size=20}
     *
     * <p>We take {@code page} and {@code size} instead of Spring's {@code Pageable}, because
     * {@code Pageable} would also let the client sort by any field, including unindexed ones.
     * {@code from} and {@code to} are full instants with a time zone ({@code Z} = UTC), so "which day"
     * never depends on the server's time zone.
     */
    @GetMapping
    PageResponse<EventResponse> listEvents(
            @RequestParam(required = false) String city,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(MAX_PAGE_SIZE) int size) {
        return catalog.findEvents(city, from, to, page, size);
    }

    /**
     * {@code GET /api/v1/events/42/seats}: every seat of the event with its status.
     *
     * <p>Not paged: the client draws the whole seat map at once, and a venue's size limits the list.
     */
    @GetMapping("/{eventId}/seats")
    EventSeatsResponse listSeats(@PathVariable long eventId) {
        return catalog.findSeats(eventId);
    }
}
