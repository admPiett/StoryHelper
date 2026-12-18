package com.storyhelper.service;

import com.storyhelper.dto.ChapterLinkRequest;
import com.storyhelper.dto.ChapterPageResponse;
import com.storyhelper.dto.ChapterPageResponse.BookInfo;
import com.storyhelper.dto.ChapterPageResponse.ChapterInfo;
import com.storyhelper.dto.ChapterPageResponse.ChapterRef;
import com.storyhelper.dto.ChapterPageResponse.SeriesInfo;
import com.storyhelper.dto.DocumentSummary;
import com.storyhelper.dto.StoryLinkDtos.ElementLink;
import com.storyhelper.model.Book;
import com.storyhelper.model.Chapter;
import com.storyhelper.model.DocumentKind;
import com.storyhelper.model.DocumentOwner;
import com.storyhelper.model.Series;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.ChapterRepository;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.repository.StoryLink;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The chapter pages: the chapter in its book, and how the elements in it (characters, events, locations,
 * objects and any later kind) feature there. Linking an element to a chapter also links it to the chapter's
 * book and series (see {@link ElementPlacementService}).
 */
@Service
@RequiredArgsConstructor
public class ChapterPageService {

    private final ChapterRepository chapterRepository;
    private final BookRepository bookRepository;
    private final SeriesRepository seriesRepository;
    private final StoryLinkService linkService;
    private final StoryDocumentService documentService;
    private final StoryDayService storyDayService;

    public Mono<ChapterPageResponse> getPage(Long chapterId) {
        return findChapter(chapterId).flatMap(chapter -> bookRepository.findById(chapter.getBookId())
                .flatMap(book -> Mono.zip(
                        seriesRepository.findById(book.getSeriesId()),
                        chapterRepository.findByBookIdOrderByOrderNumber(book.getId()).collectList(),
                        linkService.elements(StoryLink.CHAPTER, chapterId),
                        documentService.summary(DocumentOwner.CHAPTER, chapterId, DocumentKind.OUTLINE),
                        documentService.summary(DocumentOwner.CHAPTER, chapterId, DocumentKind.TEXT),
                        storyDayService.dayZeroChapterId(book.getSeriesId()).defaultIfEmpty(-1L))
                        .map(t -> toResponse(chapter, book, t.getT1(), t.getT2(), t.getT3(),
                                t.getT4(), t.getT5(), chapterId.equals(t.getT6())))));
    }

    /** Marks the chapter as a prelude or not and sets its days; see {@link StoryDayService}. */
    public Mono<ChapterPageResponse> saveTiming(Long chapterId, boolean prelude, Integer startDay, Integer endDay) {
        return storyDayService.setChapterTiming(chapterId, prelude, startDay, endDay).then(Mono.defer(() -> getPage(chapterId)));
    }

    // --- Elements ---

    /**
     * Puts an element of any kind in the chapter, or changes its role, key flag and notes there. It
     * joins the chapter's book and series too; a kind with one series must already be in the chapter's.
     */
    @Transactional
    public Mono<ChapterPageResponse> saveElement(Long chapterId, Long elementId, ChapterLinkRequest request) {
        return linkService.saveInChapter(chapterId, elementId, request).then(Mono.defer(() -> getPage(chapterId)));
    }

    /** Takes an element out of the chapter; it stays in the chapter's book and series. */
    @Transactional
    public Mono<ChapterPageResponse> removeElement(Long chapterId, Long elementId) {
        return linkService.removeFromChapter(chapterId, elementId).then(Mono.defer(() -> getPage(chapterId)));
    }

    // --- Helpers ---

    private static ChapterPageResponse toResponse(Chapter chapter, Book book, Series series, List<Chapter> siblings,
                                                  List<ElementLink> elements, DocumentSummary outline,
                                                  DocumentSummary text, boolean dayZero) {
        Map<Integer, Chapter> byOrder = siblings.stream()
                .collect(Collectors.toMap(Chapter::getOrderNumber, Function.identity(), (a, b) -> a));
        return new ChapterPageResponse(
                new ChapterInfo(chapter.getId(), chapter.getBookId(), chapter.getTitle(), chapter.getDescription(),
                        chapter.getPurpose(), chapter.getOrderNumber(), Boolean.TRUE.equals(chapter.getIsPrelude()),
                        chapter.getStartDay(), chapter.getEndDay(), dayZero, chapter.getCreatedAt(), chapter.getUpdatedAt()),
                new BookInfo(book.getId(), book.getTitle(), book.getOrderNumber(), book.getSeriesId()),
                new SeriesInfo(series.getId(), series.getTitle()),
                siblings.size(),
                ref(byOrder.get(chapter.getOrderNumber() - 1)),
                ref(byOrder.get(chapter.getOrderNumber() + 1)),
                elements, outline, text);
    }

    private static ChapterRef ref(Chapter chapter) {
        return chapter == null ? null : new ChapterRef(chapter.getId(), chapter.getTitle(), chapter.getOrderNumber());
    }

    private Mono<Chapter> findChapter(Long chapterId) {
        return chapterRepository.findById(chapterId).switchIfEmpty(notFound("Chapter", chapterId));
    }

    private static <T> Mono<T> notFound(String label, Long id) {
        return Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, label + " not found with id: " + id));
    }
}
