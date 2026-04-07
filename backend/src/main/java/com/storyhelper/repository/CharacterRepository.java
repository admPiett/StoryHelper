package com.storyhelper.repository;

import com.storyhelper.model.Character;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface CharacterRepository extends R2dbcRepository<Character, Long> {

    Flux<Character> findByFirstNameContainingIgnoreCaseOrLastNameContainingIgnoreCase(
            String firstName, String lastName);

    /**
     * Find all characters in a specific series.
     */
    @Query("SELECT * FROM characters WHERE series_id = :seriesId ORDER BY first_name ASC")
    Flux<Character> findBySeriesId(Long seriesId);

    /**
     * Count characters in a series.
     */
    @Query("SELECT COUNT(*) FROM characters WHERE series_id = :seriesId")
    Mono<Long> countBySeriesId(Long seriesId);

        @Query("""
            SELECT *
            FROM characters
                WHERE LOWER(COALESCE(title, '')) LIKE LOWER(CONCAT('%', TRIM(:query), '%'))
                   OR LOWER(COALESCE(first_name, '')) LIKE LOWER(CONCAT('%', TRIM(:query), '%'))
                   OR LOWER(COALESCE(middle_name, '')) LIKE LOWER(CONCAT('%', TRIM(:query), '%'))
                   OR LOWER(COALESCE(last_name, '')) LIKE LOWER(CONCAT('%', TRIM(:query), '%'))
            ORDER BY first_name ASC, last_name ASC
            """)
        Flux<Character> findByDisplayNameLike(String query);

        @Query("""
            SELECT *
            FROM characters
            WHERE LOWER(TRIM(CONCAT(COALESCE(title, ''), ' ', COALESCE(first_name, ''), ' ', COALESCE(middle_name, ''), ' ', COALESCE(last_name, ''))))
                = LOWER(TRIM(:displayName))
            """)
        Flux<Character> findByDisplayNameExact(String displayName);
}
