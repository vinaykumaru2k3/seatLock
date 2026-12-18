package com.seatlock.catalog;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SeatRepository extends JpaRepository<Seat, Long> {

    List<Seat> findByEventId(Long eventId);

    /** Ordered by id, so the client gets the seats in the same order on every request. */
    List<Seat> findByEventIdOrderByIdAsc(Long eventId);
}
