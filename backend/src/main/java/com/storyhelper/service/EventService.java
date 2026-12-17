package com.storyhelper.service;

import com.storyhelper.dto.EventDetailResponse;
import com.storyhelper.dto.EventDetailResponse.LinkSummary;
import com.storyhelper.dto.EventRequest;
import com.storyhelper.dto.EventResponse;
import com.storyhelper.dto.PaginatedResponse;
import com.storyhelper.model.Book;
import com.storyhelper.model.Chapter;
import com.storyhelper.model.Character;
import com.storyhelper.model.Event;
import com.storyhelper.model.Location;
import com.storyhelper.model.Series;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.ChapterRepository;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.EventLink;
import com.storyhelper.repository.EventLinkRepository;
import com.storyhelper.repository.EventQueryRepository;
import com.storyhelper.repository.EventRelationshipRepository;
import com.storyhelper.repository.EventRepository;
import com.storyhelper.repository.LocationRepository;
import com.storyhelper.repository.SeriesRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Events: CRUD, filtered listing in timeline order, and links to series, books, chapters, characters and locations.
 * Links follow the story hierarchy: a linked book's series and a linked chapter's book must be linked too.
 * Relationships between events live in {@link EventRelationshipService}.
 */
@Service
@RequiredArgsConstructor
public class EventService {

    private final EventRepository eventRepository;
    private final EventQueryRepository eventQueryRepository;
    private final EventLinkRepository eventLinkRepository;
    private final EventRelationshipRepository eventRelationshipRepository;
    private final EventRelationshipService eventRelationshipService;
    private final SeriesRepository seriesRepository;
    private final BookRepository bookRepository;
    private final ChapterRepository chapterRepository;
    private final CharacterRepository characterRepository;
    private final LocationRepository locationRepository;

    /** The links in a request, cleaned of nulls and duplicates. */
    private record Links(List<Long> seriesIds, List<Long> bookIds, List<Long> chapterIds,
                         List<Long> characterIds, List<Long> locationIds) {

        static Links of(EventRequest request) {
            return new Links(clean(request.getSeriesIds()), clean(request.getBookIds()), clean(request.getChapterIds()),
                    clean(request.getCharacterIds()), clean(request.getLocationIds()));
        }

        private static List<Long> clean(List<Long> ids) {
            return ids == null ? List.of() : ids.stream().filter(Objects::nonNull).distinct().toList();
        }
    }

    public Mono<PaginatedResponse<EventResponse>> getEvents(Integer page, Integer size, EventQueryRepository.Filter filter) {
        int safePage = page == null || page < 0 ? 0 : page;
        int safeSize = size == null || size < 1 ? 20 : Math.min(size, 100);

        return Mono.zip(eventQueryRepository.findIds(filter).collect(Collectors.toSet()),
                        eventRelationshipService.loadTimeline(null, null))
                .flatMap(loaded -> {
                    // Timeline order is worked out over all events (an undated event may be placed by
                    // events outside the filter), then narrowed to the matches and paged.
                    List<Long> matching = loaded.getT2().order().stream().filter(loaded.getT1()::contains).toList();
                    long total = matching.size();
                    List<Long> pageIds = matching.stream().skip((long) safePage * safeSize).limit(safeSize).toList();
                    Map<Long, Integer> position = new HashMap<>();
                    for (int i = 0; i < pageIds.size(); i++) {
                        position.put(pageIds.get(i), i);
                    }
                    return eventRepository.findAllById(pageIds)
                            .sort(Comparator.comparing(event -> position.get(event.getId())))
                            .collectList()
                            .flatMap(this::toResponses)
                            .map(content -> {
                                int totalPages = (int) Math.ceil((double) total / safeSize);
                                return PaginatedResponse.<EventResponse>builder()
                                        .content(content)
                                        .pageNumber(safePage)
                                        .pageSize(safeSize)
                                        .totalElements(total)
                                        .totalPages(totalPages)
                                        .hasNext(safePage + 1 < totalPages)
                                        .hasPrevious(safePage > 0 && total > 0)
                                        .build();
                            });
                });
    }

