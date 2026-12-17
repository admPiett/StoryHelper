package com.storyhelper.service;

import com.storyhelper.dto.MentionSourceType;
import com.storyhelper.model.CharacterMention;
import com.storyhelper.repository.CharacterMentionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MentionSyncService {

    private final CharacterMentionRepository characterMentionRepository;

    @Transactional
    public Mono<Void> replaceSourceMentions(MentionSourceType sourceType, Long sourceId, List<CharacterMention> mentions) {
        List<CharacterMention> safeMentions = mentions == null ? List.of() : mentions;
        return characterMentionRepository.deleteBySourceTypeAndSourceId(sourceType.name(), sourceId)
                .thenMany(Flux.fromIterable(safeMentions))
                .flatMap(characterMentionRepository::save)
                .then();
    }

    public Flux<CharacterMention> getSourceMentions(MentionSourceType sourceType, Long sourceId) {
        return characterMentionRepository.findBySourceTypeAndSourceId(sourceType.name(), sourceId);
    }
}
