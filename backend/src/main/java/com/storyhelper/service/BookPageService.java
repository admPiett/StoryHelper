package com.storyhelper.service;

import com.storyhelper.dto.BookPageResponse;
import com.storyhelper.dto.BookPageResponse.BookInfo;
import com.storyhelper.dto.BookPageResponse.BookRef;
import com.storyhelper.dto.BookPageResponse.ChapterSummary;
import com.storyhelper.dto.BookPageResponse.SeriesInfo;
import com.storyhelper.dto.ChapterLinkRequest;
import com.storyhelper.model.Book;
import com.storyhelper.model.Chapter;
import com.storyhelper.model.Character;
import com.storyhelper.model.DocumentKind;
import com.storyhelper.model.DocumentOwner;
import com.storyhelper.model.LocationSeries;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.ChapterRepository;
import com.storyhelper.repository.CharacterBookRepository;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.DocumentStore;
import com.storyhelper.repository.EventLink;
import com.storyhelper.repository.EventLinkRepository;
import com.storyhelper.repository.EventRepository;
import com.storyhelper.repository.LocationRepository;
import com.storyhelper.repository.LocationSeriesRepository;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.repository.StoryLink;
import com.storyhelper.repository.StoryLinkRepository;
import com.storyhelper.repository.StoryObjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The book pages: the book in its series, its chapters at a glance, and how characters, events,
 * locations and objects feature in it.
 *
 * <p>Book links keep the rules the rest of the app has: a character stays linked to at least one
 * book, an event linked to a book is linked to its series too and can't leave the book while one of
 * its chapters still has it, and a location's name is unique within a book.
 */
@Service
@RequiredArgsConstructor
public class BookPageService {

    private final BookRepository bookRepository;
    private final SeriesRepository seriesRepository;
    private final ChapterRepository chapterRepository;
    private final CharacterRepository characterRepository;
    private final CharacterBookRepository characterBookRepository;
    private final EventRepository eventRepository;
    private final EventLinkRepository eventLinkRepository;
    private final LocationRepository locationRepository;
    private final LocationSeriesRepository locationSeriesRepository;
    private final StoryObjectRepository objectRepository;
    private final StoryLinkRepository linkRepository;
    private final StoryLinkService linkService;
    private final StoryDocumentService documentService;
    private final DocumentStore documentStore;
    private final StoryDayService storyDayService;

    public Mono<BookPageResponse> getPage(Long bookId) {
        return findBook(bookId).flatMap(book -> Mono.zip(
                        seriesRepository.findById(book.getSeriesId()),
                        bookRepository.findBySeriesIdOrderByOrderNumber(book.getSeriesId()).collectList(),
                        storyDayService.dayZeroChapterId(book.getSeriesId()).defaultIfEmpty(-1L)
                                .flatMap(dayZero -> chapterRepository.findByBookIdOrderByOrderNumber(bookId).collectList()
                                        .flatMap(chapters -> chapterSummaries(chapters, dayZero))),
                        linkService.characters(StoryLink.BOOK_CHARACTER, bookId),
                        linkService.events(StoryLink.BOOK_EVENT, bookId),
                        linkService.locations(StoryLink.BOOK_LOCATION, bookId),
                        linkService.objects(StoryLink.BOOK_OBJECT, bookId),
                        documentService.summary(DocumentOwner.BOOK, bookId, DocumentKind.OUTLINE))
                .map(t -> {
                    Map<Integer, Book> byOrder = t.getT2().stream()
                            .collect(Collectors.toMap(Book::getOrderNumber, Function.identity(), (a, b) -> a));
                    List<ChapterSummary> chapters = t.getT3();
                    return new BookPageResponse(
                            new BookInfo(book.getId(), book.getSeriesId(), book.getTitle(), book.getDescription(),
                                    book.getPurpose(), book.getOrderNumber(), book.getCreatedAt(), book.getUpdatedAt()),
                            new SeriesInfo(t.getT1().getId(), t.getT1().getTitle()),
                            t.getT2().size(),
                            ref(byOrder.get(book.getOrderNumber() - 1)),
                            ref(byOrder.get(book.getOrderNumber() + 1)),
                            chapters,
                            chapters.stream().mapToInt(ChapterSummary::textWords).sum(),
                            t.getT4(), t.getT5(), t.getT6(), t.getT7(), t.getT8());
                }));
    }

