package com.storyhelper.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Object filtering done in SQL. Filters combine freely; objects of deleted series are left out. */
@Repository
@RequiredArgsConstructor
public class StoryObjectQueryRepository {

    private final DatabaseClient databaseClient;

    public record Filter(Long seriesId, Long bookId, Long chapterId, Long characterId, String category, String search) {
    }

    /** Ids of the matching objects, by name. */
    public Flux<Long> findIds(Filter filter) {
        StringBuilder where = new StringBuilder("s.is_deleted = FALSE");
        Map<String, Object> params = new LinkedHashMap<>();
        addFilter(where, params, "seriesId", "SELECT element_id FROM element_series WHERE series_id", filter.seriesId());
        addFilter(where, params, "bookId", "SELECT element_id FROM element_books WHERE book_id", filter.bookId());
        addFilter(where, params, "chapterId", "SELECT element_id FROM element_chapters WHERE chapter_id", filter.chapterId());
        // Objects are always the source of their links to characters.
        addFilter(where, params, "characterId", "SELECT source_id FROM element_links WHERE target_id", filter.characterId());
        if (filter.category() != null && !filter.category().isBlank()) {
            where.append(" AND e.type = :category");
            params.put("category", filter.category().trim().toUpperCase(Locale.ROOT));
        }
        if (filter.search() != null && !filter.search().isBlank()) {
            where.append(" AND (LOWER(e.name) LIKE :search OR LOWER(COALESCE(e.description, '')) LIKE :search)");
            params.put("search", "%" + filter.search().trim().toLowerCase(Locale.ROOT) + "%");
        }
        // An object is in exactly one series.
        DatabaseClient.GenericExecuteSpec spec = databaseClient.sql(
                "SELECT e.id AS id FROM story_elements e JOIN story_objects o ON o.element_id = e.id"
                        + " JOIN element_series es ON es.element_id = e.id JOIN series s ON s.id = es.series_id"
                        + " WHERE " + where + " ORDER BY LOWER(e.name), e.id");
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            spec = spec.bind(entry.getKey(), entry.getValue());
        }
        return spec.map(row -> row.get("id", Long.class)).all();
    }

    // The subqueries are constants from this class, never user input.
    private static void addFilter(StringBuilder where, Map<String, Object> params, String param, String subquery, Long id) {
        if (id == null) {
            return;
        }
        where.append(" AND e.id IN (").append(subquery).append(" = :").append(param).append(")");
        params.put(param, id);
    }
}
