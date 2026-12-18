package com.storyhelper.service;

import com.storyhelper.dto.ChapterLinkRequest;
import com.storyhelper.dto.StoryLinkDtos.CharacterLink;
import com.storyhelper.dto.StoryLinkDtos.EventLink;
import com.storyhelper.dto.StoryLinkDtos.LocationLink;
import com.storyhelper.dto.StoryLinkDtos.ObjectLink;
import com.storyhelper.model.Book;
import com.storyhelper.model.Chapter;
import com.storyhelper.model.Character;
import com.storyhelper.model.ElementKind;
import com.storyhelper.model.Event;
import com.storyhelper.model.Location;
import com.storyhelper.model.StoryElement;
import com.storyhelper.model.StoryObject;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.ChapterRepository;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.EventRepository;
import com.storyhelper.repository.LocationRepository;
import com.storyhelper.repository.StoryLink;
import com.storyhelper.repository.StoryLinkRepository;
import com.storyhelper.repository.StoryObjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * What chapter and book pages share about the elements in them: loading them with their role, key
 * flag and notes, checking a requested role and notes, and adding, changing and removing them by
 * kind, following {@link ElementPlacementService}'s rules. A change for one kind given the id of
 * another kind's element is 404, as if there were no such element.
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
    private final CharacterRepository characterRepository;
    private final EventRepository eventRepository;
    private final LocationRepository locationRepository;
    private final StoryObjectRepository objectRepository;

    // --- Loading ---

    /** Linked characters, POV first, then by role and name. */
    public Mono<List<CharacterLink>> characters(StoryLink link, Long parentId) {
        return linked(link, parentId, ElementKind.CHARACTER, characterRepository::findAllById, Character::getId)
                .map(rows -> rows.stream()
                        .map(r -> new CharacterLink(r.target().getId(), CharacterNames.displayName(r.target()),
                                r.row().role(), r.row().notes()))
                        .sorted(Comparator.comparing((CharacterLink c) -> rank(ElementKind.CHARACTER, c.role()))
                                .thenComparing(CharacterLink::name, String.CASE_INSENSITIVE_ORDER))
                        .toList());
    }

    /** Linked events, by start date. */
    public Mono<List<EventLink>> events(StoryLink link, Long parentId) {
        return linked(link, parentId, ElementKind.EVENT, eventRepository::findAllById, Event::getId)
                .map(rows -> rows.stream()
                        .map(r -> new EventLink(r.target().getId(), r.target().getName(), r.target().getType(),
                                r.target().getStartDay(), r.target().getEndDay(), r.target().getTimelineSeriesId(),
                                r.row().role(), r.row().important(), r.row().notes()))
                        .sorted(Comparator.comparing(EventLink::startDay, Comparator.nullsLast(Integer::compareTo))
                                .thenComparing(EventLink::name, String.CASE_INSENSITIVE_ORDER))
                        .toList());
    }

    /** Linked locations, by role and name. */
    public Mono<List<LocationLink>> locations(StoryLink link, Long parentId) {
        return linked(link, parentId, ElementKind.LOCATION, locationRepository::findAllById, Location::getId)
                .map(rows -> rows.stream()
                        .map(r -> new LocationLink(r.target().getId(), r.target().getName(), r.target().getType(),
                                r.row().role(), r.row().important(), r.row().notes()))
                        .sorted(Comparator.comparing((LocationLink l) -> rank(ElementKind.LOCATION, l.role()))
                                .thenComparing(LocationLink::name, String.CASE_INSENSITIVE_ORDER))
                        .toList());
    }

    /** Linked objects, key ones first, then by role and name. */
    public Mono<List<ObjectLink>> objects(StoryLink link, Long parentId) {
        return linked(link, parentId, ElementKind.OBJECT, objectRepository::findAllById, StoryObject::getId)
                .map(rows -> rows.stream()
                        .map(r -> new ObjectLink(r.target().getId(), r.target().getName(), r.target().getCategory(),
                                r.row().role(), r.row().important(), r.row().notes()))
                        .sorted(Comparator.comparing((ObjectLink o) -> !o.important())
                                .thenComparing(o -> rank(ElementKind.OBJECT, o.role()))
                                .thenComparing(ObjectLink::name, String.CASE_INSENSITIVE_ORDER))
                        .toList());
    }

    private record Linked<T>(StoryLinkRepository.Row row, T target) {
    }

    private <T> Mono<List<Linked<T>>> linked(StoryLink link, Long parentId, ElementKind kind,
                                             Function<List<Long>, Flux<T>> loader, Function<T, Long> idOf) {
        return linkRepository.findByParent(link, parentId, kind).collectList()
                .flatMap(rows -> rows.isEmpty()
                        ? Mono.just(List.<Linked<T>>of())
                        : loader.apply(rows.stream().map(StoryLinkRepository.Row::id).toList())
                                .collectMap(idOf, Function.identity())
                                .map(targets -> rows.stream()
                                        .filter(row -> targets.containsKey(row.id()))
                                        .map(row -> new Linked<>(row, targets.get(row.id())))
                                        .toList()));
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
     * Puts an element of the kind in the chapter, with the chapter's book and series, or changes how
     * it features there. 400 for a bad role or notes, then 404 for a missing chapter or element.
     */
    public Mono<Void> saveInChapter(ElementKind kind, Long chapterId, Long elementId, ChapterLinkRequest request) {
        return Mono.defer(() -> {
            Details details = details(kind, request);
            return findChapter(chapterId)
                    .flatMap(chapter -> placement.lockElement(kind, elementId)
                            .flatMap(element -> placement.saveInChapter(element, chapter, details)))
                    .then();
        });
    }

    /**
     * Puts an element of the kind in the book, with the book's series, or changes how it features
     * there. 400 for a bad role or notes, then 404 for a missing book or element.
     */
    public Mono<Void> saveInBook(ElementKind kind, Long bookId, Long elementId, ChapterLinkRequest request) {
        return Mono.defer(() -> {
            Details details = details(kind, request);
            return findBook(bookId)
                    .flatMap(book -> placement.lockElement(kind, elementId)
                            .flatMap(element -> placement.saveInBook(element, book, details)))
                    .then();
        });
    }

    /** Takes an element of the kind out of the chapter: 404 if the chapter is missing or doesn't have it. */
    public Mono<Void> removeFromChapter(ElementKind kind, Long chapterId, Long elementId) {
        return findChapter(chapterId)
                .then(placement.lock(kind, elementId))
                .flatMap(element -> placement.removeFromChapter(element, chapterId))
                .filter(Boolean::booleanValue)
                .switchIfEmpty(Mono.error(notLinked("chapter")))
                .then();
    }

    /**
     * Takes an element of the kind out of the book: 404 if the book is missing or doesn't have it, and
     * 409 while one of the book's chapters still has it. ownRule can refuse first, as the kind's own
     * rule (a character can't leave its last book).
     */
    public Mono<Void> removeFromBook(ElementKind kind, Long bookId, Long elementId, Function<StoryElement, Mono<Void>> ownRule) {
        return findBook(bookId)
                .then(placement.lock(kind, elementId))
                .filterWhen(element -> linkRepository.exists(StoryLink.BOOK, bookId, element.id()))
                .switchIfEmpty(Mono.error(notLinked("book")))
                .flatMap(element -> ownRule.apply(element).then(placement.removeFromBook(element, bookId)))
                .then();
    }

    public Mono<Void> removeFromBook(ElementKind kind, Long bookId, Long elementId) {
        return removeFromBook(kind, bookId, elementId, element -> Mono.empty());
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