    /** Each chapter with its text and outline word counts and POV characters, in a few queries for the whole book. */
    private Mono<List<ChapterSummary>> chapterSummaries(List<Chapter> chapters, Long dayZeroChapterId) {
        List<Long> ids = chapters.stream().map(Chapter::getId).toList();
        Mono<Map<Long, Map<DocumentKind, DocumentStore.DraftSummary>>> drafts = documentStore
                .findDraftSummaries(DocumentOwner.CHAPTER, ids)
                .collect(HashMap::new, (map, d) -> map.computeIfAbsent(d.ownerId(), k -> new HashMap<>()).put(d.kind(), d));
        Mono<Map<Long, List<String>>> povs = linkRepository.findByParentsAndRole(StoryLink.CHAPTER_CHARACTER, ids, "POV")
                .collectList()
                .flatMap(pairs -> pairs.isEmpty()
                        ? Mono.just(Map.<Long, List<String>>of())
                        : characterRepository.findAllById(pairs.stream().map(Map.Entry::getValue).distinct().toList())
                                .collectMap(Character::getId, CharacterNames::displayName)
                                .map(names -> {
                                    Map<Long, List<String>> byChapter = new HashMap<>();
                                    for (Map.Entry<Long, Long> pair : pairs) {
                                        String name = names.get(pair.getValue());
                                        if (name != null) {
                                            byChapter.computeIfAbsent(pair.getKey(), k -> new ArrayList<>()).add(name);
                                        }
                                    }
                                    byChapter.values().forEach(list -> list.sort(String.CASE_INSENSITIVE_ORDER));
                                    return byChapter;
                                }));
        return Mono.zip(drafts, povs).map(t -> chapters.stream().map(chapter -> {
            Map<DocumentKind, DocumentStore.DraftSummary> docs = t.getT1().getOrDefault(chapter.getId(), Map.of());
            DocumentStore.DraftSummary text = docs.get(DocumentKind.TEXT);
            DocumentStore.DraftSummary outline = docs.get(DocumentKind.OUTLINE);
            return new ChapterSummary(chapter.getId(), chapter.getTitle(), chapter.getDescription(), chapter.getPurpose(),
                    chapter.getOrderNumber(), Boolean.TRUE.equals(chapter.getIsPrelude()), chapter.getStartDay(),
                    chapter.getEndDay(), chapter.getId().equals(dayZeroChapterId),
                    text == null ? 0 : text.wordCount(),
                    text == null ? null : text.updatedAt(),
                    outline == null ? 0 : outline.wordCount(),
                    t.getT2().getOrDefault(chapter.getId(), List.of()));
        }).toList());
    }

    // --- Links ---

    @Transactional
    public Mono<BookPageResponse> saveCharacter(Long bookId, Long characterId, ChapterLinkRequest request) {
        return Mono.defer(() -> {
            StoryLinkService.Details details = StoryLinkService.details(StoryLink.BOOK_CHARACTER, request);
            return findBook(bookId)
                    .zipWith(characterRepository.findById(characterId).switchIfEmpty(notFound("Character", characterId)))
                    .flatMap(t -> Objects.equals(t.getT1().getSeriesId(), t.getT2().getSeriesId())
                            ? Mono.<Void>empty()
                            : badRequest("\"" + CharacterNames.displayName(t.getT2()) + "\" belongs to a different series"))
                    .then(Mono.defer(() -> linkService.save(StoryLink.BOOK_CHARACTER, bookId, characterId, details)))
                    .then(Mono.defer(() -> getPage(bookId)));
        });
    }

