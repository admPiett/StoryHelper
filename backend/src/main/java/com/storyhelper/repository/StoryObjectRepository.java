package com.storyhelper.repository;

import com.storyhelper.model.StoryObject;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

@Repository
public interface StoryObjectRepository extends R2dbcRepository<StoryObject, Long> {

    @Query("SELECT COUNT(*) FROM story_objects WHERE series_id = :seriesId AND LOWER(name) = LOWER(:name) AND (:excludeId IS NULL OR id <> :excludeId)")
    Mono<Long> countByNameInSeries(String name, Long seriesId, Long excludeId);
}
