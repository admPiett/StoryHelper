package com.storyhelper.repository;

import com.storyhelper.model.ElementKind;
import com.storyhelper.model.StoryElement;
import io.r2dbc.spi.Readable;
import lombok.RequiredArgsConstructor;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.Collection;

/**
 * The core row every kind shares, in {@code story_elements}. Each kind's store writes its detail row
 * next to it, in the caller's transaction.
 */
@Repository
@RequiredArgsConstructor
public class StoryElementRepository {

    private static final String COLUMNS = "id, kind, name, type, description, created_at, updated_at";

    private final DatabaseClient db;
    private final MentionTextRepository mentionTexts;

    public Mono<StoryElement> findById(Long id) {
        return db.sql("SELECT " + COLUMNS + " FROM story_elements WHERE id = :id")
                .bind("id", id)
                .map(StoryElementRepository::read)
                .one();
    }

    public Flux<StoryElement> findAllById(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Flux.empty();
        }
        return db.sql("SELECT " + COLUMNS + " FROM story_elements WHERE id IN (:ids) ORDER BY id")
                .bind("ids", ids)
                .map(StoryElementRepository::read)
                .all();
    }

    /** Elements whose names, in lower case, are among the given ones: the candidates for mentions. */
    public Flux<StoryElement> findByLowerNames(Collection<String> lowerNames) {
        if (lowerNames.isEmpty()) {
            return Flux.empty();
        }
        return db.sql("SELECT " + COLUMNS + " FROM story_elements WHERE LOWER(name) IN (:names) ORDER BY id")
                .bind("names", lowerNames)
                .map(StoryElementRepository::read)
                .all();
    }

    /**
     * Elements whose names contain the text, ignoring case: those in one of the given series first,
     * then by name. At most limit of them.
     */
    public Flux<StoryElement> findForSuggestions(String text, Collection<Long> seriesIds, int limit) {
        String ownFirst = seriesIds.isEmpty() ? ""
                : "CASE WHEN EXISTS (SELECT 1 FROM element_series s WHERE s.element_id = story_elements.id"
                        + " AND s.series_id IN (:seriesIds)) THEN 0 ELSE 1 END, ";
        DatabaseClient.GenericExecuteSpec spec = db.sql("SELECT " + COLUMNS + " FROM story_elements WHERE LOWER(name) LIKE :text"
                        + " ORDER BY " + ownFirst + "LOWER(name), id LIMIT " + limit)
                .bind("text", "%" + text.toLowerCase(java.util.Locale.ROOT) + "%");
        if (!seriesIds.isEmpty()) {
            spec = spec.bind("seriesIds", seriesIds);
        }
        return spec.map(StoryElementRepository::read).all();
    }

    /**
     * The element, locked until the transaction ends. Changes to where an element is placed take it
     * first, so two requests placing the same element take turns instead of both adding the same
     * missing book or series.
     */
    public Mono<StoryElement> lock(Long id) {
        return db.sql("SELECT " + COLUMNS + " FROM story_elements WHERE id = :id FOR UPDATE")
                .bind("id", id)
                .map(StoryElementRepository::read)
                .one();
    }

    /** Adds the core row of a new element and returns its id. 400 for a name mentions can't hold. */
    public Mono<Long> insert(ElementKind kind, String name, String type, String description, LocalDateTime now) {
        return checkName(name).then(Mono.defer(() -> insertRow(kind, name, type, description, now)));
    }

    private Mono<Long> insertRow(ElementKind kind, String name, String type, String description, LocalDateTime now) {
        DatabaseClient.GenericExecuteSpec spec = db.sql("INSERT INTO story_elements (kind, name, type, description, created_at, updated_at)"
                        + " VALUES (:kind, :name, :type, :description, :createdAt, :updatedAt)")
                .filter(statement -> statement.returnGeneratedValues("id"))
                .bind("kind", kind.name())
                .bind("name", name)
                .bind("createdAt", now)
                .bind("updatedAt", now);
        spec = Bind.nullable(spec, "type", type, String.class);
        spec = Bind.nullable(spec, "description", description, String.class);
        return spec.map(row -> row.get(0, Long.class)).one();
    }

    /**
     * Updates the fields every kind shares. Fails if there's no element of that kind with the id. A new
     * name must be one mentions can hold (400), and mentions showing the old name get the new one.
     */
    public Mono<Void> update(Long id, ElementKind kind, String name, String type, String description, LocalDateTime now) {
        return db.sql("SELECT name FROM story_elements WHERE id = :id AND kind = :kind")
                .bind("id", id)
                .bind("kind", kind.name())
                .map(row -> row.get(0, String.class))
                .one()
                .switchIfEmpty(Mono.error(new IllegalStateException(kind.label() + " not found with id: " + id)))
                .flatMap(oldName -> (oldName.equals(name) ? Mono.<Void>empty() : checkName(name))
                        .then(Mono.defer(() -> updateRow(id, kind, name, type, description, now)))
                        .then(Mono.defer(() -> mentionTexts.renamed(id, oldName, name))));
    }

    private Mono<Void> updateRow(Long id, ElementKind kind, String name, String type, String description, LocalDateTime now) {
        DatabaseClient.GenericExecuteSpec spec = db.sql("UPDATE story_elements SET name = :name, type = :type,"
                        + " description = :description, updated_at = :now WHERE id = :id AND kind = :kind")
                .bind("name", name)
                .bind("now", now)
                .bind("id", id)
                .bind("kind", kind.name());
        spec = Bind.nullable(spec, "type", type, String.class);
        spec = Bind.nullable(spec, "description", description, String.class);
        return spec.fetch().rowsUpdated().then();
    }

    /** Mentions are written {{text|id}}, so a name can't hold {{, }} or |. */
    private static Mono<Void> checkName(String name) {
        return name != null && (name.contains("{{") || name.contains("}}") || name.contains("|"))
                ? Mono.error(new IllegalArgumentException("A name can't contain {{, }} or |"))
                : Mono.empty();
    }

    /**
     * Deletes the element. The database deletes its details, its places in series, books and
     * chapters, its links and its relationships, and clears mentions of it. Mentions in its own
     * description are deleted here. Returns false if there
     * was no element of that kind with the id.
     */
    public Mono<Boolean> delete(Long id, ElementKind kind) {
        // Mentions in the element's own description go with it; mentions of it are cleared by the database.
        return db.sql("DELETE FROM element_mentions WHERE source_type = :kind AND source_id = :id"
                        + " AND EXISTS (SELECT 1 FROM story_elements WHERE id = :id AND kind = :kind)")
                .bind("id", id)
                .bind("kind", kind.name())
                .fetch().rowsUpdated()
                .then(db.sql("DELETE FROM story_elements WHERE id = :id AND kind = :kind")
                        .bind("id", id)
                        .bind("kind", kind.name())
                        .fetch().rowsUpdated())
                .map(deleted -> deleted > 0);
    }

    // --- Names, for kinds whose names must be unique (see ElementKind.NameRule) ---

    /** Elements of the kind in the series with the name, ignoring case, other than excludeId. */
    public Mono<Long> countByNameInSeries(ElementKind kind, String name, Long seriesId, Long excludeId) {
        return count("JOIN element_series s ON s.element_id = e.id WHERE s.series_id = :parentId", seriesId,
                kind, name, excludeId);
    }

    /** Elements of the kind in the book with the name, ignoring case, other than excludeId. */
    public Mono<Long> countByNameInBook(ElementKind kind, String name, Long bookId, Long excludeId) {
        return count("JOIN element_books b ON b.element_id = e.id WHERE b.book_id = :parentId", bookId,
                kind, name, excludeId);
    }

    /** Elements of the kind in no series and no book with the name, ignoring case, other than excludeId. */
    public Mono<Long> countByNameUnplaced(ElementKind kind, String name, Long excludeId) {
        return count("WHERE NOT EXISTS (SELECT 1 FROM element_series s WHERE s.element_id = e.id)"
                + " AND NOT EXISTS (SELECT 1 FROM element_books b WHERE b.element_id = e.id)", null, kind, name, excludeId);
    }

    private Mono<Long> count(String scope, Long parentId, ElementKind kind, String name, Long excludeId) {
        DatabaseClient.GenericExecuteSpec spec = db.sql("SELECT COUNT(*) AS n FROM story_elements e " + scope
                        + " AND e.kind = :kind AND LOWER(e.name) = LOWER(:name)"
                        + (excludeId == null ? "" : " AND e.id <> :excludeId"))
                .bind("kind", kind.name())
                .bind("name", name);
        if (parentId != null) {
            spec = spec.bind("parentId", parentId);
        }
        if (excludeId != null) {
            spec = spec.bind("excludeId", excludeId);
        }
        return spec.map(row -> row.get("n", Long.class)).one();
    }

    private static StoryElement read(Readable row) {
        return new StoryElement(
                row.get("id", Long.class),
                ElementKind.valueOf(row.get("kind", String.class)),
                row.get("name", String.class),
                row.get("type", String.class),
                row.get("description", String.class),
                row.get("created_at", LocalDateTime.class),
                row.get("updated_at", LocalDateTime.class));
    }
}
