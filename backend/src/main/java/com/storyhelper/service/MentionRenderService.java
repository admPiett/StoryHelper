package com.storyhelper.service;

import com.storyhelper.dto.MentionSourceType;
import com.storyhelper.dto.RenderedMentionSegmentResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits a description into text and mentions for showing it: each mention links to the element it
 * names, as seen from the description's own series, or is shown as missing.
 */
@Service
@RequiredArgsConstructor
public class MentionRenderService {

    private final MentionParser mentionParser;
    private final MentionResolver resolver;

    public Mono<List<RenderedMentionSegmentResponse>> previewSegments(MentionSourceType sourceType, Long sourceId, String description) {
        if (description == null || description.isEmpty()) {
            return Mono.just(List.of());
        }
        return resolver.resolve(sourceType, sourceId, mentionParser.parseTokens(description))
                .map(matches -> toSegments(description, matches));
    }

    private static List<RenderedMentionSegmentResponse> toSegments(String description, List<MentionResolver.Match> matches) {
        List<RenderedMentionSegmentResponse> segments = new ArrayList<>();
        int cursor = 0;
        for (MentionResolver.Match match : matches) {
            MentionParser.MentionToken token = match.token();
            if (token.startOffset() > cursor) {
                segments.add(RenderedMentionSegmentResponse.text(description.substring(cursor, token.startOffset())));
            }
            String text = description.substring(token.startOffset(), token.endOffset());
            segments.add(match.found()
                    ? RenderedMentionSegmentResponse.link(text, match.element().id(), match.element().kind())
                    : RenderedMentionSegmentResponse.missing(text));
            cursor = token.endOffset();
        }
        if (cursor < description.length()) {
            segments.add(RenderedMentionSegmentResponse.text(description.substring(cursor)));
        }
        return segments;
    }
}
