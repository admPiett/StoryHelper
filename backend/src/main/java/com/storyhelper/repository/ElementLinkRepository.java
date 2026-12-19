package com.storyhelper.repository;

import com.storyhelper.model.ElementKind;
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
 * pick one type. Two elements can be linked more than once (for different periods), so reads by
 * type list each linked element once. {@code ElementLinkService} checks pairs and roles.
 */
@Repository
@RequiredArgsConstructor
public class ElementLinkRepository {

    /** A link seen from its source: the target, the role and notes. */
    public record Row(Long id, String role, String notes) {
    }

    /**
     * A link seen from either end: the link's id, the element at the other end, the role as stored and
     * notes. fromSource says whether the element whose links these are is the link's source.
     */
    public record Other(Long linkId, Long id, ElementKind kind, String name, String type, String role, String notes,
                        boolean fromSource) {
    }

    /** A link as stored. */
    public record Link(Long id, Long sourceId, Long targetId, String role, String notes) {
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
        return db.sql("SELECT DISTINCT l.source_id FROM element_links l JOIN story_elements s ON s.id = l.source_id"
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
        return db.sql("SELECT DISTINCT l.source_id, l.target_id FROM element_links l JOIN story_elements t ON t.id = l.target_id"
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
        return db.sql("SELECT l.source_id AS id, COUNT(DISTINCT l.target_id) AS n FROM element_links l JOIN story_elements t ON t.id = l.target_id"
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
        return db.sql("SELECT DISTINCT l.source_id, l.target_id FROM element_links l JOIN story_elements t ON t.id = l.target_id"
                        + " WHERE l.source_id IN (:sourceIds) AND t.kind = :targetKind AND l.role = :role")
                .bind("sourceIds", sourceIds)
                .bind("targetKind", type.target().name())
                .bind("role", role)
                .map(row -> Map.entry(row.get("source_id", Long.class), row.get("target_id", Long.class)))
                .all();
    }

    /** Every link the element has, from either end, with the element at the other end. */
    public Flux<Other> findAll(Long elementId) {
        return db.sql("SELECT x.link_id, e.id, e.kind, e.name, e.type, x.role, x.notes, x.from_source FROM ("
                        + "SELECT id AS link_id, target_id AS other_id, role, notes, 1 AS from_source FROM element_links WHERE source_id = :id"
                        + " UNION ALL SELECT id, source_id, role, notes, 0 FROM element_links WHERE target_id = :id) x"
                        + " JOIN story_elements e ON e.id = x.other_id")
                .bind("id", elementId)
                .map(row -> new Other(row.get("link_id", Long.class), row.get("id", Long.class),
                        ElementKind.valueOf(row.get("kind", String.class)),
                        row.get("name", String.class), row.get("type", String.class),
                        row.get("role", String.class), row.get("notes", String.class),
                        row.get("from_source", Integer.class) == 1))
                .all();
    }

    /** How many links the element has to elements of a kind, from either end. */
    public Mono<Long> countWithKind(Long elementId, ElementKind kind) {
        return db.sql("SELECT COUNT(*) AS n FROM element_links l JOIN story_elements e"
                        + " ON e.id = CASE WHEN l.source_id = :id THEN l.target_id ELSE l.source_id END"
                        + " WHERE (l.source_id = :id OR l.target_id = :id) AND e.kind = :kind")
                .bind("id", elementId)
                .bind("kind", kind.name())
                .map(row -> row.get("n", Long.class))
                .one();
    }

    public Mono<Link> findById(Long linkId) {
        return db.sql("SELECT id, source_id, target_id, role, notes FROM element_links WHERE id = :id")
                .bind("id", linkId)
                .map(row -> new Link(row.get("id", Long.class), row.get("source_id", Long.class), row.get("target_id", Long.class),
                        row.get("role", String.class), row.get("notes", String.class)))
                .one();
    }

    /** Adds a link and returns its id. */
    public Mono<Long> insert(Long sourceId, Long targetId, String role, String notes) {
        DatabaseClient.GenericExecuteSpec spec = db.sql("INSERT INTO element_links (source_id, target_id, role, notes)"
                        + " VALUES (:sourceId, :targetId, :role, :notes)")
                .filter(statement -> statement.returnGeneratedValues("id"))
                .bind("sourceId", sourceId)
                .bind("targetId", targetId)
                .bind("role", role);
        return Bind.nullable(spec, "notes", notes, String.class).map(row -> row.get(0, Long.class)).one();
    }

    public Mono<Void> update(Long linkId, String role, String notes) {
        DatabaseClient.GenericExecuteSpec spec = db.sql("UPDATE element_links SET role = :role, notes = :notes WHERE id = :id")
                .bind("id", linkId)
                .bind("role", role);
        return Bind.nullable(spec, "notes", notes, String.class).then();
    }

    /** Swaps which end a link is stored from, keeping its id, role, notes and period. */
    public Mono<Void> swapEnds(Long linkId) {
        return db.sql("UPDATE element_links SET source_id = target_id, target_id = source_id WHERE id = :id")
                .bind("id", linkId)
                .then();
    }

    /**
     * The targets of links with a role from any of the sources, between the type's kinds, leaving out
     * one link (or none, for null): one step up a chain such as PART_OF.
     */
    public Flux<Long> findTargetIdsWithRole(ElementLinkType type, Collection<Long> sourceIds, String role, Long excludeLinkId) {
        if (sourceIds.isEmpty()) {
            return Flux.empty();
        }
        return db.sql("SELECT DISTINCT l.target_id FROM element_links l"
                        + " JOIN story_elements s ON s.id = l.source_id JOIN story_elements t ON t.id = l.target_id"
                        + " WHERE l.source_id IN (:sourceIds) AND l.role = :role AND l.id <> :excluded"
                        + " AND s.kind = :sourceKind AND t.kind = :targetKind")
                .bind("sourceIds", sourceIds)
                .bind("role", role)
                .bind("excluded", excludeLinkId == null ? -1L : excludeLinkId)
                .bind("sourceKind", type.source().name())
                .bind("targetKind", type.target().name())
                .map(row -> row.get("target_id", Long.class))
                .all();
    }

    /** Adds a line to the link's notes. */
    public Mono<Void> appendNote(Long linkId, String line) {
        return findById(linkId).flatMap(link -> update(linkId, link.role(),
                link.notes() == null || link.notes().isBlank() ? line : link.notes() + "\n" + line));
    }

    public Mono<Long> deleteById(Long linkId) {
        return db.sql("DELETE FROM element_links WHERE id = :id").bind("id", linkId).fetch().rowsUpdated();
    }

    private static Row readRow(Readable row) {
        return new Row(row.get("id", Long.class), row.get("role", String.class), row.get("notes", String.class));
    }
}
