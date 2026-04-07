package com.storyhelper.repository;

import com.storyhelper.model.CharacterMention;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface CharacterMentionRepository extends R2dbcRepository<CharacterMention, Long> {

    Flux<CharacterMention> findBySourceTypeAndSourceId(String sourceType, Long sourceId);

    Flux<CharacterMention> findByTargetCharacterId(Long targetCharacterId);

    Mono<Void> deleteBySourceTypeAndSourceId(String sourceType, Long sourceId);
}
