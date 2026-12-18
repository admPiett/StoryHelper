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
 * The book pages: the book in its series, its chapters at a glance, and how the elements in it
 * (characters, events, locations, objects and any later kind) feature there.
 *
 * <p>Book links follow {@link ElementPlacementService}'s rules, and an element whose kind keeps a book
 * (a character) can't leave its last one.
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
                        linkService.elements(StoryLink.BOOK, bookId),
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
                            t.getT4(), t.getT5());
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

    // --- Elements ---

    /**
     * Puts an element of any kind in the book, or changes its role, key flag and notes there. It joins
     * the book's series too; a kind with one series must already be in the book's, and a location's
     * name must be free in the book and the series.
     */
    @Transactional
    public Mono<BookPageResponse> saveElement(Long bookId, Long elementId, ChapterLinkRequest request) {
        return linkService.saveInBook(bookId, elementId, request).then(Mono.defer(() -> getPage(bookId)));
    }

    /**
     * Takes an element out of the book. Refused (409) while one of the book's chapters still has it,
     * and for a character's last book.
     */
    @Transactional
    public Mono<BookPageResponse> removeElement(Long bookId, Long elementId) {
        return linkService.removeFromBook(bookId, elementId).then(Mono.defer(() -> getPage(bookId)));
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
