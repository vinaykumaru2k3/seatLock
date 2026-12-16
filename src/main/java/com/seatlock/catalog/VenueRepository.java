package com.seatlock.catalog;

import org.springframework.data.jpa.repository.JpaRepository;

public interface VenueRepository extends JpaRepository<Venue, Long> {
    // Additional query methods can be defined here if needed
    
}
