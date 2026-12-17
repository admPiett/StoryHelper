package com.storyhelper.repository;

import com.storyhelper.model.EventRelationship;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface EventRelationshipRepository extends R2dbcRepository<EventRelationship, Long> {

    /** Every relationship the event takes part in, on either side. */
    @Query("SELECT * FROM event_relationships WHERE source_event_id = :eventId OR target_event_id = :eventId")
    Flux<EventRelationship> findByEventId(Long eventId);

    @Query("SELECT COUNT(*) FROM event_relationships "
            + "WHERE source_event_id = :sourceEventId AND target_event_id = :targetEventId AND relationship_type = :type")
    Mono<Long> countExisting(Long sourceEventId, Long targetEventId, String type);

    /** Every Before and At the same time as relationship: the input to the timeline order. */
    @Query("SELECT * FROM event_relationships WHERE relationship_type IN ('BEFORE', 'SAME_TIME')")
    Flux<EventRelationship> findTimelineLinks();

    /** Forward neighbours along one relationship type; used for loop detection. */
    @Query("SELECT target_event_id FROM event_relationships WHERE source_event_id = :sourceEventId AND relationship_type = :type")
    Flux<Long> findTargetIds(Long sourceEventId, String type);

    @Modifying
    @Query("DELETE FROM event_relationships WHERE source_event_id = :eventId OR target_event_id = :eventId")
    Mono<Integer> deleteByEventId(Long eventId);
}
