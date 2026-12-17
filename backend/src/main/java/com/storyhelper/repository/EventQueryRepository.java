package com.storyhelper.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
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

    private final R2dbcEntityTemplate template;

    public record Filter(Long seriesId, Long bookId, Long chapterId, Long characterId, Long locationId,
                         String type, String search) {
    }

    /** Ids of the events matching the filter, in no particular order: the service sorts them by timeline. */
    public Flux<Long> findIds(Filter filter) {
        StringBuilder where = new StringBuilder("e.is_deleted = FALSE");
        Map<String, Object> params = new LinkedHashMap<>();

        addLinkFilter(where, params, EventLink.SERIES, filter.seriesId());
        addLinkFilter(where, params, EventLink.BOOK, filter.bookId());
        addLinkFilter(where, params, EventLink.CHAPTER, filter.chapterId());
        addLinkFilter(where, params, EventLink.CHARACTER, filter.characterId());
        addLinkFilter(where, params, EventLink.LOCATION, filter.locationId());

        if (filter.type() != null && !filter.type().isBlank()) {
            where.append(" AND e.type = :type");
            params.put("type", filter.type());
        }
        if (filter.search() != null && !filter.search().isBlank()) {
            where.append(" AND (LOWER(e.name) LIKE :search OR LOWER(COALESCE(e.description, '')) LIKE :search)");
            params.put("search", "%" + filter.search().trim().toLowerCase(Locale.ROOT) + "%");
        }

        return bindAll(template.getDatabaseClient().sql("SELECT e.id AS id FROM events e WHERE " + where), params)
                .map(row -> row.get("id", Long.class))
                .all();
    }

    private static void addLinkFilter(StringBuilder where, Map<String, Object> params, EventLink link, Long id) {
        if (id == null) {
            return;
        }
        String param = link.name().toLowerCase(Locale.ROOT) + "Id";
        where.append(" AND e.id IN (SELECT event_id FROM ").append(link.table())
                .append(" WHERE ").append(link.column()).append(" = :").append(param).append(")");
        params.put(param, id);
    }

    private static DatabaseClient.GenericExecuteSpec bindAll(DatabaseClient.GenericExecuteSpec spec, Map<String, Object> params) {
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            spec = spec.bind(entry.getKey(), entry.getValue());
        }
        return spec;
    }
}