    public Mono<EventDetailResponse> getEventDetail(Long id) {
        return findActiveOrNotFound(id).flatMap(this::toDetail);
    }

    @Transactional
    public Mono<EventDetailResponse> createEvent(EventRequest request) {
        Links links = Links.of(request);
        return validateFields(request, links)
                .then(validateLinks(links))
                .then(Mono.defer(() -> {
                    LocalDateTime now = LocalDateTime.now();
                    Event event = Event.builder().isDeleted(false).createdAt(now).build();
                    return eventRepository.save(applyFields(event, request, links, now));
                }))
                .flatMap(saved -> saveLinks(saved.getId(), links).thenReturn(saved))
                .flatMap(this::toDetail);
    }

    @Transactional
    public Mono<EventDetailResponse> updateEvent(Long id, EventRequest request) {
        Links links = Links.of(request);
        return findActiveOrNotFound(id)
                .flatMap(existing -> validateFields(request, links)
                        .then(validateLinks(links))
                        .then(Mono.defer(() -> {
                            Event changed = applyFields(existing, request, links, LocalDateTime.now());
                            // New dates must still agree with the event's Before/After relationships.
                            return eventRelationshipService.requireConsistentTimeline(changed, null)
                                    .then(Mono.defer(() -> eventRepository.save(changed)));
                        })))
                .flatMap(saved -> saveLinks(saved.getId(), links).thenReturn(saved))
                .flatMap(this::toDetail);
    }

    /**
     * Soft-delete: the event is kept but hidden, and its links and relationships are removed.
     * Related events stay as they are.
     */
    @Transactional
    public Mono<Void> deleteEvent(Long id) {
        return findActiveOrNotFound(id)
                .flatMap(event -> eventLinkRepository.deleteAll(id)
                        .then(eventRelationshipRepository.deleteByEventId(id))
                        .then(Mono.defer(() -> {
                            LocalDateTime now = LocalDateTime.now();
                            event.setIsDeleted(true);
                            event.setDeletedAt(now);
                            event.setUpdatedAt(now);
                            return eventRepository.save(event);
                        })))
                .then();
    }

    // --- Validation ---

    private Mono<Void> validateFields(EventRequest request, Links links) {
        if (request.getName() == null || request.getName().isBlank()) {
            return badRequest("Name is required");
        }
        if (request.getType() == null || !Event.TYPES.contains(request.getType())) {
            return badRequest("Type must be one of: " + String.join(", ", Event.TYPES));
        }
        return Mono.fromRunnable(() -> {
            StoryDayService.requireDays(request.getStartDay(), request.getEndDay(), false);
            timelineSeries(request, links);
        });
    }

    /**
     * The series whose timeline the event's days are on. Dated events need one of their linked series;
     * with exactly one linked, it's used without being named.
     */
    private static Long timelineSeries(EventRequest request, Links links) {
        Long requested = request.getTimelineSeriesId();
        boolean dated = request.getStartDay() != null || request.getEndDay() != null;
        if (requested != null && links.seriesIds().contains(requested)) {
            return requested;
        }
        if (!dated) {
            return links.seriesIds().size() == 1 ? links.seriesIds().get(0) : null;
        }
        if (requested != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The days must be on the timeline of a series the event is linked to");
        }
        if (links.seriesIds().size() == 1) {
            return links.seriesIds().get(0);
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, links.seriesIds().isEmpty()
                ? "Link the event to a series before giving it days: they're counted on a series' timeline"
                : "Choose which series' timeline the days are on");
    }

