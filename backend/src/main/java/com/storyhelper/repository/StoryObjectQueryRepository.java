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
        if (filter.seriesId() != null) {
            where.append(" AND o.series_id = :seriesId");
            params.put("seriesId", filter.seriesId());
        }
        addLinkFilter(where, params, "object_books", "object_id", "book_id", "bookId", filter.bookId());
        addLinkFilter(where, params, "object_chapters", "object_id", "chapter_id", "chapterId", filter.chapterId());
        addLinkFilter(where, params, "object_characters", "object_id", "character_id", "characterId", filter.characterId());
        if (filter.category() != null && !filter.category().isBlank()) {
            where.append(" AND o.category = :category");
            params.put("category", filter.category().trim().toUpperCase(Locale.ROOT));
        }
        if (filter.search() != null && !filter.search().isBlank()) {
            where.append(" AND (LOWER(o.name) LIKE :search OR LOWER(COALESCE(o.description, '')) LIKE :search)");
            params.put("search", "%" + filter.search().trim().toLowerCase(Locale.ROOT) + "%");
        }
        DatabaseClient.GenericExecuteSpec spec = databaseClient.sql(
                "SELECT o.id AS id FROM story_objects o JOIN series s ON s.id = o.series_id WHERE " + where
                        + " ORDER BY LOWER(o.name), o.id");
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            spec = spec.bind(entry.getKey(), entry.getValue());
        }
        return spec.map(row -> row.get("id", Long.class)).all();
    }

    // Table and column names are constants from this class, never user input.
    private static void addLinkFilter(StringBuilder where, Map<String, Object> params, String table,
                                      String objectColumn, String column, String param, Long id) {
        if (id == null) {
            return;
        }
        where.append(" AND o.id IN (SELECT ").append(objectColumn).append(" FROM ").append(table)
                .append(" WHERE ").append(column).append(" = :").append(param).append(")");
        params.put(param, id);
    }
}
