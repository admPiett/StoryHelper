package com.storyhelper.service;

import com.storyhelper.dto.RenderedMentionSegmentResponse;
import com.storyhelper.model.Character;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MentionRenderService {

    private final MentionParser mentionParser;
    private final com.storyhelper.repository.CharacterRepository characterRepository;

    public Mono<List<RenderedMentionSegmentResponse>> previewSegments(String sourceDescription) {
        if (sourceDescription == null || sourceDescription.isEmpty()) {
            return Mono.just(List.of());
        }

        List<MentionParser.MentionToken> tokens = mentionParser.parseTokens(sourceDescription);
        if (tokens.isEmpty()) {
            return Mono.just(List.of(RenderedMentionSegmentResponse.builder()
                    .type("TEXT")
                    .text(sourceDescription)
                    .build()));
        }

        return reactor.core.publisher.Flux.fromIterable(tokens)
            .concatMap(token -> characterRepository.findAll()
                .filter(candidate -> normalizeDisplayName(buildDisplayName(candidate))
                    .equals(normalizeDisplayName(token.value())))
                        .collectList()
                        .map(matches -> new MentionRenderDecision(token, matches)))
                .collectList()
                .map(decisions -> toSegments(sourceDescription, decisions));
    }

    private List<RenderedMentionSegmentResponse> toSegments(
            String sourceDescription,
            List<MentionRenderDecision> decisions
    ) {
        List<RenderedMentionSegmentResponse> segments = new ArrayList<>();
        int cursor = 0;

        for (MentionRenderDecision decision : decisions) {
            MentionParser.MentionToken token = decision.token();

            if (token.startOffset() > cursor) {
                segments.add(RenderedMentionSegmentResponse.builder()
                        .type("TEXT")
                        .text(sourceDescription.substring(cursor, token.startOffset()))
                        .build());
            }

            String tokenText = sourceDescription.substring(token.startOffset(), token.endOffset());
            if (decision.matches().size() == 1) {
                Long characterId = decision.matches().get(0).getId();
                segments.add(RenderedMentionSegmentResponse.builder()
                        .type("MENTION_LINK")
                        .text(tokenText)
                        .characterId(characterId)
                        .href("/characters?characterId=" + characterId)
                        .build());
            } else {
                segments.add(RenderedMentionSegmentResponse.builder()
                        .type("MENTION_MISSING")
                        .text(tokenText)
                        .build());
            }

            cursor = token.endOffset();
        }

        if (cursor < sourceDescription.length()) {
            segments.add(RenderedMentionSegmentResponse.builder()
                    .type("TEXT")
                    .text(sourceDescription.substring(cursor))
                    .build());
        }

        return segments;
    }

    private record MentionRenderDecision(MentionParser.MentionToken token, List<Character> matches) {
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
