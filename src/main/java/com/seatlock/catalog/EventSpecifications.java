package com.seatlock.catalog;

import java.time.Instant;
import org.springframework.data.jpa.domain.Specification;

/**
 * The optional filters of {@code GET /api/v1/events}, one small condition each.
 *
 * <p>Each method returns "no condition" when its filter wasn't given, so the service can combine all of
 * them without an {@code if} for every combination of city/from/to.
 */
final class EventSpecifications {

    private EventSpecifications() {
    }

    /** Drafts are not published yet, so visitors never see them. */
    static Specification<Event> visibleToVisitors() {
        return (event, query, cb) -> cb.notEqual(event.get("status"), EventStatus.DRAFT);
    }

    /** Case-insensitive, so "pune" finds "Pune". */
    static Specification<Event> inCity(String city) {
        if (city == null || city.isBlank()) {
            return Specification.unrestricted();
        }
        return (event, query, cb) -> cb.equal(cb.lower(event.get("venue").get("city")), city.trim().toLowerCase());
    }

    /** Starts at or after {@code from}. */
    static Specification<Event> startingFrom(Instant from) {
        if (from == null) {
            return Specification.unrestricted();
        }
        return (event, query, cb) -> cb.greaterThanOrEqualTo(event.get("startsAt"), from);
    }

    /** Starts before {@code to}. Exclusive, so consecutive ranges never return the same event twice. */
    static Specification<Event> startingBefore(Instant to) {
        if (to == null) {
            return Specification.unrestricted();
        }
        return (event, query, cb) -> cb.lessThan(event.get("startsAt"), to);
    }
}
