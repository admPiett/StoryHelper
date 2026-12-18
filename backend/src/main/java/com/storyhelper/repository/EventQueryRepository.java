package com.storyhelper.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Event filtering done in SQL. Filters combine freely.
 */
@Repository
@RequiredArgsConstructor
public class EventQueryRepository {

    private final DatabaseClient db;

    public record Filter(Long seriesId, Long bookId, Long chapterId, Long characterId, Long locationId,
                         String type, String search) {
    }

    /** Ids of the events matching the filter, in no particular order: the service sorts them by timeline. */
    public Flux<Long> findIds(Filter filter) {
        StringBuilder where = new StringBuilder("1 = 1");
        Map<String, Object> params = new LinkedHashMap<>();

        addFilter(where, params, "seriesId", "SELECT element_id FROM element_series WHERE series_id", filter.seriesId());
        addFilter(where, params, "bookId", "SELECT element_id FROM element_books WHERE book_id", filter.bookId());
        addFilter(where, params, "chapterId", "SELECT element_id FROM element_chapters WHERE chapter_id", filter.chapterId());
        // Events are always the source of their links to characters and locations.
        addFilter(where, params, "characterId", "SELECT source_id FROM element_links WHERE target_id", filter.characterId());
        addFilter(where, params, "locationId", "SELECT source_id FROM element_links WHERE target_id", filter.locationId());

        if (filter.type() != null && !filter.type().isBlank()) {
            where.append(" AND e.type = :type");
            params.put("type", filter.type());
        }
        if (filter.search() != null && !filter.search().isBlank()) {
            where.append(" AND (LOWER(e.name) LIKE :search OR LOWER(COALESCE(e.description, '')) LIKE :search)");
            params.put("search", "%" + filter.search().trim().toLowerCase(Locale.ROOT) + "%");
        }

        DatabaseClient.GenericExecuteSpec spec = db.sql("SELECT e.id AS id FROM story_elements e"
                + " JOIN events v ON v.element_id = e.id WHERE " + where);
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            spec = spec.bind(entry.getKey(), entry.getValue());
        }
        return spec.map(row -> row.get("id", Long.class)).all();
    }

    private static void addFilter(StringBuilder where, Map<String, Object> params, String param, String subquery, Long id) {
        if (id == null) {
            return;
        }
        where.append(" AND e.id IN (").append(subquery).append(" = :").append(param).append(")");
        params.put(param, id);
    }
}
