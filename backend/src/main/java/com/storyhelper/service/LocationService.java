package com.storyhelper.service;

import com.storyhelper.dto.ContainmentRequest;
import com.storyhelper.dto.MentionSourceType;
import com.storyhelper.dto.LocationAssociationResponse;
import com.storyhelper.dto.LocationContainmentResponse;
import com.storyhelper.dto.LocationCycleCheckResponse;
import com.storyhelper.dto.LocationDetailResponse;
import com.storyhelper.dto.LocationRequest;
import com.storyhelper.dto.LocationResponse;
import com.storyhelper.dto.PaginatedResponse;
import com.storyhelper.dto.PeriodDtos.Period;
import com.storyhelper.dto.PeriodDtos.PeriodRequest;
import com.storyhelper.model.ElementKind;
import com.storyhelper.model.Location;
import com.storyhelper.model.LocationContainment;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.ElementSeriesRepository;
import com.storyhelper.repository.LocationContainmentRepository;
import com.storyhelper.repository.LocationRepository;
import com.storyhelper.repository.RelationshipPeriodRepository;
import com.storyhelper.repository.RelationshipPeriodRepository.Owner;
import com.storyhelper.repository.RelationshipPeriodRepository.PeriodValues;
import com.storyhelper.repository.StoryElementRepository;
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
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Locations: places in the story, in any number of series and books, which can contain each other.
 * Their series, books and chapters follow {@link ElementPlacementService}'s rules, and a location's
 * name is unique within each of its series and books, and among locations in no series or book.
 */
@Service
@RequiredArgsConstructor
public class LocationService {

    private final LocationRepository locationRepository;
    private final LocationContainmentRepository locationContainmentRepository;
    private final ElementSeriesRepository seriesLinks;
    private final StoryLinkRepository storyLinks;
    private final ElementPlacementService placement;
    private final LocationAssociationValidator locationAssociationValidator;
    private final LocationContainmentService locationContainmentService;
    private final SeriesRepository seriesRepository;
    private final BookRepository bookRepository;
    private final MentionService mentionService;
    private final StoryElementRepository elements;
    private final RelationshipPeriodRepository periods;
    private final PeriodService periodService;

    public Mono<PaginatedResponse<LocationResponse>> getLocations(Integer page, Integer size, Long seriesId, Long bookId, String type, String search) {
        int safePage = page == null || page < 0 ? 0 : page;
        int safeSize = size == null || size < 1 ? 20 : Math.min(size, 100);

        return selectBaseLocations(seriesId, bookId, search)
                .filter(location -> type == null || type.isBlank() || type.equals(location.getType()))
                .collectList()
                .flatMap(locations -> {
                    int total = locations.size();
                    int fromIndex = Math.min(safePage * safeSize, total);
                    int toIndex = Math.min(fromIndex + safeSize, total);
                    List<Location> pageItems = locations.subList(fromIndex, toIndex);

                    return Flux.fromIterable(pageItems)
                            .flatMap(this::toLocationResponse)
                            .collectList()
                            .map(content -> PaginatedResponse.<LocationResponse>builder()
                                    .content(content)
                                    .pageNumber(safePage)
                                    .pageSize(safeSize)
                                    .totalElements((long) total)
                                    .totalPages(total == 0 ? 0 : (int) Math.ceil((double) total / safeSize))
                                    .hasNext(toIndex < total)
                                    .hasPrevious(safePage > 0 && total > 0)
                                    .build());
                });
    }

    public Mono<LocationDetailResponse> getLocationDetail(Long id) {
        return locationRepository.findById(id)
                .switchIfEmpty(notFound(id))
                .flatMap(this::toLocationDetailResponse);
    }

    /** The description's {{mentions}}, which must each name an element. */
    private Mono<Void> saveMentions(Location location) {
        return mentionService.replaceSourceMentions(MentionSourceType.LOCATION, location.getId(), location.getDescription())
                .doOnNext(location::setDescription)
                .then();
    }

