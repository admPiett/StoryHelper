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

/**
 * The series each element is in ({@code element_series}). How many it can be in is a rule of its
 * kind; {@code ElementPlacementService} keeps the rules.
 */
@Repository
@RequiredArgsConstructor
public class ElementSeriesRepository {

    private final DatabaseClient db;

    public Flux<Long> findSeriesIds(Long elementId) {
        return db.sql("SELECT series_id FROM element_series WHERE element_id = :id ORDER BY series_id")
                .bind("id", elementId)
                .map(row -> row.get("series_id", Long.class))
                .all();
    }

    /** The series of many elements at once, keyed by element id. */
    public Mono<Map<Long, List<Long>>> findSeriesIds(Collection<Long> elementIds) {
        if (elementIds.isEmpty()) {
            return Mono.just(Map.of());
        }
        return db.sql("SELECT element_id, series_id FROM element_series WHERE element_id IN (:ids) ORDER BY series_id")
                .bind("ids", elementIds)
                .map(row -> Map.entry(row.get("element_id", Long.class), row.get("series_id", Long.class)))
                .all()
                .collect(HashMap::new, (map, entry) -> map.computeIfAbsent(entry.getKey(), k -> new ArrayList<>()).add(entry.getValue()));
    }

    public Mono<Boolean> exists(Long elementId, Long seriesId) {
        return db.sql("SELECT COUNT(*) AS n FROM element_series WHERE element_id = :id AND series_id = :seriesId")
                .bind("id", elementId)
                .bind("seriesId", seriesId)
                .map(row -> row.get("n", Long.class))
                .one()
                .map(count -> count > 0);
    }

    public Mono<Void> insert(Long elementId, Long seriesId) {
        return db.sql("INSERT INTO element_series (element_id, series_id) VALUES (:id, :seriesId)")
                .bind("id", elementId)
                .bind("seriesId", seriesId)
                .then();
    }

    public Mono<Long> delete(Long elementId, Long seriesId) {
        return db.sql("DELETE FROM element_series WHERE element_id = :id AND series_id = :seriesId")
                .bind("id", elementId)
                .bind("seriesId", seriesId)
                .fetch().rowsUpdated();
    }
}
