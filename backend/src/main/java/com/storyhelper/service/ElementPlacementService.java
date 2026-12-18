package com.storyhelper.service;

import com.storyhelper.model.Book;
import com.storyhelper.model.Chapter;
import com.storyhelper.model.ElementKind;
import com.storyhelper.model.StoryElement;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.ChapterRepository;
import com.storyhelper.repository.ElementSeriesRepository;
import com.storyhelper.repository.StoryElementRepository;
import com.storyhelper.repository.StoryLink;
import com.storyhelper.repository.StoryLinkRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Where elements are in the story: their series, books and chapters. The rules are the same for
 * every kind:
 * <ol>
 *   <li>An element in a chapter is in the chapter's book, and an element in a book is in the book's series.</li>
 *   <li>Adding an element to a chapter or a book adds the missing book and series. A kind with one
 *       series refuses a book or chapter in another: 400 "… belongs to a different series".</li>
 *   <li>A book can't be removed while one of its chapters has the element, nor a series while one of
 *       its books has it: 409.</li>
 *   <li>A form that replaces the lists gets its missing parents added, not refused.</li>
 *   <li>Links that stay keep their role, key flag and notes; new ones get the kind's default role.</li>
 * </ol>
 * Every change locks the element's row first, so two changes to one element's placement (such as
 * two chapters of a book added at once) run one after the other. Callers run in a transaction.
 */
@Service
@RequiredArgsConstructor
public class ElementPlacementService {

    /** The series, books and chapters an element is in. */
    public record Placement(Set<Long> seriesIds, Set<Long> bookIds, Set<Long> chapterIds) {
    }

    private final StoryElementRepository elements;
    private final ElementSeriesRepository seriesLinks;
    private final StoryLinkRepository storyLinks;
    private final BookRepository bookRepository;
    private final ChapterRepository chapterRepository;

    public Mono<Placement> placementOf(Long elementId) {
        return Mono.zip(
                        toSet(seriesLinks.findSeriesIds(elementId)),
                        toSet(storyLinks.findParentIds(StoryLink.BOOK, elementId)),
                        toSet(storyLinks.findParentIds(StoryLink.CHAPTER, elementId)))
                .map(t -> new Placement(t.getT1(), t.getT2(), t.getT3()));
    }

    /** The element, locked until the end of the transaction, or empty if there's no element of the kind with that id. */
    public Mono<StoryElement> lock(ElementKind kind, Long elementId) {
        return lock(elementId).filter(element -> element.kind() == kind);
    }

    /** The element of whatever kind, locked until the end of the transaction, or empty if there's none with that id. */
    public Mono<StoryElement> lock(Long elementId) {
        return elements.lock(elementId);
    }

    /** The element, without locking it; 404 "Element not found with id: …" if there's none. */
    public Mono<StoryElement> findElement(Long elementId) {
        return elements.findById(elementId).switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Element not found with id: " + elementId)));
    }

    /** As {@link #lock(Long)}, but 404 "Element not found with id: …" if there's no element with that id. */
    public Mono<StoryElement> lockElement(Long elementId) {
        return lock(elementId).switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Element not found with id: " + elementId)));
    }

