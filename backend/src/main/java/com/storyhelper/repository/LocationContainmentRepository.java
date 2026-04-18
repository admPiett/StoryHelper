package com.storyhelper.repository;

import com.storyhelper.model.LocationContainment;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface LocationContainmentRepository extends R2dbcRepository<LocationContainment, Long> {

    @Query("SELECT * FROM location_containment WHERE parent_location_id = :parentLocationId")
    Flux<LocationContainment> findByParentLocationId(Long parentLocationId);

    @Query("SELECT * FROM location_containment WHERE child_location_id = :childLocationId")
    Flux<LocationContainment> findByChildLocationId(Long childLocationId);

    @Query("SELECT COUNT(*) FROM location_containment WHERE parent_location_id = :parentLocationId AND child_location_id = :childLocationId")
    Mono<Long> countByParentLocationIdAndChildLocationId(Long parentLocationId, Long childLocationId);

    @Query("DELETE FROM location_containment WHERE parent_location_id = :parentLocationId AND child_location_id = :childLocationId")
    Mono<Void> deleteByParentLocationIdAndChildLocationId(Long parentLocationId, Long childLocationId);
}