    private Mono<Void> validateLinks(Links links) {
        Mono<Void> series = requireAll(seriesRepository.findAllById(links.seriesIds()), Series::getId,
                links.seriesIds(), "Series").then();

        Mono<Void> books = requireAll(bookRepository.findAllById(links.bookIds()), Book::getId, links.bookIds(), "Book")
                .flatMap(found -> found.stream()
                        .filter(book -> !links.seriesIds().contains(book.getSeriesId()))
                        .findFirst()
                        .<Mono<Void>>map(book -> badRequest(
                                "Book \"" + book.getTitle() + "\" can only be linked if its series is linked too"))
                        .orElse(Mono.empty()));

        Mono<Void> chapters = requireAll(chapterRepository.findAllById(links.chapterIds()), Chapter::getId,
                links.chapterIds(), "Chapter")
                .flatMap(found -> found.stream()
                        .filter(chapter -> !links.bookIds().contains(chapter.getBookId()))
                        .findFirst()
                        .<Mono<Void>>map(chapter -> badRequest(
                                "Chapter \"" + chapter.getTitle() + "\" can only be linked if its book is linked too"))
                        .orElse(Mono.empty()));

        Mono<Void> characters = requireAll(characterRepository.findAllById(links.characterIds()), Character::getId,
                links.characterIds(), "Character").then();

        Mono<Void> locations = requireAll(
                locationRepository.findAllById(links.locationIds()).filter(location -> !Boolean.TRUE.equals(location.getIsDeleted())),
                Location::getId, links.locationIds(), "Location").then();

        return series.then(books).then(chapters).then(characters).then(locations);
    }

    /** All wanted ids must be found; returns what was found. */
    private <T> Mono<List<T>> requireAll(Flux<T> found, Function<T, Long> idOf, List<Long> wanted, String label) {
        if (wanted.isEmpty()) {
            return Mono.just(List.of());
        }
        return found.collectList().flatMap(list -> {
            Set<Long> foundIds = list.stream().map(idOf).collect(Collectors.toSet());
            List<Long> missing = wanted.stream().filter(id -> !foundIds.contains(id)).toList();
            if (!missing.isEmpty()) {
                return badRequest(label + " not found with id: " + missing.stream().map(String::valueOf)
                        .collect(Collectors.joining(", ")));
            }
            return Mono.just(list);
        });
    }

    // --- Persistence helpers ---

    private Event applyFields(Event event, EventRequest request, Links links, LocalDateTime now) {
        event.setName(request.getName().trim());
        event.setDescription(request.getDescription() == null || request.getDescription().isBlank()
                ? null : request.getDescription().trim());
        event.setStartDay(request.getStartDay());
        event.setEndDay(request.getEndDay());
        event.setTimelineSeriesId(timelineSeries(request, links));
        event.setType(request.getType());
        event.setUpdatedAt(now);
        return event;
    }

    private Mono<Void> saveLinks(Long eventId, Links links) {
        return eventLinkRepository.replace(EventLink.SERIES, eventId, links.seriesIds())
                .then(eventLinkRepository.replace(EventLink.BOOK, eventId, links.bookIds()))
                .then(eventLinkRepository.replace(EventLink.CHAPTER, eventId, links.chapterIds()))
                .then(eventLinkRepository.replace(EventLink.CHARACTER, eventId, links.characterIds()))
                .then(eventLinkRepository.replace(EventLink.LOCATION, eventId, links.locationIds()));
    }

    private Mono<Event> findActiveOrNotFound(Long id) {
        return eventRepository.findActiveById(id)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found with id: " + id)));
    }

    // --- Response mapping ---

