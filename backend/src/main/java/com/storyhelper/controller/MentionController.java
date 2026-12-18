package com.storyhelper.controller;

import com.storyhelper.dto.MentionSourceType;
import com.storyhelper.dto.MentionSuggestionResponse;
import com.storyhelper.dto.RenderedMentionSegmentResponse;
import com.storyhelper.model.ElementMention;
import com.storyhelper.service.MentionRenderService;
import com.storyhelper.service.MentionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;

/** {{Name}} mentions: suggestions while typing, checking a description's mentions, and showing them. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MentionController {

    private final MentionService mentionService;
    private final MentionRenderService mentionRenderService;

    /**
     * Elements of every kind whose names contain q. Given the description's source, those in its own
     * series come first.
     */
    @GetMapping("/mentions/suggestions")
    public Flux<MentionSuggestionResponse> getSuggestions(@RequestParam(required = false) String q,
                                                          @RequestParam(required = false) MentionSourceType sourceType,
                                                          @RequestParam(required = false) Long sourceId) {
        return mentionService.getSuggestions(q, sourceType, sourceId);
    }

    @PostMapping("/descriptions/mentions/resolve")
    @ResponseStatus(HttpStatus.OK)
    public Mono<MentionResolveResponse> resolveMentions(@RequestBody MentionResolveRequest request) {
        return mentionService.resolveMentions(request.sourceType(), request.sourceId(), request.description())
                .map(MentionController::toResolveResponse);
    }

    @PostMapping("/descriptions/preview-render")
    @ResponseStatus(HttpStatus.OK)
    public Mono<List<RenderedMentionSegmentResponse>> previewRender(@RequestBody MentionResolveRequest request) {
        return mentionRenderService.previewSegments(request.sourceType(), request.sourceId(), request.description());
    }

    private static MentionResolveResponse toResolveResponse(List<ElementMention> mentions) {
        List<MentionResolutionItem> items = mentions.stream()
                .map(mention -> new MentionResolutionItem(mention.getTargetElementId(), mention.getMentionText(),
                        mention.getStartOffset(), mention.getEndOffset()))
                .toList();
        return new MentionResolveResponse(items.size(), items);
    }

    public record MentionResolveRequest(MentionSourceType sourceType, Long sourceId, String description) {
    }

    public record MentionResolutionItem(Long elementId, String mentionText, Integer startOffset, Integer endOffset) {
    }

    public record MentionResolveResponse(Integer mentionCount, List<MentionResolutionItem> mentions) {
    }
}
