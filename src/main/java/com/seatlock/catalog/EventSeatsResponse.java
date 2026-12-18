package com.seatlock.catalog;

import java.util.List;

/**
 * The seat map of one event.
 *
 * <p>An object, not a bare JSON array: we can add fields later (such as the event name or a
 * "last updated" time) without breaking clients that already read {@code seats}.
 */
public record EventSeatsResponse(long eventId, List<SeatResponse> seats) {
}
