package com.storyhelper.repository;

import com.storyhelper.model.ElementKind;
import com.storyhelper.model.StoryObject;
import io.r2dbc.spi.Readable;
import lombok.RequiredArgsConstructor;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Objects: the element row (whose type is the object's category) and the {@code story_objects}
 * row, read with one join and written together in the caller's transaction.
 */
@Repository
@RequiredArgsConstructor
public class StoryObjectRepository {

    private static final String SELECT = "SELECT e.id, e.name, e.type, e.description, e.created_at, e.updated_at,"
            + " (SELECT MIN(s.series_id) FROM element_series s WHERE s.element_id = e.id) AS series_id"
            + " FROM story_elements e JOIN story_objects o ON o.element_id = e.id";

    private final DatabaseClient db;
    private final StoryElementRepository elements;
    private final ElementSeriesRepository seriesLinks;

    public Mono<StoryObject> findById(Long id) {
        return db.sql(SELECT + " WHERE e.id = :id").bind("id", id).map(StoryObjectRepository::read).one();
    }

    public Flux<StoryObject> findAllById(Iterable<Long> ids) {
        List<Long> list = new ArrayList<>();
        ids.forEach(list::add);
        if (list.isEmpty()) {
            return Flux.empty();
        }
        return db.sql(SELECT + " WHERE e.id IN (:ids) ORDER BY e.id").bind("ids", list).map(StoryObjectRepository::read).all();
    }

    /** Objects in the series with the name, ignoring case, other than excludeId. */
    public Mono<Long> countByNameInSeries(String name, Long seriesId, Long excludeId) {
        return elements.countByNameInSeries(ElementKind.OBJECT, name, seriesId, excludeId);
    }

    /**
     * Inserts a new object, in its series, or updates an existing one. On update the series isn't
     * changed here: moving an object to another series is a placement change, made with its books
     * and chapters by {@code ElementPlacementService}.
     */
    public Mono<StoryObject> save(StoryObject object) {
        return Mono.defer(() -> {
            LocalDateTime now = LocalDateTime.now();
            object.setUpdatedAt(now);
            if (object.getId() == null) {
                object.setCreatedAt(now);
                return elements.insert(ElementKind.OBJECT, object.getName(), object.getCategory(), object.getDescription(), now)
                        .flatMap(id -> db.sql("INSERT INTO story_objects (element_id) VALUES (:id)").bind("id", id).then()
                                .then(object.getSeriesId() == null ? Mono.empty() : seriesLinks.insert(id, object.getSeriesId()))
                                .then(Mono.fromSupplier(() -> {
                                    object.setId(id);
                                    return object;
                                })));
            }
            return elements.update(object.getId(), ElementKind.OBJECT, object.getName(), object.getCategory(),
                    object.getDescription(), now).thenReturn(object);
        });
    }

    /** Deletes the object and, through the database, its links and places. */
    public Mono<Void> deleteById(Long id) {
        return elements.delete(id, ElementKind.OBJECT).then();
    }

    private static StoryObject read(Readable row) {
        return StoryObject.builder()
                .id(row.get("id", Long.class))
                .seriesId(row.get("series_id", Long.class))
                .name(row.get("name", String.class))
                .category(row.get("type", String.class))
                .description(row.get("description", String.class))
                .createdAt(row.get("created_at", LocalDateTime.class))
                .updatedAt(row.get("updated_at", LocalDateTime.class))
                .build();
    }
}
