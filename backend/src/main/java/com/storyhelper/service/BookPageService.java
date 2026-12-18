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
import com.storyhelper.model.ElementKind;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.ChapterRepository;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.DocumentStore;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.repository.StoryLink;
import com.storyhelper.repository.StoryLinkRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The book pages: the book in its series, its chapters at a glance, and how characters, events,
 * locations and objects feature in it.
 *
 * <p>Book links follow {@link ElementPlacementService}'s rules, and a character stays linked to at
 * least one book.
 */
@Service
@RequiredArgsConstructor
public class BookPageService {

    private final BookRepository bookRepository;
    private final SeriesRepository seriesRepository;
    private final ChapterRepository chapterRepository;
    private final CharacterRepository characterRepository;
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
                        linkService.characters(StoryLink.BOOK, bookId),
                        linkService.events(StoryLink.BOOK, bookId),
                        linkService.locations(StoryLink.BOOK, bookId),
                        linkService.objects(StoryLink.BOOK, bookId),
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
        Mono<Map<Long, List<String>>> povs = linkRepository.findByParentsAndRole(StoryLink.CHAPTER, ids, ElementKind.CHARACTER, "POV")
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
    // Each is for one kind: another kind's id is 404, as if there were no such element. Removing is
    // refused (409) while one of the book's chapters still has the element.

    /** The character must be in the book's series. */
    @Transactional
    public Mono<BookPageResponse> saveCharacter(Long bookId, Long characterId, ChapterLinkRequest request) {
        return save(ElementKind.CHARACTER, bookId, characterId, request);
    }

    /** The event joins the book's series too. */
    @Transactional
    public Mono<BookPageResponse> saveEvent(Long bookId, Long eventId, ChapterLinkRequest request) {
        return save(ElementKind.EVENT, bookId, eventId, request);
    }

    /** The location's name must be free in the book, and in the book's series if it joins it. */
    @Transactional
    public Mono<BookPageResponse> saveLocation(Long bookId, Long locationId, ChapterLinkRequest request) {
        return save(ElementKind.LOCATION, bookId, locationId, request);
    }

    /** The object must be in the book's series. */
    @Transactional
    public Mono<BookPageResponse> saveObject(Long bookId, Long objectId, ChapterLinkRequest request) {
        return save(ElementKind.OBJECT, bookId, objectId, request);
    }

    /** A character must stay linked to at least one book. */
    @Transactional
    public Mono<BookPageResponse> removeCharacter(Long bookId, Long characterId) {
        return linkService.removeFromBook(ElementKind.CHARACTER, bookId, characterId,
                        character -> linkRepository.findParentIds(StoryLink.BOOK, character.id()).count()
                                .flatMap(books -> books <= 1
                                        ? Mono.<Void>error(new ResponseStatusException(HttpStatus.CONFLICT,
                                                character.name() + " must stay linked to at least one book"))
                                        : Mono.<Void>empty()))
                .then(Mono.defer(() -> getPage(bookId)));
    }

    @Transactional
    public Mono<BookPageResponse> removeEvent(Long bookId, Long eventId) {
        return remove(ElementKind.EVENT, bookId, eventId);
    }

    @Transactional
    public Mono<BookPageResponse> removeLocation(Long bookId, Long locationId) {
        return remove(ElementKind.LOCATION, bookId, locationId);
    }

    @Transactional
    public Mono<BookPageResponse> removeObject(Long bookId, Long objectId) {
        return remove(ElementKind.OBJECT, bookId, objectId);
    }

    private Mono<BookPageResponse> save(ElementKind kind, Long bookId, Long elementId, ChapterLinkRequest request) {
        return linkService.saveInBook(kind, bookId, elementId, request).then(Mono.defer(() -> getPage(bookId)));
    }

    private Mono<BookPageResponse> remove(ElementKind kind, Long bookId, Long elementId) {
        return linkService.removeFromBook(kind, bookId, elementId).then(Mono.defer(() -> getPage(bookId)));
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
}