    /** As {@link #lock}, but 404 "&lt;Label&gt; not found with id: …" if there's no element of the kind with that id. */
    public Mono<StoryElement> lockElement(ElementKind kind, Long elementId) {
        return lock(kind, elementId).switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                kind.label() + " not found with id: " + elementId)));
    }

    // --- Forms ---

    /**
     * Completes what a form asks for (rules 1 and 4): the chapters' books and the books' series are
     * added. With chapterIds null the form doesn't list chapters, so the element keeps the ones it's
     * in, and leaving out a book one of them is in is refused (409). For a kind with one series,
     * seriesIds is that series and a book in another is refused (400, naming the book).
     * <p>
     * The ids must exist: callers check them first, with their own messages. An existing element is
     * locked first, so what's read here can't change before {@link #apply}.
     */
    public Mono<Placement> resolve(ElementKind kind, Long elementId, Collection<Long> seriesIds,
                                   Collection<Long> bookIds, Collection<Long> chapterIds) {
        Mono<Void> lock = elementId == null ? Mono.empty() : elements.lock(elementId).then();
        Mono<Set<Long>> chapters = chapterIds != null
                ? Mono.just(new LinkedHashSet<>(chapterIds))
                : elementId == null ? Mono.just(new LinkedHashSet<>()) : toSet(storyLinks.findParentIds(StoryLink.CHAPTER, elementId));
        return lock.then(chapters).flatMap(chapterSet -> chapterRepository.findAllById(chapterSet).collectList()
                .flatMap(chapterList -> {
                    Set<Long> books = new LinkedHashSet<>(bookIds);
                    if (chapterIds == null) {
                        List<String> stranded = chapterList.stream()
                                .filter(chapter -> !books.contains(chapter.getBookId()))
                                .sorted(Comparator.comparing(Chapter::getOrderNumber, Comparator.nullsLast(Integer::compareTo)))
                                .map(Chapter::getTitle)
                                .toList();
                        if (!stranded.isEmpty()) {
                            return Mono.<Placement>error(stillIn(kind, "chapter", stranded));
                        }
                    }
                    chapterList.forEach(chapter -> books.add(chapter.getBookId()));
                    return bookRepository.findAllById(books).collectList().flatMap(bookList -> {
                        Set<Long> series = new LinkedHashSet<>(seriesIds);
                        if (kind.singleSeries()) {
                            for (Book book : bookList) {
                                if (!series.contains(book.getSeriesId())) {
                                    return Mono.<Placement>error(badRequest("\"" + book.getTitle() + "\" belongs to a different series"));
                                }
                            }
                        }
                        bookList.forEach(book -> series.add(book.getSeriesId()));
                        return Mono.just(new Placement(series, books, chapterSet));
                    });
                }));
    }

    /**
     * Makes the element's placement the one given, which {@link #resolve} has completed. Links that
     * stay keep their role, key flag and notes; new ones get the kind's default role.
     */
    public Mono<Void> apply(ElementKind kind, Long elementId, Placement target) {
        return elements.lock(elementId).then(placementOf(elementId)).flatMap(current ->
                each(minus(current.chapterIds(), target.chapterIds()), id -> storyLinks.delete(StoryLink.CHAPTER, id, elementId))
                        .then(each(minus(current.bookIds(), target.bookIds()), id -> storyLinks.delete(StoryLink.BOOK, id, elementId)))
                        .then(each(minus(current.seriesIds(), target.seriesIds()), id -> seriesLinks.delete(elementId, id)))
                        .then(each(minus(target.seriesIds(), current.seriesIds()), id -> seriesLinks.insert(elementId, id)))
                        .then(each(minus(target.bookIds(), current.bookIds()),
                                id -> storyLinks.insert(StoryLink.BOOK, id, elementId, kind.defaultRole())))
                        .then(each(minus(target.chapterIds(), current.chapterIds()),
                                id -> storyLinks.insert(StoryLink.CHAPTER, id, elementId, kind.defaultRole()))));
    }

    // --- One link at a time; element is from lockElement, in the same transaction ---

    /** Adds the element to the series, checking the kind's name rule. Returns false if it was already there. */
    public Mono<Boolean> addToSeries(StoryElement element, Long seriesId) {
        return seriesLinks.exists(element.id(), seriesId).flatMap(found -> found
                ? Mono.just(false)
                : requireNameFreeInSeries(element, seriesId)
                        .then(seriesLinks.insert(element.id(), seriesId))
                        .thenReturn(true));
    }

    /**
     * Puts the element in the book, and in the book's series (rules 1 and 2), or changes how it
     * features there. With details null an existing link is left as it is and a new one gets the
     * kind's default role. Returns true if the element wasn't in the book before.
     */
    public Mono<Boolean> saveInBook(StoryElement element, Book book, StoryLinkService.Details details) {
        return requireSameSeries(element, book)
                .then(storyLinks.exists(StoryLink.BOOK, book.getId(), element.id()))
                .flatMap(found -> {
                    Mono<Void> parents = found
                            ? Mono.empty()
                            : requireNameFreeInBook(element, book.getId()).then(addToSeries(element, book.getSeriesId())).then();
                    return parents.then(saveLink(StoryLink.BOOK, book.getId(), element, found, details)).thenReturn(!found);
                });
    }

    /**
     * Puts the element in the chapter, and in the chapter's book and series (rules 1 and 2), or
     * changes how it features there. details: as for {@link #saveInBook}. Returns true if the element
     * wasn't in the chapter before.
     */
    public Mono<Boolean> saveInChapter(StoryElement element, Chapter chapter, StoryLinkService.Details details) {
        return bookRepository.findById(chapter.getBookId())
                .flatMap(book -> saveInBook(element, book, null))
                .then(storyLinks.exists(StoryLink.CHAPTER, chapter.getId(), element.id()))
                .flatMap(found -> saveLink(StoryLink.CHAPTER, chapter.getId(), element, found, details).thenReturn(!found));
    }

    /** Takes the element out of the chapter. Returns false if it wasn't in it. */
    public Mono<Boolean> removeFromChapter(StoryElement element, Long chapterId) {
        return storyLinks.delete(StoryLink.CHAPTER, chapterId, element.id()).map(deleted -> deleted > 0);
    }

    /**
     * Takes the element out of the book, refused (409) while one of the book's chapters still has it
     * (rule 3). Returns false if it wasn't in the book.
     */
    public Mono<Boolean> removeFromBook(StoryElement element, Long bookId) {
        return storyLinks.findParentIds(StoryLink.CHAPTER, element.id()).collectList()
                .flatMap(chapterIds -> chapterRepository.findAllById(chapterIds)
                        .filter(chapter -> bookId.equals(chapter.getBookId()))
                        .sort(Comparator.comparing(Chapter::getOrderNumber, Comparator.nullsLast(Integer::compareTo)))
                        .map(Chapter::getTitle)
                        .collectList())
                .flatMap(blocking -> blocking.isEmpty()
                        ? storyLinks.delete(StoryLink.BOOK, bookId, element.id()).map(deleted -> deleted > 0)
                        : Mono.<Boolean>error(stillIn(element.kind(), "chapter", blocking)));
    }

    /**
     * Takes the element out of the series, refused (409) while one of the series' books still has it
     * (rule 3). Returns false if it wasn't in the series.
     */
    public Mono<Boolean> removeFromSeries(StoryElement element, Long seriesId) {
        return storyLinks.findParentIds(StoryLink.BOOK, element.id()).collectList()
                .flatMap(bookIds -> bookRepository.findAllById(bookIds)
                        .filter(book -> seriesId.equals(book.getSeriesId()))
                        .sort(Comparator.comparing(Book::getOrderNumber, Comparator.nullsLast(Integer::compareTo)))
                        .map(Book::getTitle)
                        .collectList())
                .flatMap(blocking -> blocking.isEmpty()
                        ? seriesLinks.delete(element.id(), seriesId).map(deleted -> deleted > 0)
                        : Mono.<Boolean>error(stillIn(element.kind(), "book", blocking)));
    }

    // --- Rules ---

    private Mono<Void> saveLink(StoryLink link, Long parentId, StoryElement element, boolean found,
                                StoryLinkService.Details details) {
        if (details != null) {
            return storyLinks.save(link, parentId, element.id(), details.role(), details.important(), details.notes());
        }
        return found ? Mono.empty() : storyLinks.insert(link, parentId, element.id(), element.kind().defaultRole());
    }

    /** For a kind with one series, the book must be in it. */
    private Mono<Void> requireSameSeries(StoryElement element, Book book) {
        if (!element.kind().singleSeries()) {
            return Mono.empty();
        }
        return seriesLinks.findSeriesIds(element.id()).collectList()
                .flatMap(series -> series.contains(book.getSeriesId())
                        ? Mono.<Void>empty()
                        : Mono.error(badRequest("\"" + element.name() + "\" belongs to a different series")));
    }

    private Mono<Void> requireNameFreeInSeries(StoryElement element, Long seriesId) {
        if (element.kind().nameRule() == ElementKind.NameRule.NONE) {
            return Mono.empty();
        }
        return elements.countByNameInSeries(element.kind(), element.name(), seriesId, element.id())
                .flatMap(clashes -> clashes > 0 ? Mono.error(nameTaken(element, "series")) : Mono.<Void>empty());
    }

    private Mono<Void> requireNameFreeInBook(StoryElement element, Long bookId) {
        if (element.kind().nameRule() != ElementKind.NameRule.SERIES_AND_BOOKS) {
            return Mono.empty();
        }
        return elements.countByNameInBook(element.kind(), element.name(), bookId, element.id())
                .flatMap(clashes -> clashes > 0 ? Mono.error(nameTaken(element, "book")) : Mono.<Void>empty());
    }

    private static ResponseStatusException nameTaken(StoryElement element, String scope) {
        return badRequest("Another " + element.kind().noun() + " in this " + scope + " is already called \"" + element.name() + "\"");
    }

    /** 409 "This event is still in chapter "A", "B". Remove it from those chapters first." */
    private static ResponseStatusException stillIn(ElementKind kind, String what, List<String> titles) {
        List<String> quoted = titles.stream().map(title -> "\"" + title + "\"").toList();
        boolean one = quoted.size() == 1;
        return new ResponseStatusException(HttpStatus.CONFLICT, "This " + kind.noun() + " is still in "
                + (one ? what : what + "s") + " " + String.join(", ", quoted) + ". Remove it from "
                + (one ? "that " + what : "those " + what + "s") + " first.");
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private static Mono<Set<Long>> toSet(Flux<Long> ids) {
        return ids.collect(LinkedHashSet::new, Set::add);
    }

    private static Set<Long> minus(Set<Long> from, Set<Long> taken) {
        Set<Long> rest = new LinkedHashSet<>(from);
        rest.removeAll(taken);
        return rest;
    }

    private static Mono<Void> each(Collection<Long> ids, Function<Long, Mono<?>> action) {
        return Flux.fromIterable(ids).concatMap(action).then();
    }
}
