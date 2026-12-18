package com.storyhelper.repository;

import com.storyhelper.dto.StoryLinkDtos.ElementLink;
import com.storyhelper.model.ElementKind;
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
 * Reads and writes how elements feature in books and chapters ({@code element_books} and
 * {@code element_chapters}): a role from the element's kind, a key flag and notes.
 * {@code ElementPlacementService} keeps the rules about which links an element must have.
 */
@Repository
@RequiredArgsConstructor
public class StoryLinkRepository {

    /**
     * One link seen from one side: {@code id} is the element when listing a book's or chapter's
     * elements, and the book or chapter when listing an element's.
     */
    public record Row(Long id, String role, boolean important, String notes) {
    }

    private final DatabaseClient db;

    /** The elements of one kind in a book or chapter. */
    public Flux<Row> findByParent(StoryLink link, Long parentId, ElementKind kind) {
        return db.sql("SELECT l.element_id AS id, l.role, l.important, l.notes FROM " + link.table() + " l"
                        + " JOIN story_elements e ON e.id = l.element_id"
                        + " WHERE l." + link.parentColumn() + " = :parentId AND e.kind = :kind ORDER BY l.element_id")
                .bind("parentId", parentId)
                .bind("kind", kind.name())
                .map(StoryLinkRepository::readRow)
                .all();
    }

    /**
     * Every element in a book or chapter, of any kind, with how it features there. Events bring their
     * days; the other kinds have none.
     */
    public Flux<ElementLink> findElements(StoryLink link, Long parentId) {
        return db.sql("SELECT e.id, e.kind, e.name, e.type, l.role, l.important, l.notes,"
                        + " v.start_day, v.end_day, v.timeline_series_id"
                        + " FROM " + link.table() + " l JOIN story_elements e ON e.id = l.element_id"
                        + " LEFT JOIN events v ON v.element_id = e.id"
                        + " WHERE l." + link.parentColumn() + " = :parentId ORDER BY e.id")
                .bind("parentId", parentId)
                .map(row -> new ElementLink(
                        row.get("id", Long.class),
                        ElementKind.valueOf(row.get("kind", String.class)),
                        row.get("name", String.class),
                        row.get("type", String.class),
                        row.get("role", String.class),
                        Boolean.TRUE.equals(row.get("important", Boolean.class)),
                        row.get("notes", String.class),
                        row.get("start_day", Integer.class),
                        row.get("end_day", Integer.class),
                        row.get("timeline_series_id", Long.class)))
                .all();
    }

    /** The books or chapters an element is in, with its role, flag and notes in each. */
    public Flux<Row> findByElement(StoryLink link, Long elementId) {
        return db.sql("SELECT " + link.parentColumn() + " AS id, role, important, notes FROM " + link.table()
                        + " WHERE element_id = :elementId ORDER BY " + link.parentColumn())
                .bind("elementId", elementId)
                .map(StoryLinkRepository::readRow)
                .all();
    }

    public Flux<Long> findParentIds(StoryLink link, Long elementId) {
        return db.sql("SELECT " + link.parentColumn() + " AS id FROM " + link.table()
                        + " WHERE element_id = :elementId ORDER BY " + link.parentColumn())
                .bind("elementId", elementId)
                .map(row -> row.get("id", Long.class))
                .all();
    }

    /** The books or chapters of many elements at once, keyed by element id. */
    public Mono<Map<Long, List<Long>>> findParentIds(StoryLink link, Collection<Long> elementIds) {
        if (elementIds.isEmpty()) {
            return Mono.just(Map.of());
        }
        return db.sql("SELECT element_id, " + link.parentColumn() + " AS id FROM " + link.table()
                        + " WHERE element_id IN (:ids) ORDER BY " + link.parentColumn())
                .bind("ids", elementIds)
                .map(row -> Map.entry(row.get("element_id", Long.class), row.get("id", Long.class)))
                .all()
                .collect(HashMap::new, (map, entry) -> map.computeIfAbsent(entry.getKey(), k -> new ArrayList<>()).add(entry.getValue()));
    }