    /** The series and books asked for, plus the series of those books; the name must be free in all of them. */
    @Transactional
    public Mono<LocationDetailResponse> createLocation(LocationRequest request) {
        List<Long> seriesIds = normalizeIds(request.getSeriesIds());
        List<Long> bookIds = normalizeIds(request.getBookIds());
        return validateAssociations(seriesIds, bookIds)
                .then(placement.resolve(ElementKind.LOCATION, null, seriesIds, bookIds, null))
                .flatMap(target -> locationAssociationValidator.validateNameUniqueness(request.getName(),
                                new ArrayList<>(target.seriesIds()), new ArrayList<>(target.bookIds()), null)
                        .then(saveNewLocation(request))
                        .flatMap(location -> placement.apply(ElementKind.LOCATION, location.getId(), target)
                                .then(saveMentions(location))
                                .thenReturn(location)))
                .flatMap(this::toLocationDetailResponse);
    }

    /**
     * As for create. The form doesn't list chapters: the location stays in its chapters, so leaving
     * out a book one of them is in is refused (409).
     */
    @Transactional
    public Mono<LocationDetailResponse> updateLocation(Long id, LocationRequest request) {
        List<Long> seriesIds = normalizeIds(request.getSeriesIds());
        List<Long> bookIds = normalizeIds(request.getBookIds());
        return locationRepository.findById(id)
                .switchIfEmpty(notFound(id))
                .flatMap(existing -> validateAssociations(seriesIds, bookIds)
                        .then(placement.resolve(ElementKind.LOCATION, id, seriesIds, bookIds, null))
                        .flatMap(target -> locationAssociationValidator.validateNameUniqueness(request.getName(),
                                        new ArrayList<>(target.seriesIds()), new ArrayList<>(target.bookIds()), id)
                                .then(updateExistingLocation(existing, request))
                                .flatMap(location -> placement.apply(ElementKind.LOCATION, id, target)
                                        .then(saveMentions(location))
                                        .thenReturn(location))))
                .flatMap(this::toLocationDetailResponse);
    }

    /** Deletes the location; the database removes its containment, places and links. */
    @Transactional
    public Mono<Void> deleteLocation(Long id) {
        return locationRepository.findById(id)
                .switchIfEmpty(notFound(id))
                .flatMap(location -> locationRepository.deleteById(id));
    }

    public Mono<PaginatedResponse<LocationDetailResponse.LocationSummary>> getContainedLocations(Long locationId, Integer page, Integer size) {
        int safePage = page == null || page < 0 ? 0 : page;
        int safeSize = size == null || size < 1 ? 20 : Math.min(size, 100);

        return locationRepository.findById(locationId)
                .switchIfEmpty(notFound(locationId))
                .then(containmentSummaries(locationId,
                        locationContainmentRepository.findByParentLocationId(locationId), LocationContainment::getChildLocationId))
                .map(children -> {
                    int total = children.size();
                    int fromIndex = Math.min(safePage * safeSize, total);
                    int toIndex = Math.min(fromIndex + safeSize, total);
                    List<LocationDetailResponse.LocationSummary> pageItems = children.subList(fromIndex, toIndex);

                    return PaginatedResponse.<LocationDetailResponse.LocationSummary>builder()
                            .content(pageItems)
                            .pageNumber(safePage)
                            .pageSize(safeSize)
                            .totalElements((long) total)
                            .totalPages(total == 0 ? 0 : (int) Math.ceil((double) total / safeSize))
                            .hasNext(toIndex < total)
                            .hasPrevious(safePage > 0 && total > 0)
                            .build();
                });
    }

    /**
     * Puts a location inside another, with an optional period. A pair can be contained more than once,
     * over different periods. 400 for a cycle, whatever the periods, or a period that doesn't check out.
     */
    @Transactional
    public Mono<LocationContainmentResponse> addContainedLocation(Long parentLocationId, Long childLocationId, ContainmentRequest request) {
        PeriodRequest period = request == null ? null : request.period();
        return Mono.zip(
                        locationRepository.findById(parentLocationId).switchIfEmpty(notFound(parentLocationId)),
                        locationRepository.findById(childLocationId).switchIfEmpty(notFound(childLocationId))
                )
                .flatMap(tuple -> locationContainmentService.validateLink(parentLocationId, childLocationId)
                        .then(checkPeriod(period, parentLocationId, childLocationId))
                        .flatMap(checked -> locationContainmentRepository.save(LocationContainment.builder()
                                        .parentLocationId(parentLocationId)
                                        .childLocationId(childLocationId)
                                        .createdAt(LocalDateTime.now())
                                        .updatedAt(LocalDateTime.now())
                                        .build())
                                .flatMap(link -> periods.replace(Owner.LOCATION_CONTAINMENT, link.getId(), checked).thenReturn(link)))
                        .flatMap(link -> toContainmentResponse(link, tuple.getT1(), tuple.getT2())));
    }

