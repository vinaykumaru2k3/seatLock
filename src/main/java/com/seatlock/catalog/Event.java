package com.seatlock.catalog;

import jakarta.persistence.Table;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

@Entity
@Table(name = "events")
public class Event{
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)    //many events can be associated with one venue
    // Lazy fetching means that the venue data will only be loaded when explicitly accessed, which can improve performance if the venue data is not always needed.
    @JoinColumn(name = "venue_id", nullable = false)
    private Venue venue;

    @Column(nullable = false)
    private String name;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;   // Instant is a class in Java that represents a specific moment on the timeline in UTC with nanosecond precision. It is part of the java.time package introduced in Java 8 and is used for date and time operations.

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EventStatus status;

    @Column(nullable = false)
    private String currency;

    protected Event() {
        // Default constructor for JPA
    }

    public Event(Venue venue, String name, Instant startsAt, EventStatus status, String currency) {
        this.venue = venue;
        this.name = name;
        this.startsAt = startsAt;
        this.status = status;
        this.currency = currency;
    }

    public Long getId() {
        return id;
    }

    public Venue getVenue() {
        return venue;
    }

    public String getName() {
        return name;
    }

    public Instant getStartsAt() {
        return startsAt;
    }

    public EventStatus getStatus() {
        return status;
    }

    public String getCurrency() {
        return currency;
    }

}