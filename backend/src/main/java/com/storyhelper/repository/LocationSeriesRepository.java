package com.storyhelper.repository;

import com.storyhelper.model.LocationSeries;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface LocationSeriesRepository extends R2dbcRepository<LocationSeries, Long> {

    @Query("SELECT * FROM location_series WHERE location_id = :locationId")
    Flux<LocationSeries> findByLocationId(Long locationId);

    @Query("SELECT * FROM location_series WHERE series_id = :seriesId")
    Flux<LocationSeries> findBySeriesId(Long seriesId);

    @Query("SELECT COUNT(*) FROM location_series WHERE location_id = :locationId AND series_id = :seriesId")
    Mono<Long> countByLocationIdAndSeriesId(Long locationId, Long seriesId);

    @Query("DELETE FROM location_series WHERE location_id = :locationId AND series_id = :seriesId")
    Mono<Void> deleteByLocationIdAndSeriesId(Long locationId, Long seriesId);
}
