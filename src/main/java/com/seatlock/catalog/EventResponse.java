package com.seatlock.catalog;

import java.time.Instant;

public record EventResponse(
        Long id,
        String name,
        String venueName,
        String city,
        Instant startsAt,
        EventStatus status,
        String currency) {

    static EventResponse from(Event event) {
        return new EventResponse(
                event.getId(),
                event.getName(),
                event.getVenue().getName(),
                event.getVenue().getCity(),
                event.getStartsAt(),
                event.getStatus(),
                event.getCurrency());
    }
}