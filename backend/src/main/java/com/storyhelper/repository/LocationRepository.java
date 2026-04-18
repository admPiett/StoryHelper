package com.storyhelper.repository;

import com.storyhelper.model.Location;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface LocationRepository extends R2dbcRepository<Location, Long> {

    @Query("SELECT * FROM locations WHERE is_deleted = FALSE ORDER BY name ASC")
    Flux<Location> findAllActive();

    @Query("SELECT * FROM locations WHERE id = :id AND is_deleted = FALSE")
    Mono<Location> findActiveById(Long id);

    @Query("SELECT * FROM locations WHERE is_deleted = FALSE AND (LOWER(name) LIKE LOWER(CONCAT('%', :search, '%')) OR LOWER(COALESCE(description, '')) LIKE LOWER(CONCAT('%', :search, '%'))) ORDER BY name ASC")
    Flux<Location> searchActive(String search);

    @Query("SELECT l.* FROM locations l JOIN location_series ls ON ls.location_id = l.id WHERE ls.series_id = :seriesId AND l.is_deleted = FALSE ORDER BY l.name ASC")
    Flux<Location> findBySeriesId(Long seriesId);

    @Query("SELECT l.* FROM locations l JOIN location_books lb ON lb.location_id = l.id WHERE lb.book_id = :bookId AND l.is_deleted = FALSE ORDER BY l.name ASC")
    Flux<Location> findByBookId(Long bookId);

    @Query("SELECT COUNT(*) FROM locations l JOIN location_series ls ON ls.location_id = l.id WHERE l.is_deleted = FALSE AND LOWER(l.name) = LOWER(:name) AND ls.series_id = :seriesId AND (:excludeId IS NULL OR l.id <> :excludeId)")
    Mono<Long> countByNameInSeries(String name, Long seriesId, Long excludeId);

    @Query("SELECT COUNT(*) FROM locations l JOIN location_books lb ON lb.location_id = l.id WHERE l.is_deleted = FALSE AND LOWER(l.name) = LOWER(:name) AND lb.book_id = :bookId AND (:excludeId IS NULL OR l.id <> :excludeId)")
    Mono<Long> countByNameInBook(String name, Long bookId, Long excludeId);

    @Query("SELECT COUNT(*) FROM locations l WHERE l.is_deleted = FALSE AND LOWER(l.name) = LOWER(:name) AND (:excludeId IS NULL OR l.id <> :excludeId) AND NOT EXISTS (SELECT 1 FROM location_series ls WHERE ls.location_id = l.id) AND NOT EXISTS (SELECT 1 FROM location_books lb WHERE lb.location_id = l.id)")
    Mono<Long> countByNameUnassociated(String name, Long excludeId);
}
