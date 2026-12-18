package com.storyhelper.repository;

import com.storyhelper.model.ElementKind;
import lombok.RequiredArgsConstructor;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Elements of every kind, filtered and paged in SQL. */
@Repository
@RequiredArgsConstructor
public class ElementQueryRepository {

    private final DatabaseClient db;

    /**
     * Every filter is optional and they combine. No kinds means every kind; search matches part of the
     * name, ignoring case.
     */
    public record Filter(Collection<ElementKind> kinds, Long seriesId, Long bookId, Long chapterId, String search) {
    }

    public record Row(Long id, ElementKind kind, String name, String type) {
    }

    public Mono<Long> count(Filter filter) {
        Where where = where(filter);
        return bind(db.sql("SELECT COUNT(*) AS n FROM story_elements e" + where.sql()), where.params())
                .map(row -> row.get("n", Long.class))
                .one();
    }

    /** One page of the matching elements, by name. */
    public Flux<Row> find(Filter filter, long offset, int limit) {
        Where where = where(filter);
        // offset and limit are numbers worked out by the caller, never request text.
        return bind(db.sql("SELECT e.id, e.kind, e.name, e.type FROM story_elements e" + where.sql()
                        + " ORDER BY LOWER(e.name), e.id LIMIT " + limit + " OFFSET " + offset), where.params())
                .map(row -> new Row(
                        row.get("id", Long.class),
                        ElementKind.valueOf(row.get("kind", String.class)),
                        row.get("name", String.class),
                        row.get("type", String.class)))
                .all();
    }

    private record Where(String sql, Map<String, Object> params) {
    }

    private static Where where(Filter filter) {
        List<String> conditions = new ArrayList<>();
        Map<String, Object> params = new LinkedHashMap<>();
        if (filter.kinds() != null && !filter.kinds().isEmpty()) {
            conditions.add("e.kind IN (:kinds)");
            params.put("kinds", filter.kinds().stream().map(Enum::name).toList());
        }
        placedIn(conditions, params, "seriesId", "SELECT element_id FROM element_series WHERE series_id", filter.seriesId());
        placedIn(conditions, params, "bookId", "SELECT element_id FROM element_books WHERE book_id", filter.bookId());
        placedIn(conditions, params, "chapterId", "SELECT element_id FROM element_chapters WHERE chapter_id", filter.chapterId());
        if (filter.search() != null && !filter.search().isBlank()) {
            conditions.add("LOWER(e.name) LIKE :search");
            params.put("search", "%" + filter.search().trim().toLowerCase(Locale.ROOT) + "%");
        }
        return new Where(conditions.isEmpty() ? "" : " WHERE " + String.join(" AND ", conditions), params);
    }

    // The subqueries are constants from this class, never request text.
    private static void placedIn(List<String> conditions, Map<String, Object> params, String param, String subquery, Long id) {
        if (id != null) {
            conditions.add("e.id IN (" + subquery + " = :" + param + ")");
            params.put(param, id);
        }
    }

    private static DatabaseClient.GenericExecuteSpec bind(DatabaseClient.GenericExecuteSpec spec, Map<String, Object> params) {
        for (Map.Entry<String, Object> param : params.entrySet()) {
            spec = spec.bind(param.getKey(), param.getValue());
        }
        return spec;
    }
}