    /** How many books or chapters each of many elements is in, e.g. how many chapters each object is in. */
    public Mono<Map<Long, Integer>> countByElements(StoryLink link, Collection<Long> elementIds) {
        if (elementIds.isEmpty()) {
            return Mono.just(Map.of());
        }
        return db.sql("SELECT element_id AS id, COUNT(*) AS n FROM " + link.table()
                        + " WHERE element_id IN (:ids) GROUP BY element_id")
                .bind("ids", elementIds)
                .map(row -> Map.entry(row.get("id", Long.class), row.get("n", Long.class).intValue()))
                .all()
                .collectMap(Map.Entry::getKey, Map.Entry::getValue);
    }

    /** (book or chapter id, element id) pairs with the given role across many books or chapters, e.g. every chapter's POV characters. */
    public Flux<Map.Entry<Long, Long>> findByParentsAndRole(StoryLink link, Collection<Long> parentIds, ElementKind kind, String role) {
        if (parentIds.isEmpty()) {
            return Flux.empty();
        }
        return db.sql("SELECT l." + link.parentColumn() + " AS parent_id, l.element_id FROM " + link.table() + " l"
                        + " JOIN story_elements e ON e.id = l.element_id"
                        + " WHERE l." + link.parentColumn() + " IN (:parentIds) AND e.kind = :kind AND l.role = :role")
                .bind("parentIds", parentIds)
                .bind("kind", kind.name())
                .bind("role", role)
                .map(row -> Map.entry(row.get("parent_id", Long.class), row.get("element_id", Long.class)))
                .all();
    }

    public Mono<Boolean> exists(StoryLink link, Long parentId, Long elementId) {
        return db.sql("SELECT COUNT(*) AS n FROM " + link.table()
                        + " WHERE " + link.parentColumn() + " = :parentId AND element_id = :elementId")
                .bind("parentId", parentId)
                .bind("elementId", elementId)
                .map(row -> row.get("n", Long.class))
                .one()
                .map(count -> count > 0);
    }

    /** Adds a link with a role and no flag or notes. */
    public Mono<Void> insert(StoryLink link, Long parentId, Long elementId, String role) {
        return db.sql("INSERT INTO " + link.table() + " (" + link.parentColumn() + ", element_id, role)"
                        + " VALUES (:parentId, :elementId, :role)")
                .bind("parentId", parentId)
                .bind("elementId", elementId)
                .bind("role", role)
                .then();
    }

    /** Inserts the link or updates its role, flag and notes. */
    public Mono<Void> save(StoryLink link, Long parentId, Long elementId, String role, boolean important, String notes) {
        return exists(link, parentId, elementId).flatMap(found -> {
            String sql = found
                    ? "UPDATE " + link.table() + " SET role = :role, important = :important, notes = :notes"
                            + " WHERE " + link.parentColumn() + " = :parentId AND element_id = :elementId"
                    : "INSERT INTO " + link.table() + " (" + link.parentColumn() + ", element_id, role, important, notes)"
                            + " VALUES (:parentId, :elementId, :role, :important, :notes)";
            DatabaseClient.GenericExecuteSpec spec = db.sql(sql)
                    .bind("parentId", parentId)
                    .bind("elementId", elementId)
                    .bind("role", role)
                    .bind("important", important);
            return Bind.nullable(spec, "notes", notes, String.class).then();
        });
    }

    public Mono<Long> delete(StoryLink link, Long parentId, Long elementId) {
        return db.sql("DELETE FROM " + link.table() + " WHERE " + link.parentColumn() + " = :parentId AND element_id = :elementId")
                .bind("parentId", parentId)
                .bind("elementId", elementId)
                .fetch()
                .rowsUpdated();
    }

    private static Row readRow(Readable row) {
        return new Row(
                row.get("id", Long.class),
                row.get("role", String.class),
                Boolean.TRUE.equals(row.get("important", Boolean.class)),
                row.get("notes", String.class));
    }
}
