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
import com.storyhelper.model.Series;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.ChapterRepository;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.EventLinkRepository;
import com.storyhelper.repository.EventRepository;
import com.storyhelper.repository.LocationRepository;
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

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The chapter pages: the chapter in its book, and how characters, events, locations and objects feature in it.
 * Linking an event to a chapter also links it to the chapter's book and series, as event links require.
 */
@Service
@RequiredArgsConstructor
public class ChapterPageService {

    private final ChapterRepository chapterRepository;
    private final BookRepository bookRepository;
    private final SeriesRepository seriesRepository;
    private final CharacterRepository characterRepository;
    private final EventRepository eventRepository;
    private final LocationRepository locationRepository;
    private final StoryObjectRepository objectRepository;
    private final StoryLinkRepository linkRepository;
    private final EventLinkRepository eventLinkRepository;
    private final StoryLinkService linkService;
    private final StoryDocumentService documentService;
    private final StoryDayService storyDayService;

    public Mono<ChapterPageResponse> getPage(Long chapterId) {
        return findChapter(chapterId).flatMap(chapter -> bookRepository.findById(chapter.getBookId())
                .flatMap(book -> Mono.zip(
                        seriesRepository.findById(book.getSeriesId()),
                        chapterRepository.findByBookIdOrderByOrderNumber(book.getId()).collectList(),
                        Mono.zip(
                                linkService.characters(StoryLink.CHAPTER_CHARACTER, chapterId),
                                linkService.events(StoryLink.CHAPTER_EVENT, chapterId),
                                linkService.locations(StoryLink.CHAPTER_LOCATION, chapterId),
                                linkService.objects(StoryLink.CHAPTER_OBJECT, chapterId))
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

    @Transactional
    public Mono<ChapterPageResponse> saveCharacter(Long chapterId, Long characterId, ChapterLinkRequest request) {
        return Mono.defer(() -> {
            StoryLinkService.Details details = StoryLinkService.details(StoryLink.CHAPTER_CHARACTER, request);
            return findChapter(chapterId)
                    .flatMap(chapter -> Mono.zip(
                            bookRepository.findById(chapter.getBookId()),
                            characterRepository.findById(characterId).switchIfEmpty(notFound("Character", characterId))))
                    .flatMap(t -> Objects.equals(t.getT1().getSeriesId(), t.getT2().getSeriesId())
                            ? Mono.<Void>empty()
                            : badRequest("\"" + CharacterNames.displayName(t.getT2()) + "\" belongs to a different series"))
                    .then(Mono.defer(() -> linkService.save(StoryLink.CHAPTER_CHARACTER, chapterId, characterId, details)))
                    .then(Mono.defer(() -> getPage(chapterId)));
        });
    }

    @Transactional
    public Mono<ChapterPageResponse> saveEvent(Long chapterId, Long eventId, ChapterLinkRequest request) {
        return Mono.defer(() -> {
            StoryLinkService.Details details = StoryLinkService.details(StoryLink.CHAPTER_EVENT, request);
            return findChapter(chapterId)
                    .flatMap(chapter -> Mono.zip(
                            bookRepository.findById(chapter.getBookId()),
                            eventRepository.findActiveById(eventId).switchIfEmpty(notFound("Event", eventId))))
                    .flatMap(t -> {
                        Book book = t.getT1();
                        // An event's chapter link needs its book and series links too.
                        return eventLinkRepository.addIfMissing(com.storyhelper.repository.EventLink.SERIES, eventId, book.getSeriesId())
                                .then(eventLinkRepository.addIfMissing(com.storyhelper.repository.EventLink.BOOK, eventId, book.getId()));
                    })
                    .then(Mono.defer(() -> linkService.save(StoryLink.CHAPTER_EVENT, chapterId, eventId, details)))
                    .then(Mono.defer(() -> getPage(chapterId)));
        });
    }

    @Transactional
    public Mono<ChapterPageResponse> saveLocation(Long chapterId, Long locationId, ChapterLinkRequest request) {
        return Mono.defer(() -> {
            StoryLinkService.Details details = StoryLinkService.details(StoryLink.CHAPTER_LOCATION, request);
            return findChapter(chapterId)
                    .then(locationRepository.findActiveById(locationId).switchIfEmpty(notFound("Location", locationId)))
                    .then(Mono.defer(() -> linkService.save(StoryLink.CHAPTER_LOCATION, chapterId, locationId, details)))
                    .then(Mono.defer(() -> getPage(chapterId)));
        });
    }

    /** The object must be in the chapter's series; it joins the chapter's book too. */
    @Transactional
    public Mono<ChapterPageResponse> saveObject(Long chapterId, Long objectId, ChapterLinkRequest request) {
        return Mono.defer(() -> {
            StoryLinkService.Details details = StoryLinkService.details(StoryLink.CHAPTER_OBJECT, request);
            return findChapter(chapterId)
                    .flatMap(chapter -> Mono.zip(
                            bookRepository.findById(chapter.getBookId()),
                            objectRepository.findById(objectId).switchIfEmpty(notFound("Object", objectId))))
                    .flatMap(t -> {
                        Book book = t.getT1();
                        if (!Objects.equals(book.getSeriesId(), t.getT2().getSeriesId())) {
                            return badRequest("\"" + t.getT2().getName() + "\" belongs to a different series");
                        }
                        return linkRepository.exists(StoryLink.BOOK_OBJECT, book.getId(), objectId)
                                .flatMap(linked -> linked
                                        ? Mono.<Void>empty()
                                        : linkService.save(StoryLink.BOOK_OBJECT, book.getId(), objectId,
                                                StoryLinkService.details(StoryLink.BOOK_OBJECT, null)));
                    })
                    .then(Mono.defer(() -> linkService.save(StoryLink.CHAPTER_OBJECT, chapterId, objectId, details)))
                    .then(Mono.defer(() -> getPage(chapterId)));
        });
    }

    /** Unlinks; for an event only the chapter link goes, its book and series links stay. */
    @Transactional
    public Mono<ChapterPageResponse> removeLink(Long chapterId, StoryLink link, Long targetId) {
        return findChapter(chapterId)
                .then(linkService.remove(link, chapterId, targetId, "chapter"))
                .then(Mono.defer(() -> getPage(chapterId)));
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

    private static <T> Mono<T> badRequest(String message) {
        return Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, message));
    }
}
