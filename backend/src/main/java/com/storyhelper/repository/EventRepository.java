package com.storyhelper.repository;

import com.storyhelper.model.Event;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface EventRepository extends R2dbcRepository<Event, Long> {

    @Query("SELECT * FROM events WHERE id = :id AND is_deleted = FALSE")
    Mono<Event> findActiveById(Long id);

    @Query("SELECT * FROM events WHERE is_deleted = FALSE")
    Flux<Event> findAllActive();
}
