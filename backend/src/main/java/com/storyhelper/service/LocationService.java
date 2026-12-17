package com.storyhelper.service;

import com.storyhelper.dto.LocationAssociationResponse;
import com.storyhelper.dto.LocationContainmentResponse;
import com.storyhelper.dto.LocationCycleCheckResponse;
import com.storyhelper.dto.LocationDetailResponse;
import com.storyhelper.dto.LocationRequest;
import com.storyhelper.dto.LocationResponse;
import com.storyhelper.dto.PaginatedResponse;
import com.storyhelper.model.Location;
import com.storyhelper.model.LocationBook;
import com.storyhelper.model.LocationContainment;
import com.storyhelper.model.LocationSeries;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.LocationBookRepository;
import com.storyhelper.repository.LocationContainmentRepository;
import com.storyhelper.repository.LocationRepository;
import com.storyhelper.repository.LocationSeriesRepository;
import com.storyhelper.repository.SeriesRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LocationService {

    private final LocationRepository locationRepository;
    private final LocationContainmentRepository locationContainmentRepository;
    private final LocationSeriesRepository locationSeriesRepository;
    private final LocationBookRepository locationBookRepository;
    private final LocationAssociationValidator locationAssociationValidator;
        private final LocationContainmentService locationContainmentService;
    private final SeriesRepository seriesRepository;
    private final BookRepository bookRepository;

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
        return locationRepository.findActiveById(id)
                .switchIfEmpty(notFound(id))
                .flatMap(this::toLocationDetailResponse);
    }

    @Transactional
    public Mono<LocationDetailResponse> createLocation(LocationRequest request) {
        List<Long> seriesIds = normalizeIds(request.getSeriesIds());
        List<Long> bookIds = normalizeIds(request.getBookIds());
        return validateAssociations(seriesIds, bookIds)
                .then(locationAssociationValidator.validateNameUniqueness(request.getName(), seriesIds, bookIds, null))
                .then(saveNewLocation(request))
                .flatMap(location -> syncAssociations(location.getId(), seriesIds, bookIds).thenReturn(location))
                .flatMap(this::toLocationDetailResponse);
    }

    @Transactional
    public Mono<LocationDetailResponse> updateLocation(Long id, LocationRequest request) {
        List<Long> seriesIds = normalizeIds(request.getSeriesIds());
        List<Long> bookIds = normalizeIds(request.getBookIds());
        return locationRepository.findActiveById(id)
                .switchIfEmpty(notFound(id))
                .flatMap(existing -> validateAssociations(seriesIds, bookIds)
                        .then(locationAssociationValidator.validateNameUniqueness(request.getName(), seriesIds, bookIds, id))
                        .then(updateExistingLocation(existing, request))
                )
                .flatMap(location -> syncAssociations(location.getId(), seriesIds, bookIds).thenReturn(location))
                .flatMap(this::toLocationDetailResponse);
    }

    @Transactional
    public Mono<Void> deleteLocation(Long id) {
        return locationRepository.findActiveById(id)
                .switchIfEmpty(notFound(id))
                .flatMap(location -> deleteContainmentLinks(id)
                        .then(deleteAssociationLinks(id))
                        .then(locationRepository.deleteById(id)));
    }

    public Mono<PaginatedResponse<LocationDetailResponse.LocationSummary>> getContainedLocations(Long locationId, Integer page, Integer size) {
        int safePage = page == null || page < 0 ? 0 : page;
        int safeSize = size == null || size < 1 ? 20 : Math.min(size, 100);

        return locationRepository.findActiveById(locationId)
                .switchIfEmpty(notFound(locationId))
                .then(locationContainmentRepository.findByParentLocationId(locationId)
                        .flatMap(link -> locationRepository.findActiveById(link.getChildLocationId()))
                        .map(this::toLocationSummary)
                        .collectList())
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

    @Transactional
    public Mono<LocationContainmentResponse> addContainedLocation(Long parentLocationId, Long childLocationId) {
        return Mono.zip(
                        locationRepository.findActiveById(parentLocationId).switchIfEmpty(notFound(parentLocationId)),
                        locationRepository.findActiveById(childLocationId).switchIfEmpty(notFound(childLocationId))
                )
                .flatMap(tuple -> locationContainmentService.validateLink(parentLocationId, childLocationId)
                        .then(locationContainmentRepository.save(LocationContainment.builder()
                                .parentLocationId(parentLocationId)
                                .childLocationId(childLocationId)
                                .createdAt(LocalDateTime.now())
                                .updatedAt(LocalDateTime.now())
                                .build()))
                        .map(link -> toContainmentResponse(link, tuple.getT1(), tuple.getT2())));
    }

    @Transactional
    public Mono<Void> removeContainedLocation(Long parentLocationId, Long childLocationId) {
        return locationContainmentRepository.deleteByParentLocationIdAndChildLocationId(parentLocationId, childLocationId);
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

    @Transactional
    public Mono<LocationAssociationResponse> addSeriesAssociation(Long locationId, Long seriesId) {
        return locationRepository.findActiveById(locationId)
                .switchIfEmpty(notFound(locationId))
                .then(seriesRepository.findById(seriesId)
                        .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, "Series not found with id: " + seriesId))))
                .then(locationSeriesRepository.countByLocationIdAndSeriesId(locationId, seriesId))
                .flatMap(count -> {
                    if (count != null && count > 0) {
                        return Mono.error(new ResponseStatusException(HttpStatus.CONFLICT, "Location is already associated with this series"));
                    }
                    LocalDateTime now = LocalDateTime.now();
                    return locationSeriesRepository.save(LocationSeries.builder()
                                    .locationId(locationId)
                                    .seriesId(seriesId)
                                    .createdAt(now)
                                    .updatedAt(now)
                                    .build())
                            .map(saved -> LocationAssociationResponse.builder()
                                    .locationId(locationId)
                                    .seriesId(seriesId)
                                    .createdAt(saved.getCreatedAt())
                                    .build());
                });
    }

    @Transactional
    public Mono<Void> removeSeriesAssociation(Long locationId, Long seriesId) {
        return locationSeriesRepository.deleteByLocationIdAndSeriesId(locationId, seriesId);
    }

    @Transactional
    public Mono<LocationAssociationResponse> addBookAssociation(Long locationId, Long bookId) {
        return locationRepository.findActiveById(locationId)
                .switchIfEmpty(notFound(locationId))
                .then(bookRepository.findById(bookId)
                        .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, "Book not found with id: " + bookId))))
                .then(locationBookRepository.countByLocationIdAndBookId(locationId, bookId))
                .flatMap(count -> {
                    if (count != null && count > 0) {
                        return Mono.error(new ResponseStatusException(HttpStatus.CONFLICT, "Location is already associated with this book"));
                    }
                    LocalDateTime now = LocalDateTime.now();
                    return locationBookRepository.save(LocationBook.builder()
                                    .locationId(locationId)
                                    .bookId(bookId)
                                    .createdAt(now)
                                    .updatedAt(now)
                                    .build())
                            .map(saved -> LocationAssociationResponse.builder()
                                    .locationId(locationId)
                                    .bookId(bookId)
                                    .createdAt(saved.getCreatedAt())
                                    .build());
                });
    }

    @Transactional
    public Mono<Void> removeBookAssociation(Long locationId, Long bookId) {
        return locationBookRepository.deleteByLocationIdAndBookId(locationId, bookId);
    }

    private Flux<Location> selectBaseLocations(Long seriesId, Long bookId, String search) {
        if (seriesId != null) {
            Flux<Location> scoped = locationRepository.findBySeriesId(seriesId);
            if (bookId != null) {
                return scoped.flatMap(location -> locationBookRepository.findByLocationId(location.getId())
                        .map(LocationBook::getBookId)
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
            return locationRepository.searchActive(search);
        }
        return locationRepository.findAllActive();
    }

    private boolean matchesSearch(Location location, String search) {
        String normalizedSearch = search.toLowerCase();
        return (location.getName() != null && location.getName().toLowerCase().contains(normalizedSearch))
                || (location.getDescription() != null && location.getDescription().toLowerCase().contains(normalizedSearch));
    }

    private Mono<Location> saveNewLocation(LocationRequest request) {
        LocalDateTime now = LocalDateTime.now();
        return locationRepository.save(Location.builder()
                .name(request.getName().trim())
                .description(blankToNull(request.getDescription()))
                .type(request.getType())
                .isDeleted(false)
                .createdAt(now)
                .updatedAt(now)
                .build());
    }

    private Mono<Location> updateExistingLocation(Location existing, LocationRequest request) {
        existing.setName(request.getName().trim());
        existing.setDescription(blankToNull(request.getDescription()));
        existing.setType(request.getType());
        existing.setUpdatedAt(LocalDateTime.now());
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

    private Mono<Void> syncAssociations(Long locationId, List<Long> seriesIds, List<Long> bookIds) {
        return replaceSeriesAssociations(locationId, seriesIds)
                .then(replaceBookAssociations(locationId, bookIds));
    }

    private Mono<Void> replaceSeriesAssociations(Long locationId, List<Long> seriesIds) {
        return locationSeriesRepository.findByLocationId(locationId)
                .flatMap(link -> locationSeriesRepository.deleteById(link.getId()))
                .thenMany(Flux.fromIterable(seriesIds)
                        .flatMap(seriesId -> locationSeriesRepository.save(LocationSeries.builder()
                                .locationId(locationId)
                                .seriesId(seriesId)
                                .createdAt(LocalDateTime.now())
                                .updatedAt(LocalDateTime.now())
                                .build())))
                .then();
    }

    /**
     * Links that stay are left untouched, so details stored on them (the role and notes from the
     * book page) survive an edit of the location.
     */
    private Mono<Void> replaceBookAssociations(Long locationId, List<Long> bookIds) {
        return locationBookRepository.findByLocationId(locationId).collectList()
                .flatMap(existing -> Flux.fromIterable(existing)
                        .filter(link -> !bookIds.contains(link.getBookId()))
                        .concatMap(link -> locationBookRepository.deleteById(link.getId()))
                        .then(Mono.just(existing.stream().map(LocationBook::getBookId).toList())))
                .flatMapMany(kept -> Flux.fromIterable(bookIds).filter(bookId -> !kept.contains(bookId)))
                        .concatMap(bookId -> locationBookRepository.save(LocationBook.builder()
                                .locationId(locationId)
                                .bookId(bookId)
                                .createdAt(LocalDateTime.now())
                                .updatedAt(LocalDateTime.now())
                                .build()))
                .then();
    }

    private Mono<Void> deleteContainmentLinks(Long locationId) {
        return locationContainmentRepository.findByParentLocationId(locationId)
                .concatWith(locationContainmentRepository.findByChildLocationId(locationId))
                .flatMap(link -> locationContainmentRepository.deleteById(link.getId()))
                .then();
    }

    private Mono<Void> deleteAssociationLinks(Long locationId) {
        return locationSeriesRepository.findByLocationId(locationId)
                .flatMap(link -> locationSeriesRepository.deleteById(link.getId()))
                .thenMany(locationBookRepository.findByLocationId(locationId)
                        .flatMap(link -> locationBookRepository.deleteById(link.getId())))
                .then();
    }

    private Mono<LocationResponse> toLocationResponse(Location location) {
        return Mono.zip(
                        locationSeriesRepository.findByLocationId(location.getId()).map(LocationSeries::getSeriesId).collectList(),
                        locationBookRepository.findByLocationId(location.getId()).map(LocationBook::getBookId).collectList()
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
        Mono<List<LocationDetailResponse.LocationSummary>> containedLocations = locationContainmentRepository.findByParentLocationId(location.getId())
                .flatMap(link -> locationRepository.findActiveById(link.getChildLocationId()))
                .map(this::toLocationSummary)
                .collectList();

        Mono<List<LocationDetailResponse.LocationSummary>> parentLocations = locationContainmentRepository.findByChildLocationId(location.getId())
                .flatMap(link -> locationRepository.findActiveById(link.getParentLocationId()))
                .map(this::toLocationSummary)
                .collectList();

        Mono<List<LocationDetailResponse.AssociationSummary>> associatedSeries = locationSeriesRepository.findByLocationId(location.getId())
                .flatMap(link -> seriesRepository.findById(link.getSeriesId()))
                .map(series -> LocationDetailResponse.AssociationSummary.builder()
                        .id(series.getId())
                        .title(series.getTitle())
                        .build())
                .collectList();

        Mono<List<LocationDetailResponse.AssociationSummary>> associatedBooks = locationBookRepository.findByLocationId(location.getId())
                .flatMap(link -> bookRepository.findById(link.getBookId()))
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
                        .isDeleted(Boolean.TRUE.equals(location.getIsDeleted()))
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

        private LocationContainmentResponse toContainmentResponse(LocationContainment containment, Location parent, Location child) {
                return LocationContainmentResponse.builder()
                                .id(containment.getId())
                                .parentLocationId(containment.getParentLocationId())
                                .childLocationId(containment.getChildLocationId())
                                .parentLocation(toLocationSummary(parent))
                                .childLocation(toLocationSummary(child))
                                .createdAt(containment.getCreatedAt())
                                .build();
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