    /** Changes a containment's period; none makes it always true. 404 if there's no such containment. */
    @Transactional
    public Mono<LocationContainmentResponse> updateContainment(Long containmentId, ContainmentRequest request) {
        PeriodRequest period = request == null ? null : request.period();
        return findContainment(containmentId)
                .flatMap(link -> checkPeriod(period, link.getParentLocationId(), link.getChildLocationId())
                        .flatMap(checked -> {
                            link.setUpdatedAt(LocalDateTime.now());
                            return locationContainmentRepository.save(link)
                                    .then(periods.replace(Owner.LOCATION_CONTAINMENT, containmentId, checked));
                        })
                        .then(Mono.zip(locationRepository.findById(link.getParentLocationId()),
                                locationRepository.findById(link.getChildLocationId())))
                        .flatMap(pair -> toContainmentResponse(link, pair.getT1(), pair.getT2())));
    }

    /** Removes one containment. 404 if there's no such containment. */
    @Transactional
    public Mono<Void> removeContainment(Long containmentId) {
        return findContainment(containmentId)
                .flatMap(link -> locationContainmentRepository.deleteById(containmentId));
    }

    /** Removes every containment of the child in the parent, whatever their periods. */
    @Transactional
    public Mono<Void> removeContainedLocation(Long parentLocationId, Long childLocationId) {
        return locationContainmentRepository.deleteByParentLocationIdAndChildLocationId(parentLocationId, childLocationId);
    }

    private Mono<LocationContainment> findContainment(Long containmentId) {
        return locationContainmentRepository.findById(containmentId)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Containment not found with id: " + containmentId)));
    }

    private Mono<Optional<PeriodValues>> checkPeriod(PeriodRequest period, Long parentId, Long childId) {
        if (period == null || (period.start() == null && period.end() == null)) {
            return Mono.just(Optional.empty());
        }
        return elements.findById(parentId)
                .zipWith(elements.findById(childId))
                .flatMap(pair -> periodService.check(period, pair.getT1(), pair.getT2()));
    }

    public Mono<LocationCycleCheckResponse> wouldCreateCycle(Long parentLocationId, Long childLocationId) {
        return locationContainmentService.wouldCreateCycle(parentLocationId, childLocationId)
                .map(wouldCreateCycle -> LocationCycleCheckResponse.builder()
                        .wouldCreateCycle(wouldCreateCycle)
                        .reason(Boolean.TRUE.equals(wouldCreateCycle)
                                ? "Adding this relationship would create a containment cycle"
                                : null)
                        .build());
    }

