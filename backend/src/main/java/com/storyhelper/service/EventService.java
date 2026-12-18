package com.storyhelper.service;

import com.storyhelper.dto.EventDetailResponse;
import com.storyhelper.dto.EventDetailResponse.LinkSummary;
import com.storyhelper.dto.EventRequest;
import com.storyhelper.dto.EventResponse;
import com.storyhelper.dto.PaginatedResponse;
import com.storyhelper.model.Book;
import com.storyhelper.model.Chapter;
import com.storyhelper.model.Character;
import com.storyhelper.model.ElementKind;
import com.storyhelper.model.ElementLinkType;
import com.storyhelper.model.Event;
import com.storyhelper.model.Location;
import com.storyhelper.model.Series;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.ChapterRepository;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.ElementLinkRepository;
import com.storyhelper.repository.ElementSeriesRepository;
import com.storyhelper.repository.EventQueryRepository;
import com.storyhelper.repository.EventRepository;
import com.storyhelper.repository.LocationRepository;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.repository.StoryLink;
import com.storyhelper.repository.StoryLinkRepository;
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
 * Series, books and chapters follow {@link ElementPlacementService}'s rules: a linked chapter's book and a linked
 * book's series are linked too. Relationships between events live in {@link EventRelationshipService}.
 */
@Service
@RequiredArgsConstructor
public class EventService {

