package com.storyhelper.service;

import com.storyhelper.dto.ChapterLinkRequest;
import com.storyhelper.dto.StoryLinkDtos.ElementLink;
import com.storyhelper.model.Book;
import com.storyhelper.model.Chapter;
import com.storyhelper.model.ElementKind;
import com.storyhelper.model.StoryElement;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.ChapterRepository;
import com.storyhelper.repository.StoryLink;
import com.storyhelper.repository.StoryLinkRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import java.util.Comparator;
import java.util.List;

/**
 * What chapter and book pages share about the elements in them: loading them with their role, key
 * flag and notes, checking a requested role and notes, and adding, changing and removing them,
 * following {@link ElementPlacementService}'s rules. Every kind is handled the same way: the
 * element's kind, found from its id, gives its roles and rules.
 */
@Service
@RequiredArgsConstructor
public class StoryLinkService {

    private static final int NOTES_MAX = 5000;

    /** A request's role, key flag and notes, checked. */
    public record Details(String role, boolean important, String notes) {
    }

    private final StoryLinkRepository linkRepository;
    private final ElementPlacementService placement;
    private final BookRepository bookRepository;
    private final ChapterRepository chapterRepository;

    // --- Loading ---

    /**
     * The elements in a book or chapter, grouped by kind. Within a kind: by start day if they have
     * one (only events do), then by role in the kind's order, then by name.
     */
    public Mono<List<ElementLink>> elements(StoryLink link, Long parentId) {
        return linkRepository.findElements(link, parentId)
                .sort(Comparator.comparing((ElementLink e) -> e.kind().ordinal())
                        .thenComparing(ElementLink::startDay, Comparator.nullsLast(Integer::compareTo))
                        .thenComparing(e -> rank(e.kind(), e.role()))
                        .thenComparing(ElementLink::name, String.CASE_INSENSITIVE_ORDER))
                .collectList();
    }

    // --- Changing ---

    /**
     * Checks a request against the kind's roles. Throws 400 (call inside Mono.defer). A missing role
     * gets the kind's default; the key flag only applies to kinds that have one.
     */
    public static Details details(ElementKind kind, ChapterLinkRequest request) {
        String role = request == null || request.role() == null || request.role().isBlank() ? kind.defaultRole() : request.role();
        if (!kind.roles().contains(role)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    kind.label() + " role must be one of: " + String.join(", ", kind.roles()));
        }
        String notes = request == null || request.notes() == null || request.notes().isBlank() ? null : request.notes().trim();
        if (notes != null && notes.length() > NOTES_MAX) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Notes must be at most " + NOTES_MAX + " characters");
        }
        boolean important = kind.keyFlag() && request != null && Boolean.TRUE.equals(request.important());
        return new Details(role, important, notes);
    }

    /**
     * Puts the element in the chapter, with the chapter's book and series, or changes how it features
     * there. 404 for a missing chapter or element, then 400 for a role or notes its kind doesn't take.
     */
    public Mono<Void> saveInChapter(Long chapterId, Long elementId, ChapterLinkRequest request) {
        return findChapter(chapterId)
                .flatMap(chapter -> placement.lockElement(elementId)
                        .flatMap(element -> Mono.defer(() ->
                                placement.saveInChapter(element, chapter, details(element.kind(), request)))))
                .then();
    }

    /**
     * Puts the element in the book, with the book's series, or changes how it features there. 404 for
     * a missing book or element, then 400 for a role or notes its kind doesn't take.
     */
    public Mono<Void> saveInBook(Long bookId, Long elementId, ChapterLinkRequest request) {
        return findBook(bookId)
                .flatMap(book -> placement.lockElement(elementId)
                        .flatMap(element -> Mono.defer(() ->
                                placement.saveInBook(element, book, details(element.kind(), request)))))
                .then();
    }

    /** Takes the element out of the chapter: 404 if the chapter is missing or doesn't have it. */
    public Mono<Void> removeFromChapter(Long chapterId, Long elementId) {
        return findChapter(chapterId)
                .then(placement.lock(elementId))
                .flatMap(element -> placement.removeFromChapter(element, chapterId))
                .filter(Boolean::booleanValue)
                .switchIfEmpty(Mono.error(notLinked("chapter")))
                .then();
    }

    /**
     * Takes the element out of the book: 404 if the book is missing or doesn't have it. Refused (409)
     * if it's the element's last book and its kind keeps one, and while one of the book's chapters
     * still has it.
     */
    public Mono<Void> removeFromBook(Long bookId, Long elementId) {
        return findBook(bookId)
                .then(placement.lock(elementId))
                .filterWhen(element -> linkRepository.exists(StoryLink.BOOK, bookId, element.id()))
                .switchIfEmpty(Mono.error(notLinked("book")))
                .flatMap(element -> keepsABook(element).then(placement.removeFromBook(element, bookId)))
                .then();
    }

    /** Refuses (409) taking the element out of its last book, for a kind that keeps one. */
    private Mono<Void> keepsABook(StoryElement element) {
        if (element.kind().bookRule() != ElementKind.BookRule.KEEPS_ONE) {
            return Mono.empty();
        }
        return linkRepository.findParentIds(StoryLink.BOOK, element.id()).count()
                .flatMap(books -> books <= 1
                        ? Mono.<Void>error(new ResponseStatusException(HttpStatus.CONFLICT,
                                element.name() + " must stay linked to at least one book"))
                        : Mono.<Void>empty());
    }

    // --- Helpers ---

    private Mono<Chapter> findChapter(Long chapterId) {
        return chapterRepository.findById(chapterId).switchIfEmpty(Mono.error(
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Chapter not found with id: " + chapterId)));
    }

    private Mono<Book> findBook(Long bookId) {
        return bookRepository.findById(bookId).switchIfEmpty(Mono.error(
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Book not found with id: " + bookId)));
    }

    private static ResponseStatusException notLinked(String parent) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "That isn't linked to this " + parent);
    }

    private static int rank(ElementKind kind, String role) {
        int index = kind.roles().indexOf(role);
        return index < 0 ? kind.roles().size() : index;
    }
}
