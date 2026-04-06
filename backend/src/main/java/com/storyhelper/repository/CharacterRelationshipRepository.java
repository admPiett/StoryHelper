package com.storyhelper.repository;

import com.storyhelper.model.CharacterRelationship;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface CharacterRelationshipRepository extends R2dbcRepository<CharacterRelationship, Long> {

    Flux<CharacterRelationship> findBySourceCharacterId(Long sourceCharacterId);

    Flux<CharacterRelationship> findByTargetCharacterId(Long targetCharacterId);

    Mono<Void> deleteBySourceCharacterIdAndTargetCharacterIdAndRelationshipType(
            Long sourceCharacterId, Long targetCharacterId, String relationshipType);
}
