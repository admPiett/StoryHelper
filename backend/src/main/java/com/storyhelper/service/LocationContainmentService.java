package com.storyhelper.service;

import com.storyhelper.exception.LocationCycleException;
import com.storyhelper.exception.LocationValidationException;
import com.storyhelper.repository.LocationContainmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.HashSet;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class LocationContainmentService {

    private final LocationContainmentRepository locationContainmentRepository;

    public Mono<Void> validateLink(Long parentLocationId, Long childLocationId) {
        if (parentLocationId == null || childLocationId == null) {
            return Mono.error(new LocationValidationException("Both parent and child locations are required"));
        }
        if (parentLocationId.equals(childLocationId)) {
            return Mono.error(new LocationValidationException("A location cannot be contained within itself"));
        }
        return locationContainmentRepository.countByParentLocationIdAndChildLocationId(parentLocationId, childLocationId)
                .flatMap(count -> {
                    if (count != null && count > 0) {
                        return Mono.error(new LocationValidationException("Containment relationship already exists"));
                    }
                    return Mono.empty();
                })
                .then(validateNoCycle(parentLocationId, childLocationId));
    }

    public Mono<Boolean> wouldCreateCycle(Long parentLocationId, Long childLocationId) {
        if (parentLocationId == null || childLocationId == null) {
            return Mono.just(false);
        }
        if (parentLocationId.equals(childLocationId)) {
            return Mono.just(true);
        }
        return hasDescendant(childLocationId, parentLocationId, new HashSet<>());
    }

    public Mono<Void> validateNoCycle(Long parentLocationId, Long childLocationId) {
        return wouldCreateCycle(parentLocationId, childLocationId)
                .flatMap(wouldCreateCycle -> {
                    if (Boolean.TRUE.equals(wouldCreateCycle)) {
                        return Mono.error(new LocationCycleException("Adding this relationship would create a containment cycle"));
                    }
                    return Mono.empty();
                });
    }

    private Mono<Boolean> hasDescendant(Long currentLocationId, Long targetLocationId, Set<Long> visited) {
        if (!visited.add(currentLocationId)) {
            return Mono.just(false);
        }
        return locationContainmentRepository.findByParentLocationId(currentLocationId)
                .map(link -> link.getChildLocationId())
                .collectList()
                .flatMap(children -> {
                    if (children.contains(targetLocationId)) {
                        return Mono.just(true);
                    }
                    return Flux.fromIterable(children)
                            .concatMap(childId -> hasDescendant(childId, targetLocationId, visited))
                            .filter(Boolean::booleanValue)
                            .next()
                            .defaultIfEmpty(false);
                });
    }
}