    @Transactional
    public Mono<BookPageResponse> saveEvent(Long bookId, Long eventId, ChapterLinkRequest request) {
        return Mono.defer(() -> {
            StoryLinkService.Details details = StoryLinkService.details(StoryLink.BOOK_EVENT, request);
            return findBook(bookId)
                    .zipWith(eventRepository.findActiveById(eventId).switchIfEmpty(notFound("Event", eventId)))
                    // An event's book link needs its series link too.
                    .flatMap(t -> eventLinkRepository.addIfMissing(EventLink.SERIES, eventId, t.getT1().getSeriesId()))
                    .then(Mono.defer(() -> linkService.save(StoryLink.BOOK_EVENT, bookId, eventId, details)))
                    .then(Mono.defer(() -> getPage(bookId)));
        });
    }

    @Transactional
    public Mono<BookPageResponse> saveLocation(Long bookId, Long locationId, ChapterLinkRequest request) {
        return Mono.defer(() -> {
            StoryLinkService.Details details = StoryLinkService.details(StoryLink.BOOK_LOCATION, request);
            return findBook(bookId)
                    .zipWith(locationRepository.findActiveById(locationId).switchIfEmpty(notFound("Location", locationId)))
                    .flatMap(t -> linkRepository.exists(StoryLink.BOOK_LOCATION, bookId, locationId).flatMap(linked -> linked
                            ? Mono.<Void>empty()
                            : addLocationToBook(t.getT1(), t.getT2())))
                    .then(Mono.defer(() -> linkService.save(StoryLink.BOOK_LOCATION, bookId, locationId, details)))
                    .then(Mono.defer(() -> getPage(bookId)));
        });
    }

    /** A new book link: the name must be free in the book, and the location joins the book's series too. */
    private Mono<Void> addLocationToBook(Book book, com.storyhelper.model.Location location) {
        return locationRepository.countByNameInBook(location.getName().trim(), book.getId(), location.getId())
                .flatMap(clashes -> clashes > 0
                        ? badRequest("Another location in this book is already called \"" + location.getName() + "\"")
                        : locationSeriesRepository.countByLocationIdAndSeriesId(location.getId(), book.getSeriesId()))
                .flatMap(inSeries -> ((Long) inSeries) > 0
                        ? Mono.<Void>empty()
                        : locationRepository.countByNameInSeries(location.getName().trim(), book.getSeriesId(), location.getId())
                                .flatMap(clashes -> clashes > 0
                                        ? badRequest("Another location in this series is already called \"" + location.getName() + "\"")
                                        : locationSeriesRepository.save(LocationSeries.builder()
                                                .locationId(location.getId())
                                                .seriesId(book.getSeriesId())
                                                .createdAt(LocalDateTime.now())
                                                .updatedAt(LocalDateTime.now())
                                                .build()).then()));
    }

    @Transactional
    public Mono<BookPageResponse> removeCharacter(Long bookId, Long characterId) {
        return findBook(bookId)
                .then(characterBookRepository.countByCharacterId(characterId))
                .flatMap(count -> count <= 1
                        ? characterRepository.findById(characterId)
                                .map(CharacterNames::displayName)
                                .defaultIfEmpty("That character")
                                .flatMap(name -> Mono.<Void>error(new ResponseStatusException(HttpStatus.CONFLICT,
                                        name + " must stay linked to at least one book")))
                        : linkService.remove(StoryLink.BOOK_CHARACTER, bookId, characterId, "book"))
                .then(Mono.defer(() -> getPage(bookId)));
    }

