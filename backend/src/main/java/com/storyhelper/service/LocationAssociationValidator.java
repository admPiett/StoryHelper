package com.storyhelper.service;

import com.storyhelper.exception.LocationValidationException;
import com.storyhelper.repository.LocationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;

@Service
@RequiredArgsConstructor
public class LocationAssociationValidator {

    private final LocationRepository locationRepository;

    public Mono<Void> validateNameUniqueness(String name, List<Long> seriesIds, List<Long> bookIds, Long excludeLocationId) {
        String normalizedName = name == null ? null : name.trim();
        if (normalizedName == null || normalizedName.isBlank()) {
            return Mono.error(new LocationValidationException("Location name is required"));
        }

        Flux<Long> seriesConflictCounts = Flux.fromIterable(seriesIds == null ? List.<Long>of() : seriesIds)
                .flatMap(seriesId -> locationRepository.countByNameInSeries(normalizedName, seriesId, excludeLocationId));
        Flux<Long> bookConflictCounts = Flux.fromIterable(bookIds == null ? List.<Long>of() : bookIds)
                .flatMap(bookId -> locationRepository.countByNameInBook(normalizedName, bookId, excludeLocationId));

        Mono<Long> unassociatedConflicts = ((seriesIds == null || seriesIds.isEmpty()) && (bookIds == null || bookIds.isEmpty()))
                ? locationRepository.countByNameUnassociated(normalizedName, excludeLocationId)
                : Mono.just(0L);

        return Flux.concat(seriesConflictCounts, bookConflictCounts, unassociatedConflicts.flux())
                .filter(count -> count != null && count > 0)
                .next()
                .flatMap(conflict -> Mono.error(new LocationValidationException(
                        "Location name already exists in the selected series or book scope"
                )))
                .then();
    }
}
