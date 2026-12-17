package com.storyhelper.service;

import com.storyhelper.dto.MentionSourceType;
import com.storyhelper.dto.MentionSuggestionResponse;
import com.storyhelper.exception.MentionAmbiguityException;
import com.storyhelper.model.Character;
import com.storyhelper.model.CharacterMention;
import com.storyhelper.repository.CharacterMentionRepository;
import com.storyhelper.repository.CharacterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class MentionService {

    private final MentionParser mentionParser;
    private final CharacterRepository characterRepository;
    private final CharacterMentionRepository characterMentionRepository;

    public Flux<MentionSuggestionResponse> getSuggestions(String query) {
        String normalizedQuery = query == null ? "" : query.trim();
        return characterRepository.findByDisplayNameLike(normalizedQuery)
                .map(this::toSuggestion)
                .take(10);
    }

    public Mono<List<CharacterMention>> resolveMentions(MentionSourceType sourceType, Long sourceId, String description) {
        List<MentionParser.MentionToken> tokens = mentionParser.parseTokens(description);
        if (tokens.isEmpty()) {
            return Mono.just(List.of());
        }

        return Flux.fromIterable(tokens)
            .doOnNext(token -> log.info("Resolving mention token: '{}'", token.value()))
            .concatMap(token -> characterRepository.findAll()
                .filter(candidate -> normalizeDisplayName(buildDisplayName(candidate))
                    .equals(normalizeDisplayName(token.value())))
                        .collectList()
                        .map(matches -> toResolvedMention(sourceType, sourceId, token, matches)))
                .collectList();
    }

    @Transactional
    public Mono<List<CharacterMention>> replaceSourceMentions(
            MentionSourceType sourceType,
            Long sourceId,
            String description
    ) {
        return resolveMentions(sourceType, sourceId, description)
                .flatMap(resolved -> characterMentionRepository
                        .deleteBySourceTypeAndSourceId(sourceType.name(), sourceId)
                        .thenMany(characterMentionRepository.saveAll(resolved))
                        .collectList());
    }

    private MentionSuggestionResponse toSuggestion(Character character) {
        String displayName = buildDisplayName(character);
        return MentionSuggestionResponse.builder()
                .characterId(character.getId())
                .displayName(displayName)
                .disambiguationLabel("ID " + character.getId())
                .build();
    }

    private CharacterMention toResolvedMention(
            MentionSourceType sourceType,
            Long sourceId,
            MentionParser.MentionToken token,
            List<Character> matches
    ) {
        if (matches.isEmpty()) {
            throw new IllegalArgumentException("Unresolved mention token: " + token.value());
        }
        if (matches.size() > 1) {
            throw new MentionAmbiguityException("Ambiguous mention token: " + token.value());
        }

        Character target = matches.get(0);
        LocalDateTime now = LocalDateTime.now();

        return CharacterMention.builder()
                .sourceType(sourceType.name())
                .sourceId(sourceId)
                .targetCharacterId(target.getId())
                .mentionText(token.value())
                .startOffset(token.startOffset())
                .endOffset(token.endOffset())
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    private String buildDisplayName(Character character) {
        StringBuilder sb = new StringBuilder();
        appendPart(sb, character.getTitle());
        appendPart(sb, character.getFirstName());
        appendPart(sb, character.getMiddleName());
        appendPart(sb, character.getLastName());
        return sb.toString().trim();
    }

    private void appendPart(StringBuilder sb, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        if (!sb.isEmpty()) {
            sb.append(' ');
        }
        sb.append(value.trim());
    }

    private String normalizeDisplayName(String value) {
        if (value == null) {
            return "";
        }
        return value.trim().replaceAll("\\\\s+", " ").toLowerCase();
    }
}
