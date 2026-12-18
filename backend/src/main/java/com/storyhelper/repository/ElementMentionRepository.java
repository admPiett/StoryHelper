package com.storyhelper.repository;

import com.storyhelper.model.ElementMention;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface ElementMentionRepository extends R2dbcRepository<ElementMention, Long> {

    Flux<ElementMention> findBySourceTypeAndSourceId(String sourceType, Long sourceId);

    Flux<ElementMention> findByTargetElementId(Long targetElementId);

    Mono<Void> deleteBySourceTypeAndSourceId(String sourceType, Long sourceId);
}
