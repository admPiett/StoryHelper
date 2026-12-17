package com.storyhelper.controller;

import com.storyhelper.dto.BookPageResponse;
import com.storyhelper.dto.ChapterLinkRequest;
import com.storyhelper.service.BookPageService;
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
 * The book pages: overview, details and chapters ({@code /page}) and links to characters, events,
 * locations and objects. The outline is served by {@link DocumentController}.
 */
@RestController
@RequestMapping("/api/books/{bookId}")
@RequiredArgsConstructor
@CrossOrigin(origins = "http://localhost:5173")
public class BookPageController {

    private static final ChapterLinkRequest NO_DETAILS = new ChapterLinkRequest(null, null, null);

    private final BookPageService pageService;

    @GetMapping("/page")
    public Mono<BookPageResponse> getPage(@PathVariable Long bookId) {
        return pageService.getPage(bookId);
    }

    // --- Links (PUT adds or updates; each returns the whole page) ---

    @PutMapping("/characters/{characterId}")
    public Mono<BookPageResponse> saveCharacter(@PathVariable Long bookId, @PathVariable Long characterId,
                                                @RequestBody(required = false) ChapterLinkRequest request) {
        return pageService.saveCharacter(bookId, characterId, request == null ? NO_DETAILS : request);
    }

    @DeleteMapping("/characters/{characterId}")
    public Mono<BookPageResponse> removeCharacter(@PathVariable Long bookId, @PathVariable Long characterId) {
        return pageService.removeCharacter(bookId, characterId);
    }

    @PutMapping("/events/{eventId}")
    public Mono<BookPageResponse> saveEvent(@PathVariable Long bookId, @PathVariable Long eventId,
                                            @RequestBody(required = false) ChapterLinkRequest request) {
        return pageService.saveEvent(bookId, eventId, request == null ? NO_DETAILS : request);
    }

    @DeleteMapping("/events/{eventId}")
    public Mono<BookPageResponse> removeEvent(@PathVariable Long bookId, @PathVariable Long eventId) {
        return pageService.removeEvent(bookId, eventId);
    }

    @PutMapping("/locations/{locationId}")
    public Mono<BookPageResponse> saveLocation(@PathVariable Long bookId, @PathVariable Long locationId,
                                               @RequestBody(required = false) ChapterLinkRequest request) {
        return pageService.saveLocation(bookId, locationId, request == null ? NO_DETAILS : request);
    }

    @DeleteMapping("/locations/{locationId}")
    public Mono<BookPageResponse> removeLocation(@PathVariable Long bookId, @PathVariable Long locationId) {
        return pageService.removeLocation(bookId, locationId);
    }

    @PutMapping("/objects/{objectId}")
    public Mono<BookPageResponse> saveObject(@PathVariable Long bookId, @PathVariable Long objectId,
                                             @RequestBody(required = false) ChapterLinkRequest request) {
        return pageService.saveObject(bookId, objectId, request == null ? NO_DETAILS : request);
    }

    @DeleteMapping("/objects/{objectId}")
    public Mono<BookPageResponse> removeObject(@PathVariable Long bookId, @PathVariable Long objectId) {
        return pageService.removeObject(bookId, objectId);
    }
}
