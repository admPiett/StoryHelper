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

    /**
     * Replace the event's links of one kind with the given ids. Links that stay are left untouched,
     * so details stored on them (a chapter link's role and notes) survive an edit of the event.
     */
    public Mono<Void> replace(EventLink link, Long eventId, List<Long> targetIds) {
        return findTargetIds(link, eventId).collectList().flatMap(existing -> {
            List<Long> removed = existing.stream().filter(id -> !targetIds.contains(id)).toList();
            List<Long> added = targetIds.stream().filter(id -> !existing.contains(id)).toList();
            Mono<Void> delete = removed.isEmpty() ? Mono.empty() : databaseClient
                    .sql("DELETE FROM " + link.table() + " WHERE event_id = :eventId AND " + link.column() + " IN (:ids)")
                    .bind("eventId", eventId)
                    .bind("ids", removed)
                    .then();
            return delete.thenMany(Flux.fromIterable(added).concatMap(targetId -> insert(link, eventId, targetId))).then();
        });
    }

    /** Add one link unless it's already there. */
    public Mono<Void> addIfMissing(EventLink link, Long eventId, Long targetId) {
        return databaseClient
                .sql("SELECT COUNT(*) AS n FROM " + link.table() + " WHERE event_id = :eventId AND " + link.column() + " = :targetId")
                .bind("eventId", eventId)
                .bind("targetId", targetId)
                .map(row -> row.get("n", Long.class))
                .one()
                .flatMap(count -> count > 0 ? Mono.<Void>empty() : insert(link, eventId, targetId));
    }

    private Mono<Void> insert(EventLink link, Long eventId, Long targetId) {
        return databaseClient
                .sql("INSERT INTO " + link.table() + " (event_id, " + link.column() + ") VALUES (:eventId, :targetId)")
                .bind("eventId", eventId)
                .bind("targetId", targetId)
                .then();
    }

    public Mono<Void> deleteAll(Long eventId) {
        return Flux.fromArray(EventLink.values())
                .concatMap(link -> replace(link, eventId, List.of()))
                .then();
    }
}
