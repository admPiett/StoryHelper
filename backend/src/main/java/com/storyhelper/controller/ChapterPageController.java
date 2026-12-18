package com.storyhelper.controller;

import com.storyhelper.dto.ChapterLinkRequest;
import com.storyhelper.dto.ChapterPageResponse;
import com.storyhelper.service.ChapterPageService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;


/**
 * The chapter pages: overview and details ({@code /page}) and the elements in the chapter, of every kind.
 * The outline and text are served by {@link DocumentController}.
 */
@RestController
@RequestMapping("/api/chapters/{chapterId}")
@RequiredArgsConstructor
@CrossOrigin(origins = "http://localhost:5173")
public class ChapterPageController {

    private static final ChapterLinkRequest NO_DETAILS = new ChapterLinkRequest(null, null, null);

    private final ChapterPageService pageService;

    @GetMapping("/page")
    public Mono<ChapterPageResponse> getPage(@PathVariable Long chapterId) {
        return pageService.getPage(chapterId);
    }

    /** When the chapter happens: { "prelude": false, "startDay": 3, "endDay": 4 }. Replaces all three. */
    @PutMapping("/timing")
    public Mono<ChapterPageResponse> saveTiming(@PathVariable Long chapterId, @RequestBody(required = false) ChapterTimingRequest request) {
        ChapterTimingRequest timing = request == null ? new ChapterTimingRequest(false, null, null) : request;
        return pageService.saveTiming(chapterId, Boolean.TRUE.equals(timing.prelude()), timing.startDay(), timing.endDay());
    }

    public record ChapterTimingRequest(Boolean prelude, Integer startDay, Integer endDay) {
    }

    // --- Elements (PUT adds or updates; each returns the whole page) ---

    /**
     * Puts an element of any kind in the chapter, or changes how it features there:
     * { "role": "POV", "important": false, "notes": "…" }. The roles depend on the element's kind.
     */
    @PutMapping("/elements/{elementId}")
    public Mono<ChapterPageResponse> saveElement(@PathVariable Long chapterId, @PathVariable Long elementId,
                                                 @RequestBody(required = false) ChapterLinkRequest request) {
        return pageService.saveElement(chapterId, elementId, request == null ? NO_DETAILS : request);
    }

    @DeleteMapping("/elements/{elementId}")
    public Mono<ChapterPageResponse> removeElement(@PathVariable Long chapterId, @PathVariable Long elementId) {
        return pageService.removeElement(chapterId, elementId);
    }
}
