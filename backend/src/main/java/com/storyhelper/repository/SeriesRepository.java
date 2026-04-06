package com.storyhelper.repository;

import com.storyhelper.model.Series;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;

@Repository
public interface SeriesRepository extends R2dbcRepository<Series, Long> {

    /**
     * Find all active (non-deleted) series, ordered by creation date.
     */
    @Query("SELECT * FROM series WHERE is_deleted = FALSE ORDER BY created_at ASC")
    Flux<Series> findAllActive();

    @Query("SELECT COUNT(*) FROM series WHERE is_deleted = FALSE AND LOWER(TRIM(title)) = LOWER(TRIM(:title))")
    reactor.core.publisher.Mono<Long> countByNormalizedTitle(String title);
}
