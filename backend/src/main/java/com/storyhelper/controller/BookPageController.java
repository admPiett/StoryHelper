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
 * The book pages: overview, details and chapters ({@code /page}) and the elements in the book, of every
 * kind. The outline is served by {@link DocumentController}.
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

    // --- Elements (PUT adds or updates; each returns the whole page) ---

    /** Puts an element of any kind in the book, or changes how it features there (same body as for chapters). */
    @PutMapping("/elements/{elementId}")
    public Mono<BookPageResponse> saveElement(@PathVariable Long bookId, @PathVariable Long elementId,
                                              @RequestBody(required = false) ChapterLinkRequest request) {
        return pageService.saveElement(bookId, elementId, request == null ? NO_DETAILS : request);
    }

    /** Refused (409) while one of the book's chapters still has the element, and for a character's last book. */
    @DeleteMapping("/elements/{elementId}")
    public Mono<BookPageResponse> removeElement(@PathVariable Long bookId, @PathVariable Long elementId) {
        return pageService.removeElement(bookId, elementId);
    }
}
