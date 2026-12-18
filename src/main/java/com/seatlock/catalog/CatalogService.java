package com.seatlock.catalog;

import static com.seatlock.catalog.EventSpecifications.inCity;
import static com.seatlock.catalog.EventSpecifications.startingBefore;
import static com.seatlock.catalog.EventSpecifications.startingFrom;
import static com.seatlock.catalog.EventSpecifications.visibleToVisitors;

import com.seatlock.platform.web.ApiException;
import com.seatlock.platform.web.PageResponse;
import java.time.Instant;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-only catalogue queries.
 *
 * <p>Entities are converted to DTOs <em>inside</em> this class, while the transaction is still open.
 * With {@code open-in-view: false}, touching a lazy field such as {@code event.getVenue()} after the
 * method returns would fail, so no entity is allowed to leave.
 */
@Service
@Transactional(readOnly = true)
public class CatalogService {

    /**
     * Earliest event first; the id breaks ties. Without the tie-breaker, two events at the same time could
     * swap places between requests, and one of them could appear on both page 0 and page 1.
     */
    private static final Sort EVENT_ORDER = Sort.by("startsAt", "id");

    private final EventRepository events;
    private final SeatRepository seats;

    CatalogService(EventRepository events, SeatRepository seats) {
        this.events = events;
        this.seats = seats;
    }

    public PageResponse<EventResponse> findEvents(String city, Instant from, Instant to, int page, int size) {
        if (from != null && to != null && !from.isBefore(to)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE", "'from' must be before 'to'.");
        }
        var filter = visibleToVisitors()
                .and(inCity(city))
                .and(startingFrom(from))
                .and(startingBefore(to));
        return PageResponse.from(events.findAll(filter, PageRequest.of(page, size, EVENT_ORDER)), EventResponse::from);
    }

    public EventSeatsResponse findSeats(long eventId) {
        Event event = events.findById(eventId)
                .filter(found -> found.getStatus() != EventStatus.DRAFT)
                .orElseThrow(() -> new EventNotFoundException(eventId));
        var seatList = seats.findByEventIdOrderByIdAsc(event.getId()).stream()
                .map(SeatResponse::from)
                .toList();
        return new EventSeatsResponse(event.getId(), seatList);
    }
}