    /** List items, loading each link type for the whole page in one query. */
    private Mono<List<EventResponse>> toResponses(List<Event> events) {
        List<Long> ids = events.stream().map(Event::getId).toList();
        return Mono.zip(
                eventLinkRepository.findTargetIds(EventLink.SERIES, ids),
                eventLinkRepository.findTargetIds(EventLink.BOOK, ids),
                eventLinkRepository.findTargetIds(EventLink.CHAPTER, ids),
                eventLinkRepository.findTargetIds(EventLink.CHARACTER, ids),
                eventLinkRepository.findTargetIds(EventLink.LOCATION, ids)
        ).map(links -> events.stream()
                .map(event -> EventResponse.builder()
                        .id(event.getId())
                        .name(event.getName())
                        .description(event.getDescription())
                        .startDay(event.getStartDay())
                        .endDay(event.getEndDay())
                        .timelineSeriesId(event.getTimelineSeriesId())
                        .type(event.getType())
                        .seriesIds(idsFor(links.getT1(), event))
                        .bookIds(idsFor(links.getT2(), event))
                        .chapterIds(idsFor(links.getT3(), event))
                        .characterIds(idsFor(links.getT4(), event))
                        .locationIds(idsFor(links.getT5(), event))
                        .createdAt(event.getCreatedAt())
                        .updatedAt(event.getUpdatedAt())
                        .build())
                .toList());
    }

    private static List<Long> idsFor(Map<Long, List<Long>> links, Event event) {
        return links.getOrDefault(event.getId(), List.of());
    }

    private Mono<EventDetailResponse> toDetail(Event event) {
        Long id = event.getId();

        Mono<List<LinkSummary>> series = linked(EventLink.SERIES, id, seriesRepository::findAllById,
                s -> summary(s.getId(), s.getTitle(), null));
        Mono<List<LinkSummary>> books = linked(EventLink.BOOK, id, bookRepository::findAllById,
                b -> summary(b.getId(), b.getTitle(), b.getSeriesId()));
        Mono<List<LinkSummary>> chapters = linked(EventLink.CHAPTER, id, chapterRepository::findAllById,
                c -> summary(c.getId(), c.getTitle(), c.getBookId()));
        Mono<List<LinkSummary>> characters = linked(EventLink.CHARACTER, id, characterRepository::findAllById,
                c -> summary(c.getId(), CharacterNames.displayName(c), null));
        Mono<List<LinkSummary>> locations = linked(EventLink.LOCATION, id, locationRepository::findAllById,
                l -> summary(l.getId(), l.getName(), null));

        return Mono.zip(series, books, chapters, characters, locations, eventRelationshipService.getRelationships(id))
                .map(t -> EventDetailResponse.builder()
                        .id(id)
                        .name(event.getName())
                        .description(event.getDescription())
                        .startDay(event.getStartDay())
                        .endDay(event.getEndDay())
                        .timelineSeriesId(event.getTimelineSeriesId())
                        .type(event.getType())
                        .associatedSeries(t.getT1())
                        .associatedBooks(t.getT2())
                        .associatedChapters(t.getT3())
                        .characters(t.getT4())
                        .locations(t.getT5())
                        .relationships(t.getT6())
                        .createdAt(event.getCreatedAt())
                        .updatedAt(event.getUpdatedAt())
                        .isDeleted(Boolean.TRUE.equals(event.getIsDeleted()))
                        .build());
    }

    /** Linked records of one kind, loaded in a single query and sorted by title. */
    private <T> Mono<List<LinkSummary>> linked(EventLink link, Long eventId,
                                               Function<Collection<Long>, Flux<T>> loader,
                                               Function<T, LinkSummary> toSummary) {
        return eventLinkRepository.findTargetIds(link, eventId).collectList()
                .flatMap(ids -> ids.isEmpty()
                        ? Mono.just(List.<LinkSummary>of())
                        : loader.apply(new HashSet<>(ids)).map(toSummary)
                                .sort(Comparator.comparing(LinkSummary::getTitle, String.CASE_INSENSITIVE_ORDER))
                                .collectList());
    }

    private static LinkSummary summary(Long id, String title, Long parentId) {
        return LinkSummary.builder().id(id).title(title == null ? "" : title).parentId(parentId).build();
    }

    private static <T> Mono<T> badRequest(String message) {
        return Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, message));
    }
}
