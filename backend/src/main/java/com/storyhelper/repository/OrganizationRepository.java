package com.storyhelper.repository;

import com.storyhelper.model.ElementKind;
import com.storyhelper.model.Organization;
import io.r2dbc.spi.Readable;
import lombok.RequiredArgsConstructor;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Organizations: the element row (whose type is the organization's type) and the
 * {@code organizations} row, read with one join and written together in the caller's transaction.
 * Their series, books and chapters are placed by {@code ElementPlacementService}.
 */
@Repository
@RequiredArgsConstructor
public class OrganizationRepository {

    private static final String SELECT = "SELECT e.id, e.name, e.type, e.description, e.created_at, e.updated_at"
            + " FROM story_elements e JOIN organizations o ON o.element_id = e.id";

    private final DatabaseClient db;
    private final StoryElementRepository elements;

    /** Filters for the list; each is optional and they combine. */
    public record Filter(Long seriesId, Long bookId, Long chapterId, String type, String search) {
    }

    public Mono<Organization> findById(Long id) {
        return db.sql(SELECT + " WHERE e.id = :id").bind("id", id).map(OrganizationRepository::read).one();
    }

    public Flux<Organization> findAllById(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Flux.empty();
        }
        return db.sql(SELECT + " WHERE e.id IN (:ids) ORDER BY e.id").bind("ids", ids).map(OrganizationRepository::read).all();
    }

    /**
     * Ids of the matching organizations, by name. Those whose every series is deleted are left out;
     * those in no series are kept.
     */
    public Flux<Long> findIds(Filter filter) {
        StringBuilder where = new StringBuilder("(NOT EXISTS (SELECT 1 FROM element_series es WHERE es.element_id = e.id)"
                + " OR EXISTS (SELECT 1 FROM element_series es JOIN series s ON s.id = es.series_id"
                + " WHERE es.element_id = e.id AND s.is_deleted = FALSE))");
        Map<String, Object> params = new LinkedHashMap<>();
        addFilter(where, params, "seriesId", "SELECT element_id FROM element_series WHERE series_id", filter.seriesId());
        addFilter(where, params, "bookId", "SELECT element_id FROM element_books WHERE book_id", filter.bookId());
        addFilter(where, params, "chapterId", "SELECT element_id FROM element_chapters WHERE chapter_id", filter.chapterId());
        if (filter.type() != null && !filter.type().isBlank()) {
            where.append(" AND e.type = :type");
            params.put("type", filter.type().trim().toUpperCase(Locale.ROOT));
        }
        if (filter.search() != null && !filter.search().isBlank()) {
            where.append(" AND (LOWER(e.name) LIKE :search OR LOWER(COALESCE(e.description, '')) LIKE :search)");
            params.put("search", "%" + filter.search().trim().toLowerCase(Locale.ROOT) + "%");
        }
        DatabaseClient.GenericExecuteSpec spec = db.sql("SELECT e.id AS id FROM story_elements e"
                + " JOIN organizations o ON o.element_id = e.id WHERE " + where + " ORDER BY LOWER(e.name), e.id");
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            spec = spec.bind(entry.getKey(), entry.getValue());
        }
        return spec.map(row -> row.get("id", Long.class)).all();
    }

    /** Adds a new organization and returns its id. Its series, books and chapters are placed separately. */
    public Mono<Long> insert(String name, String type, String description) {
        return elements.insert(ElementKind.ORGANIZATION, name, type, description, LocalDateTime.now())
                .flatMap(id -> db.sql("INSERT INTO organizations (element_id) VALUES (:id)").bind("id", id).then().thenReturn(id));
    }

    public Mono<Void> update(Long id, String name, String type, String description) {
        return elements.update(id, ElementKind.ORGANIZATION, name, type, description, LocalDateTime.now());
    }

    /** Deletes the organization and, through the database, its places, links and their periods. */
    public Mono<Void> deleteById(Long id) {
        return elements.delete(id, ElementKind.ORGANIZATION).then();
    }

    // The subqueries are constants from this class, never user input.
    private static void addFilter(StringBuilder where, Map<String, Object> params, String param, String subquery, Long id) {
        if (id == null) {
            return;
        }
        where.append(" AND e.id IN (").append(subquery).append(" = :").append(param).append(")");
        params.put(param, id);
    }

    private static Organization read(Readable row) {
        return new Organization(row.get("id", Long.class), row.get("name", String.class), row.get("type", String.class),
                row.get("description", String.class), row.get("created_at", LocalDateTime.class),
                row.get("updated_at", LocalDateTime.class));
    }
}
