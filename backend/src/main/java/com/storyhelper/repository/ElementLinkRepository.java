package com.storyhelper.repository;

import com.storyhelper.model.ElementLinkType;
import io.r2dbc.spi.Readable;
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
 * Reads and writes links between elements ({@code element_links}). An element can have links of
 * several types (an event has characters and locations), so reads join the other side's kind to
 * pick one type. {@code ElementLinkService} checks pairs and roles.
 */
@Repository
@RequiredArgsConstructor
public class ElementLinkRepository {

    /** A link seen from its source: the target, the role and notes. */
    public record Row(Long id, String role, String notes) {
    }

    private final DatabaseClient db;

    /** The targets of one type of link from a source, e.g. an object's characters. */
    public Flux<Row> findTargets(ElementLinkType type, Long sourceId) {
        return db.sql("SELECT l.target_id AS id, l.role, l.notes FROM element_links l"
                        + " JOIN story_elements t ON t.id = l.target_id"
                        + " WHERE l.source_id = :sourceId AND t.kind = :targetKind ORDER BY l.target_id")
                .bind("sourceId", sourceId)
                .bind("targetKind", type.target().name())
                .map(ElementLinkRepository::readRow)
                .all();
    }

    /** The sources linking to a target with one type of link, e.g. the events a character is in. */
    public Flux<Long> findSourceIds(ElementLinkType type, Long targetId) {
        return db.sql("SELECT l.source_id FROM element_links l JOIN story_elements s ON s.id = l.source_id"
                        + " WHERE l.target_id = :targetId AND s.kind = :sourceKind ORDER BY l.source_id")
                .bind("targetId", targetId)
                .bind("sourceKind", type.source().name())
                .map(row -> row.get("source_id", Long.class))
                .all();
    }

    /** The targets of many sources at once, keyed by source id. */
    public Mono<Map<Long, List<Long>>> findTargetIds(ElementLinkType type, Collection<Long> sourceIds) {
        if (sourceIds.isEmpty()) {
            return Mono.just(Map.of());
        }
        return db.sql("SELECT l.source_id, l.target_id FROM element_links l JOIN story_elements t ON t.id = l.target_id"
                        + " WHERE l.source_id IN (:sourceIds) AND t.kind = :targetKind ORDER BY l.target_id")
                .bind("sourceIds", sourceIds)
                .bind("targetKind", type.target().name())
                .map(row -> Map.entry(row.get("source_id", Long.class), row.get("target_id", Long.class)))
                .all()
                .collect(HashMap::new, (map, entry) -> map.computeIfAbsent(entry.getKey(), k -> new ArrayList<>()).add(entry.getValue()));
    }

    /** How many targets each of many sources has, e.g. how many characters each object is tied to. */
    public Mono<Map<Long, Integer>> countBySources(ElementLinkType type, Collection<Long> sourceIds) {
        if (sourceIds.isEmpty()) {
            return Mono.just(Map.of());
        }
        return db.sql("SELECT l.source_id AS id, COUNT(*) AS n FROM element_links l JOIN story_elements t ON t.id = l.target_id"
                        + " WHERE l.source_id IN (:sourceIds) AND t.kind = :targetKind GROUP BY l.source_id")
                .bind("sourceIds", sourceIds)
                .bind("targetKind", type.target().name())
                .map(row -> Map.entry(row.get("id", Long.class), row.get("n", Long.class).intValue()))
                .all()
                .collectMap(Map.Entry::getKey, Map.Entry::getValue);
    }

    /** (source id, target id) pairs with the given role across many sources, e.g. every object's owners. */
    public Flux<Map.Entry<Long, Long>> findBySourcesAndRole(ElementLinkType type, Collection<Long> sourceIds, String role) {
        if (sourceIds.isEmpty()) {
            return Flux.empty();
        }
        return db.sql("SELECT l.source_id, l.target_id FROM element_links l JOIN story_elements t ON t.id = l.target_id"
                        + " WHERE l.source_id IN (:sourceIds) AND t.kind = :targetKind AND l.role = :role")
                .bind("sourceIds", sourceIds)
                .bind("targetKind", type.target().name())
                .bind("role", role)
                .map(row -> Map.entry(row.get("source_id", Long.class), row.get("target_id", Long.class)))
                .all();
    }

    /** Inserts the link or updates its role and notes. */
    public Mono<Void> save(Long sourceId, Long targetId, String role, String notes) {
        return db.sql("SELECT COUNT(*) AS n FROM element_links WHERE source_id = :sourceId AND target_id = :targetId")
                .bind("sourceId", sourceId)
                .bind("targetId", targetId)
                .map(row -> row.get("n", Long.class))
                .one()
                .flatMap(count -> {
                    String sql = count > 0
                            ? "UPDATE element_links SET role = :role, notes = :notes WHERE source_id = :sourceId AND target_id = :targetId"
                            : "INSERT INTO element_links (source_id, target_id, role, notes) VALUES (:sourceId, :targetId, :role, :notes)";
                    DatabaseClient.GenericExecuteSpec spec = db.sql(sql)
                            .bind("sourceId", sourceId)
                            .bind("targetId", targetId)
                            .bind("role", role);
                    return Bind.nullable(spec, "notes", notes, String.class).then();
                });
    }

    public Mono<Long> delete(Long sourceId, Long targetId) {
        return db.sql("DELETE FROM element_links WHERE source_id = :sourceId AND target_id = :targetId")
                .bind("sourceId", sourceId)
                .bind("targetId", targetId)
                .fetch()
                .rowsUpdated();
    }

    private static Row readRow(Readable row) {
        return new Row(row.get("id", Long.class), row.get("role", String.class), row.get("notes", String.class));
    }
}
