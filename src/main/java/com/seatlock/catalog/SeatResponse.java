package com.seatlock.catalog;

public record SeatResponse(
        Long id,
        String section,
        String rowLabel,
        String seatNumber,
        SeatStatus status,
        long priceCents) {

    static SeatResponse from(Seat seat) {
        return new SeatResponse(
                seat.getId(),
                seat.getSection(),
                seat.getRowLabel(),
                seat.getSeatNumber(),
                seat.getStatus(),
                seat.getPriceCents());
    }
}
