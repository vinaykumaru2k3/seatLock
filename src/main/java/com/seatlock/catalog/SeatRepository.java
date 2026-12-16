package com.seatlock.catalog;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SeatRepository extends JpaRepository<Seat, Long> {
    // Additional query methods can be defined here if needed

    List<Seat> findByEventId(Long eventId);
    
}
