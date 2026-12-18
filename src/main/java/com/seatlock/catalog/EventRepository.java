package com.seatlock.catalog;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface EventRepository extends JpaRepository<Event, Long>, JpaSpecificationExecutor<Event> {

    /**
     * Filtered, paged events, each with its venue loaded in the same query.
     *
     * <p>{@code @EntityGraph} adds a join to the venue, so converting 20 events to {@link EventResponse}
     * runs no extra queries (no N+1, see the development log, Module 1.3). Unlike {@code join fetch} in a
     * hand-written query, it doesn't break the separate count query that paging needs.
     */
    @Override
    @EntityGraph(attributePaths = "venue")
    Page<Event> findAll(Specification<Event> spec, Pageable pageable);
}