    /** The location's name must be free in the series. */
    @Transactional
    public Mono<LocationAssociationResponse> addSeriesAssociation(Long locationId, Long seriesId) {
        return placement.lockElement(ElementKind.LOCATION, locationId)
                .flatMap(location -> seriesRepository.findById(seriesId)
                        .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, "Series not found with id: " + seriesId)))
                        .then(placement.addToSeries(location, seriesId)))
                .flatMap(added -> added
                        ? Mono.just(LocationAssociationResponse.builder()
                                .locationId(locationId)
                                .seriesId(seriesId)
                                .createdAt(LocalDateTime.now())
                                .build())
                        : Mono.error(new ResponseStatusException(HttpStatus.CONFLICT, "Location is already associated with this series")));
    }

    /** Refused (409) while one of the series' books still has the location. */
    @Transactional
    public Mono<Void> removeSeriesAssociation(Long locationId, Long seriesId) {
        return placement.lock(ElementKind.LOCATION, locationId)
                .flatMap(location -> placement.removeFromSeries(location, seriesId))
                .then();
    }

    /** The location joins the book's series too; its name must be free in both. */
    @Transactional
    public Mono<LocationAssociationResponse> addBookAssociation(Long locationId, Long bookId) {
        return placement.lockElement(ElementKind.LOCATION, locationId)
                .flatMap(location -> bookRepository.findById(bookId)
                        .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, "Book not found with id: " + bookId)))
                        .flatMap(book -> placement.saveInBook(location, book, null)))
                .flatMap(added -> added
                        ? Mono.just(LocationAssociationResponse.builder()
                                .locationId(locationId)
                                .bookId(bookId)
                                .createdAt(LocalDateTime.now())
                                .build())
                        : Mono.error(new ResponseStatusException(HttpStatus.CONFLICT, "Location is already associated with this book")));
    }

    /** Refused (409) while one of the book's chapters still has the location. */
    @Transactional
    public Mono<Void> removeBookAssociation(Long locationId, Long bookId) {
        return placement.lock(ElementKind.LOCATION, locationId)
                .flatMap(location -> placement.removeFromBook(location, bookId))
                .then();
    }

    private Flux<Location> selectBaseLocations(Long seriesId, Long bookId, String search) {
        if (seriesId != null) {
            Flux<Location> scoped = locationRepository.findBySeriesId(seriesId);
            if (bookId != null) {
                return scoped.concatMap(location -> storyLinks.findParentIds(StoryLink.BOOK, location.getId())
                        .collectList()
                        .filter(bookIds -> bookIds.contains(bookId))
                        .map(ignored -> location));
            }
            if (search != null && !search.isBlank()) {
                return scoped.filter(location -> matchesSearch(location, search));
            }
            return scoped;
        }
        if (bookId != null) {
            Flux<Location> scoped = locationRepository.findByBookId(bookId);
            if (search != null && !search.isBlank()) {
                return scoped.filter(location -> matchesSearch(location, search));
            }
            return scoped;
        }
        if (search != null && !search.isBlank()) {
            return locationRepository.search(search);
        }
        return locationRepository.findAll();
    }

    private boolean matchesSearch(Location location, String search) {
        String normalizedSearch = search.toLowerCase();
        return (location.getName() != null && location.getName().toLowerCase().contains(normalizedSearch))
                || (location.getDescription() != null && location.getDescription().toLowerCase().contains(normalizedSearch));
    }

    private Mono<Location> saveNewLocation(LocationRequest request) {
        return locationRepository.save(Location.builder()
                .name(request.getName().trim())
                .description(blankToNull(request.getDescription()))
                .type(request.getType())
                .build());
    }

    private Mono<Location> updateExistingLocation(Location existing, LocationRequest request) {
        existing.setName(request.getName().trim());
        existing.setDescription(blankToNull(request.getDescription()));
        existing.setType(request.getType());
        return locationRepository.save(existing);
    }

    private Mono<Void> validateAssociations(List<Long> seriesIds, List<Long> bookIds) {
        return Flux.fromIterable(seriesIds)
                .concatMap(seriesId -> seriesRepository.findById(seriesId)
                        .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, "Series not found with id: " + seriesId)))
                        .then())
                .thenMany(Flux.fromIterable(bookIds)
                        .concatMap(bookId -> bookRepository.findById(bookId)
                                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, "Book not found with id: " + bookId)))
                                .then()))
                .then();
    }

    private Mono<LocationResponse> toLocationResponse(Location location) {
        return Mono.zip(
                        seriesLinks.findSeriesIds(location.getId()).collectList(),
                        storyLinks.findParentIds(StoryLink.BOOK, location.getId()).collectList()
                )
                .map(tuple -> LocationResponse.builder()
                        .id(location.getId())
                        .name(location.getName())
                        .description(location.getDescription())
                        .type(location.getType())
                        .seriesIds(tuple.getT1())
                        .bookIds(tuple.getT2())
                        .createdAt(location.getCreatedAt())
                        .updatedAt(location.getUpdatedAt())
                        .build());
    }

    private Mono<LocationDetailResponse> toLocationDetailResponse(Location location) {
        Mono<List<LocationDetailResponse.LocationSummary>> containedLocations = containmentSummaries(location.getId(),
                locationContainmentRepository.findByParentLocationId(location.getId()), LocationContainment::getChildLocationId);

        Mono<List<LocationDetailResponse.LocationSummary>> parentLocations = containmentSummaries(location.getId(),
                locationContainmentRepository.findByChildLocationId(location.getId()), LocationContainment::getParentLocationId);

        Mono<List<LocationDetailResponse.AssociationSummary>> associatedSeries = seriesLinks.findSeriesIds(location.getId())
                .concatMap(seriesRepository::findById)
                .map(series -> LocationDetailResponse.AssociationSummary.builder()
                        .id(series.getId())
                        .title(series.getTitle())
                        .build())
                .collectList();

        Mono<List<LocationDetailResponse.AssociationSummary>> associatedBooks = storyLinks.findParentIds(StoryLink.BOOK, location.getId())
                .concatMap(bookRepository::findById)
                .map(book -> LocationDetailResponse.AssociationSummary.builder()
                        .id(book.getId())
                        .title(book.getTitle())
                        .build())
                .collectList();

        return Mono.zip(containedLocations, parentLocations, associatedSeries, associatedBooks)
                .map(tuple -> LocationDetailResponse.builder()
                        .id(location.getId())
                        .name(location.getName())
                        .description(location.getDescription())
                        .type(location.getType())
                        .containedLocations(tuple.getT1())
                        .parentLocations(tuple.getT2())
                        .associatedSeries(tuple.getT3())
                        .associatedBooks(tuple.getT4())
                        .createdAt(location.getCreatedAt())
                        .updatedAt(location.getUpdatedAt())
                        .build());
    }

    private LocationDetailResponse.LocationSummary toLocationSummary(Location location) {
        return LocationDetailResponse.LocationSummary.builder()
                .id(location.getId())
                .name(location.getName())
                .description(location.getDescription())
                .type(location.getType())
                .build();
    }

    /**
     * The other locations of a location's containments, each with the containment's id and period:
     * by name, then when each starts. A location inside another more than once is listed once per
     * containment.
     */
    private Mono<List<LocationDetailResponse.LocationSummary>> containmentSummaries(
            Long locationId, Flux<LocationContainment> containments, Function<LocationContainment, Long> other) {
        return containments.collectList()
                .flatMap(links -> {
                    if (links.isEmpty()) {
                        return Mono.just(List.<LocationDetailResponse.LocationSummary>of());
                    }
                    Set<Long> locationIds = new HashSet<>();
                    locationIds.add(locationId);
                    links.forEach(link -> locationIds.add(other.apply(link)));
                    return Mono.zip(
                                    Flux.fromIterable(locationIds).concatMap(locationRepository::findById)
                                            .collectMap(Location::getId),
                                    periodService.periodsOf(Owner.LOCATION_CONTAINMENT,
                                            links.stream().map(LocationContainment::getId).toList()),
                                    seriesLinks.findSeriesIds(locationIds))
                            .map(found -> links.stream()
                                    .filter(link -> found.getT1().containsKey(other.apply(link)))
                                    .map(link -> {
                                        LocationDetailResponse.LocationSummary summary = toLocationSummary(found.getT1().get(other.apply(link)));
                                        summary.setContainmentId(link.getId());
                                        summary.setPeriod(found.getT2().get(link.getId()));
                                        summary.setSharedSeriesIds(PeriodService.shared(found.getT3(), locationId, other.apply(link)));
                                        return summary;
                                    })
                                    .sorted(Comparator.comparing((LocationDetailResponse.LocationSummary summary) -> summary.getName(),
                                                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                                            .thenComparing(LocationService::startDay, Comparator.nullsFirst(Comparator.naturalOrder()))
                                            .thenComparing(LocationDetailResponse.LocationSummary::getContainmentId))
                                    .toList());
                });
    }

    private static Integer startDay(LocationDetailResponse.LocationSummary summary) {
        Period period = summary.getPeriod();
        return period == null || period.start() == null ? null : period.start().resolvedDay();
    }

    private Mono<LocationContainmentResponse> toContainmentResponse(LocationContainment containment, Location parent, Location child) {
        return Mono.zip(periodService.periodsOf(Owner.LOCATION_CONTAINMENT, List.of(containment.getId())),
                        seriesLinks.findSeriesIds(List.of(parent.getId(), child.getId())))
                .map(found -> LocationContainmentResponse.builder()
                        .id(containment.getId())
                        .parentLocationId(containment.getParentLocationId())
                        .childLocationId(containment.getChildLocationId())
                        .parentLocation(toLocationSummary(parent))
                        .childLocation(toLocationSummary(child))
                        .createdAt(containment.getCreatedAt())
                        .period(found.getT1().get(containment.getId()))
                        .sharedSeriesIds(PeriodService.shared(found.getT2(), parent.getId(), child.getId()))
                        .build());
    }

    private List<Long> normalizeIds(List<Long> ids) {
        if (ids == null) {
            return Collections.emptyList();
        }
        return ids.stream()
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
    }

    private String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private <T> Mono<T> notFound(Long id) {
        return Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Location not found with id: " + id));
    }
}
