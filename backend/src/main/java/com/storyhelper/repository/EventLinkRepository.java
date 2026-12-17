package com.storyhelper.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Reads and writes the five event link tables, which share one shape: (event_id, target id). */
@Repository
@RequiredArgsConstructor
public class EventLinkRepository {

    private final DatabaseClient databaseClient;

    public Flux<Long> findTargetIds(EventLink link, Long eventId) {
        return databaseClient
                .sql("SELECT " + link.column() + " FROM " + link.table() + " WHERE event_id = :eventId ORDER BY " + link.column())
                .bind("eventId", eventId)
                .map(row -> row.get(link.column(), Long.class))
                .all();
    }

    /** Linked ids for many events at once (one query), keyed by event id. */
    public Mono<Map<Long, List<Long>>> findTargetIds(EventLink link, Collection<Long> eventIds) {
        if (eventIds.isEmpty()) {
            return Mono.just(Map.of());
        }
        return databaseClient
                .sql("SELECT event_id, " + link.column() + " FROM " + link.table()
                        + " WHERE event_id IN (:eventIds) ORDER BY " + link.column())
                .bind("eventIds", eventIds)
                .map(row -> Map.entry(row.get("event_id", Long.class), row.get(link.column(), Long.class)))
                .all()
                .collect(HashMap::new, (map, entry) ->
                        map.computeIfAbsent(entry.getKey(), key -> new ArrayList<>()).add(entry.getValue()));
    }

    /** Replace the event's links of one kind with the given ids. */
    public Mono<Void> replace(EventLink link, Long eventId, List<Long> targetIds) {
        Mono<Void> delete = databaseClient
                .sql("DELETE FROM " + link.table() + " WHERE event_id = :eventId")
                .bind("eventId", eventId)
                .then();
        return delete.thenMany(Flux.fromIterable(targetIds)
                        .concatMap(targetId -> databaseClient
                                .sql("INSERT INTO " + link.table() + " (event_id, " + link.column() + ") VALUES (:eventId, :targetId)")
                                .bind("eventId", eventId)
                                .bind("targetId", targetId)
                                .then()))
                .then();
    }

    public Mono<Void> deleteAll(Long eventId) {
        return Flux.fromArray(EventLink.values())
                .concatMap(link -> replace(link, eventId, List.of()))
                .then();
    }
}
