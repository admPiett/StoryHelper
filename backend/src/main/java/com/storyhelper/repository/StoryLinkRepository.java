package com.storyhelper.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Reads and writes the links from a chapter or book to characters, events, locations and objects, and from an object to characters, with their role and notes. */
@Repository
@RequiredArgsConstructor
public class StoryLinkRepository {

    public record Row(Long targetId, String role, boolean important, String notes) {
    }

    private final DatabaseClient databaseClient;

    public Flux<Row> findByParent(StoryLink link, Long parentId) {
        String important = link.hasImportant() ? "important" : "FALSE AS important";
        return databaseClient
                .sql("SELECT " + link.column() + " AS target_id, role, notes, " + important
                        + " FROM " + link.table() + " WHERE " + link.parentColumn() + " = :parentId")
                .bind("parentId", parentId)
                .map(row -> new Row(
                        row.get("target_id", Long.class),
                        row.get("role", String.class),
                        Boolean.TRUE.equals(row.get("important", Boolean.class)),
                        row.get("notes", String.class)))
                .all();
    }

    /** The other side of the link: the parents a target is linked to, e.g. the chapters an object is in. */
    public Flux<Row> findByTarget(StoryLink link, Long targetId) {
        String important = link.hasImportant() ? "important" : "FALSE AS important";
        return databaseClient
                .sql("SELECT " + link.parentColumn() + " AS parent_id, role, notes, " + important
                        + " FROM " + link.table() + " WHERE " + link.column() + " = :targetId")
                .bind("targetId", targetId)
                .map(row -> new Row(
                        row.get("parent_id", Long.class),
                        row.get("role", String.class),
                        Boolean.TRUE.equals(row.get("important", Boolean.class)),
                        row.get("notes", String.class)))
                .all();
    }

    /** How many links each target has, for many targets at once, e.g. how many chapters each object is in. */
    public Mono<java.util.Map<Long, Integer>> countByTargets(StoryLink link, java.util.Collection<Long> targetIds) {
        return countBy(link, link.column(), targetIds);
    }

    /** How many links each parent has, for many parents at once. */
    public Mono<java.util.Map<Long, Integer>> countByParents(StoryLink link, java.util.Collection<Long> parentIds) {
        return countBy(link, link.parentColumn(), parentIds);
    }

    private Mono<java.util.Map<Long, Integer>> countBy(StoryLink link, String column, java.util.Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Mono.just(java.util.Map.of());
        }
        return databaseClient
                .sql("SELECT " + column + " AS id, COUNT(*) AS n FROM " + link.table()
                        + " WHERE " + column + " IN (:ids) GROUP BY " + column)
                .bind("ids", ids)
                .map(row -> java.util.Map.entry(row.get("id", Long.class), row.get("n", Long.class).intValue()))
                .all()
                .collectMap(java.util.Map.Entry::getKey, java.util.Map.Entry::getValue);
    }

    /** (parent id, target id) pairs with the given role across many parents, e.g. every chapter's POV characters. */
    public Flux<java.util.Map.Entry<Long, Long>> findByParentsAndRole(StoryLink link, java.util.Collection<Long> parentIds, String role) {
        if (parentIds.isEmpty()) {
            return Flux.empty();
        }
        return databaseClient
                .sql("SELECT " + link.parentColumn() + " AS parent_id, " + link.column() + " AS target_id FROM " + link.table()
                        + " WHERE " + link.parentColumn() + " IN (:parentIds) AND role = :role")
                .bind("parentIds", parentIds)
                .bind("role", role)
                .map(row -> java.util.Map.entry(row.get("parent_id", Long.class), row.get("target_id", Long.class)))
                .all();
    }

    public Mono<Boolean> exists(StoryLink link, Long parentId, Long targetId) {
        return databaseClient
                .sql("SELECT COUNT(*) AS n FROM " + link.table()
                        + " WHERE " + link.parentColumn() + " = :parentId AND " + link.column() + " = :targetId")
                .bind("parentId", parentId)
                .bind("targetId", targetId)
                .map(row -> row.get("n", Long.class))
                .one()
                .map(count -> count > 0);
    }

    /** Insert or update the link. */
    public Mono<Void> save(StoryLink link, Long parentId, Long targetId, String role, boolean important, String notes) {
        return exists(link, parentId, targetId).flatMap(found -> {
            String importantSet = link.hasImportant() ? ", important = :important" : "";
            String sql = found
                    ? "UPDATE " + link.table() + " SET role = :role, notes = :notes" + importantSet
                            + " WHERE " + link.parentColumn() + " = :parentId AND " + link.column() + " = :targetId"
                    : "INSERT INTO " + link.table() + " (" + link.parentColumn() + ", " + link.column() + ", role, notes"
                            + (link.hasImportant() ? ", important" : "") + ") VALUES (:parentId, :targetId, :role, :notes"
                            + (link.hasImportant() ? ", :important" : "") + ")";
            DatabaseClient.GenericExecuteSpec spec = databaseClient.sql(sql)
                    .bind("parentId", parentId)
                    .bind("targetId", targetId)
                    .bind("role", role);
            spec = notes == null ? spec.bindNull("notes", String.class) : spec.bind("notes", notes);
            if (link.hasImportant()) {
                spec = spec.bind("important", important);
            }
            return spec.then();
        });
    }

    public Mono<Long> delete(StoryLink link, Long parentId, Long targetId) {
        return databaseClient
                .sql("DELETE FROM " + link.table() + " WHERE " + link.parentColumn() + " = :parentId AND " + link.column() + " = :targetId")
                .bind("parentId", parentId)
                .bind("targetId", targetId)
                .fetch()
                .rowsUpdated();
    }
}