    private final EventRepository eventRepository;
    private final EventQueryRepository eventQueryRepository;
    private final EventRelationshipService eventRelationshipService;
    private final ElementPlacementService placement;
    private final ElementLinkService elementLinks;
    private final ElementSeriesRepository seriesLinks;
    private final StoryLinkRepository storyLinks;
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
        return findOrNotFound(id).flatMap(this::toDetail);
    }

    @Transactional
    public Mono<EventDetailResponse> createEvent(EventRequest request) {
        Links links = Links.of(request);
        return validateFields(request)
                .then(validateLinks(links))
                .then(placement.resolve(ElementKind.EVENT, null, links.seriesIds(), links.bookIds(), links.chapterIds()))
                .flatMap(target -> Mono.defer(() -> eventRepository.save(applyFields(new Event(), request, target.seriesIds())))
                        .flatMap(saved -> placement.apply(ElementKind.EVENT, saved.getId(), target)
                                .then(saveLinks(saved.getId(), links))
                                .thenReturn(saved)))
                .flatMap(this::toDetail);
    }

    @Transactional
    public Mono<EventDetailResponse> updateEvent(Long id, EventRequest request) {
        Links links = Links.of(request);
        return findOrNotFound(id)
                .flatMap(existing -> validateFields(request)
                        .then(validateLinks(links))
                        .then(placement.resolve(ElementKind.EVENT, id, links.seriesIds(), links.bookIds(), links.chapterIds()))
                        .flatMap(target -> Mono.defer(() -> {
                                    Event changed = applyFields(existing, request, target.seriesIds());
                                    // New dates must still agree with the event's Before/After relationships.
                                    return eventRelationshipService.requireConsistentTimeline(changed, null)
                                            .then(Mono.defer(() -> eventRepository.save(changed)));
                                })
                                .flatMap(saved -> placement.apply(ElementKind.EVENT, id, target)
                                        .then(saveLinks(id, links))
                                        .thenReturn(saved))))
                .flatMap(this::toDetail);
    }

    /** Deletes the event; the database removes its links and relationships. Related events stay as they are. */
    @Transactional
    public Mono<Void> deleteEvent(Long id) {
        return findOrNotFound(id).flatMap(event -> eventRepository.deleteById(id));
    }

    // --- Validation ---

    private Mono<Void> validateFields(EventRequest request) {
        if (request.getName() == null || request.getName().isBlank()) {
            return badRequest("Name is required");
        }
        List<String> types = ElementKind.EVENT.types();
        if (request.getType() == null || !types.contains(request.getType())) {
            return badRequest("Type must be one of: " + String.join(", ", types));
        }
        return Mono.fromRunnable(() -> StoryDayService.requireDays(request.getStartDay(), request.getEndDay(), false));
    }

    /**
     * The series whose timeline the event's days are on, from the series it's in once its books' and
     * chapters' series are added. Dated events need one of them; with exactly one, it's used without
     * being named. Throws 400 (call inside Mono.defer).
     */
    private static Long timelineSeries(EventRequest request, Set<Long> seriesIds) {
        Long requested = request.getTimelineSeriesId();
        boolean dated = request.getStartDay() != null || request.getEndDay() != null;
        if (requested != null && seriesIds.contains(requested)) {
            return requested;
        }
        Long only = seriesIds.size() == 1 ? seriesIds.iterator().next() : null;
        if (!dated) {
            return only;
        }
        if (requested != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The days must be on the timeline of a series the event is linked to");
        }
        if (only != null) {
            return only;
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, seriesIds.isEmpty()
                ? "Link the event to a series before giving it days: they're counted on a series' timeline"
                : "Choose which series' timeline the days are on");
    }

    private Mono<Void> validateLinks(Links links) {
        Mono<Void> series = requireAll(seriesRepository.findAllById(links.seriesIds()), Series::getId,
                links.seriesIds(), "Series").then();
        Mono<Void> books = requireAll(bookRepository.findAllById(links.bookIds()), Book::getId,
                links.bookIds(), "Book").then();
        Mono<Void> chapters = requireAll(chapterRepository.findAllById(links.chapterIds()), Chapter::getId,
                links.chapterIds(), "Chapter").then();
        Mono<Void> characters = requireAll(characterRepository.findAllById(links.characterIds()), Character::getId,
                links.characterIds(), "Character").then();
        Mono<Void> locations = requireAll(locationRepository.findAllById(links.locationIds()), Location::getId,
                links.locationIds(), "Location").then();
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

    private static Event applyFields(Event event, EventRequest request, Set<Long> seriesIds) {
        event.setName(request.getName().trim());
        event.setDescription(request.getDescription() == null || request.getDescription().isBlank()
                ? null : request.getDescription().trim());
        event.setStartDay(request.getStartDay());
        event.setEndDay(request.getEndDay());
        event.setTimelineSeriesId(timelineSeries(request, seriesIds));
        event.setType(request.getType());
        event.setUpdatedAt(LocalDateTime.now());
        return event;
    }

    private Mono<Void> saveLinks(Long eventId, Links links) {
        return elementLinks.replace(ElementLinkType.EVENT_CHARACTER, eventId,
                        ElementLinkService.plain(ElementLinkType.EVENT_CHARACTER, links.characterIds()))
                .then(elementLinks.replace(ElementLinkType.EVENT_LOCATION, eventId,
                        ElementLinkService.plain(ElementLinkType.EVENT_LOCATION, links.locationIds())));
    }

    private Mono<Event> findOrNotFound(Long id) {
        return eventRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found with id: " + id)));
    }

    // --- Response mapping ---

    /** List items, loading each link type for the whole page in one query. */
    private Mono<List<EventResponse>> toResponses(List<Event> events) {
        List<Long> ids = events.stream().map(Event::getId).toList();
        return Mono.zip(
                seriesLinks.findSeriesIds(ids),
                storyLinks.findParentIds(StoryLink.BOOK, ids),
                storyLinks.findParentIds(StoryLink.CHAPTER, ids),
                elementLinks.targetIds(ElementLinkType.EVENT_CHARACTER, ids),
                elementLinks.targetIds(ElementLinkType.EVENT_LOCATION, ids)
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

        Mono<List<LinkSummary>> series = linked(seriesLinks.findSeriesIds(id), seriesRepository::findAllById,
                s -> summary(s.getId(), s.getTitle(), null));
        Mono<List<LinkSummary>> books = linked(storyLinks.findParentIds(StoryLink.BOOK, id), bookRepository::findAllById,
                b -> summary(b.getId(), b.getTitle(), b.getSeriesId()));
        Mono<List<LinkSummary>> chapters = linked(storyLinks.findParentIds(StoryLink.CHAPTER, id), chapterRepository::findAllById,
                c -> summary(c.getId(), c.getTitle(), c.getBookId()));
        Mono<List<LinkSummary>> characters = linked(
                elementLinks.targets(ElementLinkType.EVENT_CHARACTER, id).map(ElementLinkRepository.Row::id),
                characterRepository::findAllById, c -> summary(c.getId(), CharacterNames.displayName(c), null));
        Mono<List<LinkSummary>> locations = linked(
                elementLinks.targets(ElementLinkType.EVENT_LOCATION, id).map(ElementLinkRepository.Row::id),
                locationRepository::findAllById, l -> summary(l.getId(), l.getName(), null));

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
                        // Events are deleted outright now; the field stays until the frontend stops reading it.
                        .isDeleted(false)
                        .build());
    }

    /** Linked records of one kind, loaded in a single query and sorted by title. */
    private <T> Mono<List<LinkSummary>> linked(Flux<Long> linkedIds, Function<Collection<Long>, Flux<T>> loader,
                                               Function<T, LinkSummary> toSummary) {
        return linkedIds.collectList()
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
