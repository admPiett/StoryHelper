package com.storyhelper.repository;

import com.storyhelper.model.ElementKind;
import com.storyhelper.model.Location;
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
 * Locations: the element row and the {@code locations} row, read with one join and written
 * together in the caller's transaction.
 */
@Repository
@RequiredArgsConstructor
public class LocationRepository {

    private static final String SELECT = "SELECT e.id, e.name, e.type, e.description, e.created_at, e.updated_at"
            + " FROM story_elements e JOIN locations l ON l.element_id = e.id";

    private final DatabaseClient db;
    private final StoryElementRepository elements;

    public Mono<Location> findById(Long id) {
        return db.sql(SELECT + " WHERE e.id = :id").bind("id", id).map(LocationRepository::read).one();
    }

    public Flux<Location> findAllById(Iterable<Long> ids) {
        List<Long> list = new ArrayList<>();
        ids.forEach(list::add);
        if (list.isEmpty()) {
            return Flux.empty();
        }
        return db.sql(SELECT + " WHERE e.id IN (:ids) ORDER BY e.id").bind("ids", list).map(LocationRepository::read).all();
    }

    public Flux<Location> findAll() {
        return db.sql(SELECT + " ORDER BY e.name, e.id").map(LocationRepository::read).all();
    }

    /** Locations whose name or description contains the text, ignoring case. */
    public Flux<Location> search(String search) {
        return db.sql(SELECT + " WHERE LOWER(e.name) LIKE LOWER(CONCAT('%', :search, '%'))"
                        + " OR LOWER(COALESCE(e.description, '')) LIKE LOWER(CONCAT('%', :search, '%')) ORDER BY e.name, e.id")
                .bind("search", search)
                .map(LocationRepository::read)
                .all();
    }

    public Flux<Location> findBySeriesId(Long seriesId) {
        return db.sql(SELECT + " WHERE e.id IN (SELECT element_id FROM element_series WHERE series_id = :seriesId) ORDER BY e.name, e.id")
                .bind("seriesId", seriesId)
                .map(LocationRepository::read)
                .all();
    }

    public Flux<Location> findByBookId(Long bookId) {
        return db.sql(SELECT + " WHERE e.id IN (SELECT element_id FROM element_books WHERE book_id = :bookId) ORDER BY e.name, e.id")
                .bind("bookId", bookId)
                .map(LocationRepository::read)
                .all();
    }

    public Mono<Long> countByNameInSeries(String name, Long seriesId, Long excludeId) {
        return elements.countByNameInSeries(ElementKind.LOCATION, name, seriesId, excludeId);
    }

    public Mono<Long> countByNameInBook(String name, Long bookId, Long excludeId) {
        return elements.countByNameInBook(ElementKind.LOCATION, name, bookId, excludeId);
    }

    /** Locations with the name that are in no series and no book. */
    public Mono<Long> countByNameUnassociated(String name, Long excludeId) {
        return elements.countByNameUnplaced(ElementKind.LOCATION, name, excludeId);
    }

    /** Inserts a new location or updates an existing one. */
    public Mono<Location> save(Location location) {
        return Mono.defer(() -> {
            LocalDateTime now = LocalDateTime.now();
            location.setUpdatedAt(now);
            if (location.getId() == null) {
                location.setCreatedAt(now);
                return elements.insert(ElementKind.LOCATION, location.getName(), location.getType(), location.getDescription(), now)
                        .flatMap(id -> db.sql("INSERT INTO locations (element_id) VALUES (:id)").bind("id", id).then()
                                .then(Mono.fromSupplier(() -> {
                                    location.setId(id);
                                    return location;
                                })));
            }
            return elements.update(location.getId(), ElementKind.LOCATION, location.getName(), location.getType(),
                    location.getDescription(), now).thenReturn(location);
        });
    }

    /** Deletes the location and, through the database, everything that refers to it. */
    public Mono<Void> deleteById(Long id) {
        return elements.delete(id, ElementKind.LOCATION).then();
    }

    private static Location read(Readable row) {
        return Location.builder()
                .id(row.get("id", Long.class))
                .name(row.get("name", String.class))
                .type(row.get("type", String.class))
                .description(row.get("description", String.class))
                .createdAt(row.get("created_at", LocalDateTime.class))
                .updatedAt(row.get("updated_at", LocalDateTime.class))
                .build();
    }
}
