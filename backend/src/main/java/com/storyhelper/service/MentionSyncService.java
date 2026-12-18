package com.storyhelper.service;

import com.storyhelper.dto.MentionSourceType;
import com.storyhelper.model.ElementMention;
import com.storyhelper.repository.ElementMentionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MentionSyncService {

    private final ElementMentionRepository elementMentionRepository;

    @Transactional
    public Mono<Void> replaceSourceMentions(MentionSourceType sourceType, Long sourceId, List<ElementMention> mentions) {
        List<ElementMention> safeMentions = mentions == null ? List.of() : mentions;
        return elementMentionRepository.deleteBySourceTypeAndSourceId(sourceType.name(), sourceId)
                .thenMany(Flux.fromIterable(safeMentions))
                .flatMap(elementMentionRepository::save)
                .then();
    }

    public Flux<ElementMention> getSourceMentions(MentionSourceType sourceType, Long sourceId) {
        return elementMentionRepository.findBySourceTypeAndSourceId(sourceType.name(), sourceId);
    }
}
