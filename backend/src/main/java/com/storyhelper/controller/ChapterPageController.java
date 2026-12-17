package com.storyhelper.controller;

import com.storyhelper.dto.ChapterLinkRequest;
import com.storyhelper.dto.ChapterPageResponse;
import com.storyhelper.repository.StoryLink;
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
 * The chapter pages: overview and details ({@code /page}) and links to characters, events, locations and objects.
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

    // --- Links (PUT adds or updates; each returns the whole page) ---

    @PutMapping("/characters/{characterId}")
    public Mono<ChapterPageResponse> saveCharacter(@PathVariable Long chapterId, @PathVariable Long characterId,
                                                   @RequestBody(required = false) ChapterLinkRequest request) {
        return pageService.saveCharacter(chapterId, characterId, request == null ? NO_DETAILS : request);
    }

    @DeleteMapping("/characters/{characterId}")
    public Mono<ChapterPageResponse> removeCharacter(@PathVariable Long chapterId, @PathVariable Long characterId) {
        return pageService.removeLink(chapterId, StoryLink.CHAPTER_CHARACTER, characterId);
    }

    @PutMapping("/events/{eventId}")
    public Mono<ChapterPageResponse> saveEvent(@PathVariable Long chapterId, @PathVariable Long eventId,
                                               @RequestBody(required = false) ChapterLinkRequest request) {
        return pageService.saveEvent(chapterId, eventId, request == null ? NO_DETAILS : request);
    }

    @DeleteMapping("/events/{eventId}")
    public Mono<ChapterPageResponse> removeEvent(@PathVariable Long chapterId, @PathVariable Long eventId) {
        return pageService.removeLink(chapterId, StoryLink.CHAPTER_EVENT, eventId);
    }

    @PutMapping("/locations/{locationId}")
    public Mono<ChapterPageResponse> saveLocation(@PathVariable Long chapterId, @PathVariable Long locationId,
                                                  @RequestBody(required = false) ChapterLinkRequest request) {
        return pageService.saveLocation(chapterId, locationId, request == null ? NO_DETAILS : request);
    }

    @DeleteMapping("/locations/{locationId}")
    public Mono<ChapterPageResponse> removeLocation(@PathVariable Long chapterId, @PathVariable Long locationId) {
        return pageService.removeLink(chapterId, StoryLink.CHAPTER_LOCATION, locationId);
    }

    @PutMapping("/objects/{objectId}")
    public Mono<ChapterPageResponse> saveObject(@PathVariable Long chapterId, @PathVariable Long objectId,
                                                @RequestBody(required = false) ChapterLinkRequest request) {
        return pageService.saveObject(chapterId, objectId, request == null ? NO_DETAILS : request);
    }

    @DeleteMapping("/objects/{objectId}")
    public Mono<ChapterPageResponse> removeObject(@PathVariable Long chapterId, @PathVariable Long objectId) {
        return pageService.removeLink(chapterId, StoryLink.CHAPTER_OBJECT, objectId);
    }
}
