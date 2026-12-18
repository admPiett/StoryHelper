package com.storyhelper.service;

import com.storyhelper.dto.ChapterLinkRequest;
import com.storyhelper.dto.ChapterPageResponse;
import com.storyhelper.dto.ChapterPageResponse.BookInfo;
import com.storyhelper.dto.ChapterPageResponse.ChapterInfo;
import com.storyhelper.dto.ChapterPageResponse.ChapterRef;
import com.storyhelper.dto.ChapterPageResponse.SeriesInfo;
import com.storyhelper.dto.DocumentSummary;
import com.storyhelper.dto.StoryLinkDtos.CharacterLink;
import com.storyhelper.dto.StoryLinkDtos.EventLink;
import com.storyhelper.dto.StoryLinkDtos.LocationLink;
import com.storyhelper.dto.StoryLinkDtos.ObjectLink;
import com.storyhelper.model.Book;
import com.storyhelper.model.Chapter;
import com.storyhelper.model.DocumentKind;
import com.storyhelper.model.DocumentOwner;
import com.storyhelper.model.ElementKind;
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
 * The chapter pages: the chapter in its book, and how characters, events, locations and objects feature in it.
 * Linking anything to a chapter also links it to the chapter's book and series (see {@link ElementPlacementService}).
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
                        Mono.zip(
                                linkService.characters(StoryLink.CHAPTER, chapterId),
                                linkService.events(StoryLink.CHAPTER, chapterId),
                                linkService.locations(StoryLink.CHAPTER, chapterId),
                                linkService.objects(StoryLink.CHAPTER, chapterId))
                                .map(l -> new Links(l.getT1(), l.getT2(), l.getT3(), l.getT4())),
                        documentService.summary(DocumentOwner.CHAPTER, chapterId, DocumentKind.OUTLINE),
                        documentService.summary(DocumentOwner.CHAPTER, chapterId, DocumentKind.TEXT),
                        storyDayService.dayZeroChapterId(book.getSeriesId()).defaultIfEmpty(-1L))
                        .map(t -> toResponse(chapter, book, t.getT1(), t.getT2(), t.getT3(),
                                t.getT4(), t.getT5(), chapterId.equals(t.getT6())))));
    }

    private record Links(List<CharacterLink> characters, List<EventLink> events, List<LocationLink> locations,
                         List<ObjectLink> objects) {
    }

    /** Marks the chapter as a prelude or not and sets its days; see {@link StoryDayService}. */
    public Mono<ChapterPageResponse> saveTiming(Long chapterId, boolean prelude, Integer startDay, Integer endDay) {
        return storyDayService.setChapterTiming(chapterId, prelude, startDay, endDay).then(Mono.defer(() -> getPage(chapterId)));
    }

    // --- Links ---
    // Each is for one kind: another kind's id is 404, as if there were no such element.

    /** The character must be in the chapter's series; it joins the chapter's book too. */
    @Transactional
    public Mono<ChapterPageResponse> saveCharacter(Long chapterId, Long characterId, ChapterLinkRequest request) {
        return save(ElementKind.CHARACTER, chapterId, characterId, request);
    }

    /** The event joins the chapter's book and series too. */
    @Transactional
    public Mono<ChapterPageResponse> saveEvent(Long chapterId, Long eventId, ChapterLinkRequest request) {
        return save(ElementKind.EVENT, chapterId, eventId, request);
    }

    /** The location joins the chapter's book and series too, if its name is free in them. */
    @Transactional
    public Mono<ChapterPageResponse> saveLocation(Long chapterId, Long locationId, ChapterLinkRequest request) {
        return save(ElementKind.LOCATION, chapterId, locationId, request);
    }

    /** The object must be in the chapter's series; it joins the chapter's book too. */
    @Transactional
    public Mono<ChapterPageResponse> saveObject(Long chapterId, Long objectId, ChapterLinkRequest request) {
        return save(ElementKind.OBJECT, chapterId, objectId, request);
    }

    /** Takes an element of the kind out of the chapter; it stays in the chapter's book and series. */
    @Transactional
    public Mono<ChapterPageResponse> removeLink(Long chapterId, ElementKind kind, Long elementId) {
        return linkService.removeFromChapter(kind, chapterId, elementId).then(Mono.defer(() -> getPage(chapterId)));
    }

    private Mono<ChapterPageResponse> save(ElementKind kind, Long chapterId, Long elementId, ChapterLinkRequest request) {
        return linkService.saveInChapter(kind, chapterId, elementId, request).then(Mono.defer(() -> getPage(chapterId)));
    }

    // --- Helpers ---

    private static ChapterPageResponse toResponse(Chapter chapter, Book book, Series series, List<Chapter> siblings,
                                                  Links links, DocumentSummary outline, DocumentSummary text,
                                                  boolean dayZero) {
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
                links.characters(), links.events(), links.locations(), links.objects(), outline, text);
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