    /** Refused while one of the book's chapters still has the event: chapter links need the book link. */
    @Transactional
    public Mono<BookPageResponse> removeEvent(Long bookId, Long eventId) {
        return findBook(bookId)
                .then(chapterRepository.findByBookIdOrderByOrderNumber(bookId).collectList())
                .flatMap(chapters -> eventLinkRepository.findTargetIds(EventLink.CHAPTER, eventId).collectList()
                        .flatMap(eventChapters -> {
                            List<String> blocking = chapters.stream()
                                    .filter(chapter -> eventChapters.contains(chapter.getId()))
                                    .map(chapter -> "\"" + chapter.getTitle() + "\"")
                                    .toList();
                            return blocking.isEmpty()
                                    ? linkService.remove(StoryLink.BOOK_EVENT, bookId, eventId, "book")
                                    : Mono.<Void>error(new ResponseStatusException(HttpStatus.CONFLICT,
                                            "This event is still in chapter " + String.join(", ", blocking)
                                                    + ". Remove it from " + (blocking.size() == 1 ? "that chapter" : "those chapters") + " first."));
                        }))
                .then(Mono.defer(() -> getPage(bookId)));
    }

    @Transactional
    public Mono<BookPageResponse> removeLocation(Long bookId, Long locationId) {
        return findBook(bookId)
                .then(linkService.remove(StoryLink.BOOK_LOCATION, bookId, locationId, "book"))
                .then(Mono.defer(() -> getPage(bookId)));
    }

    /** The object must be in the book's series. */
    @Transactional
    public Mono<BookPageResponse> saveObject(Long bookId, Long objectId, ChapterLinkRequest request) {
        return Mono.defer(() -> {
            StoryLinkService.Details details = StoryLinkService.details(StoryLink.BOOK_OBJECT, request);
            return findBook(bookId)
                    .zipWith(objectRepository.findById(objectId).switchIfEmpty(notFound("Object", objectId)))
                    .flatMap(t -> Objects.equals(t.getT1().getSeriesId(), t.getT2().getSeriesId())
                            ? Mono.<Void>empty()
                            : badRequest("\"" + t.getT2().getName() + "\" belongs to a different series"))
                    .then(Mono.defer(() -> linkService.save(StoryLink.BOOK_OBJECT, bookId, objectId, details)))
                    .then(Mono.defer(() -> getPage(bookId)));
        });
    }

    /** Refused while one of the book's chapters still has the object: chapter links need the book link. */
    @Transactional
    public Mono<BookPageResponse> removeObject(Long bookId, Long objectId) {
        return findBook(bookId)
                .then(chapterRepository.findByBookIdOrderByOrderNumber(bookId).collectList())
                .flatMap(chapters -> linkRepository.findByTarget(StoryLink.CHAPTER_OBJECT, objectId)
                        .map(StoryLinkRepository.Row::targetId)
                        .collectList()
                        .flatMap(objectChapters -> {
                            List<String> blocking = chapters.stream()
                                    .filter(chapter -> objectChapters.contains(chapter.getId()))
                                    .map(chapter -> "\"" + chapter.getTitle() + "\"")
                                    .toList();
                            return blocking.isEmpty()
                                    ? linkService.remove(StoryLink.BOOK_OBJECT, bookId, objectId, "book")
                                    : Mono.<Void>error(new ResponseStatusException(HttpStatus.CONFLICT,
                                            "This object is still in chapter " + String.join(", ", blocking)
                                                    + ". Remove it from " + (blocking.size() == 1 ? "that chapter" : "those chapters") + " first."));
                        }))
                .then(Mono.defer(() -> getPage(bookId)));
    }

    // --- Helpers ---

    private static BookRef ref(Book book) {
        return book == null ? null : new BookRef(book.getId(), book.getTitle(), book.getOrderNumber());
    }

    private Mono<Book> findBook(Long bookId) {
        return bookRepository.findById(bookId).switchIfEmpty(notFound("Book", bookId));
    }

    private static <T> Mono<T> notFound(String label, Long id) {
        return Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, label + " not found with id: " + id));
    }

    private static <T> Mono<T> badRequest(String message) {
        return Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, message));
    }
}
