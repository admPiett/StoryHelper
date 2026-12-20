package com.storyhelper.controller;

import com.storyhelper.dto.MentionSourceType;
import com.storyhelper.dto.MentionSuggestionResponse;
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

/** {{text|id}} mentions: suggestions while typing, and checking a description's mentions. */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MentionController {

    private final MentionService mentionService;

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

    /**
     * Checks a description's mentions without saving it: 400 for a mention by name that names
     * nothing, 409 for one that names several. Gives the description as it would be stored, with
     * every mention's id, and its mentions of elements that exist.
     */
    @PostMapping("/descriptions/mentions/resolve")
    @ResponseStatus(HttpStatus.OK)
    public Mono<MentionResolveResponse> resolveMentions(@RequestBody MentionResolveRequest request) {
        return mentionService.resolveMentions(request.sourceType(), request.sourceId(), request.description())
                .map(MentionController::toResolveResponse);
    }

    private static MentionResolveResponse toResolveResponse(MentionService.Prepared prepared) {
        List<MentionResolutionItem> items = prepared.mentions().stream()
                .map(mention -> new MentionResolutionItem(mention.getTargetElementId(), mention.getMentionText(),
                        mention.getStartOffset(), mention.getEndOffset()))
                .toList();
        return new MentionResolveResponse(prepared.text(), items.size(), items);
    }

    public record MentionResolveRequest(MentionSourceType sourceType, Long sourceId, String description) {
    }

    public record MentionResolutionItem(Long elementId, String mentionText, Integer startOffset, Integer endOffset) {
    }

    public record MentionResolveResponse(String description, Integer mentionCount, List<MentionResolutionItem> mentions) {
    }
}
