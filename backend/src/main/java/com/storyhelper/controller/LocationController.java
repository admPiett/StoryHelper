package com.storyhelper.controller;

import com.storyhelper.dto.ContainmentRequest;
import com.storyhelper.dto.LocationAssociationResponse;
import com.storyhelper.dto.LocationContainmentResponse;
import com.storyhelper.dto.LocationCycleCheckResponse;
import com.storyhelper.dto.LocationDetailResponse;
import com.storyhelper.dto.LocationRequest;
import com.storyhelper.dto.LocationResponse;
import com.storyhelper.dto.PaginatedResponse;
import com.storyhelper.service.LocationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/locations")
@RequiredArgsConstructor
@CrossOrigin(origins = "http://localhost:5173")
public class LocationController {

    private final LocationService locationService;

    @GetMapping
    public Mono<PaginatedResponse<LocationResponse>> getLocations(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) Long seriesId,
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String search) {
        return locationService.getLocations(page, size, seriesId, bookId, type, search);
    }

    @GetMapping("/{id}")
    public Mono<LocationDetailResponse> getLocationById(@PathVariable Long id) {
        return locationService.getLocationDetail(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<LocationDetailResponse> createLocation(@Valid @RequestBody LocationRequest request) {
        return locationService.createLocation(request);
    }

    @PutMapping("/{id}")
    public Mono<LocationDetailResponse> updateLocation(@PathVariable Long id, @Valid @RequestBody LocationRequest request) {
        return locationService.updateLocation(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> deleteLocation(@PathVariable Long id) {
        return locationService.deleteLocation(id);
    }

    @GetMapping("/{id}/contained")
    public Mono<PaginatedResponse<LocationDetailResponse.LocationSummary>> getContainedLocations(
            @PathVariable Long id,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return locationService.getContainedLocations(id, page, size);
    }

    @PostMapping("/{id}/contained/{childId}")
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<LocationContainmentResponse> addContainedLocation(@PathVariable Long id, @PathVariable Long childId,
                                                                  @RequestBody(required = false) ContainmentRequest request) {
        return locationService.addContainedLocation(id, childId, request);
    }

    @PutMapping("/containment/{containmentId}")
    public Mono<LocationContainmentResponse> updateContainment(@PathVariable Long containmentId,
                                                               @RequestBody(required = false) ContainmentRequest request) {
        return locationService.updateContainment(containmentId, request);
    }

    @DeleteMapping("/containment/{containmentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> removeContainment(@PathVariable Long containmentId) {
        return locationService.removeContainment(containmentId);
    }

    @DeleteMapping("/{id}/contained/{childId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> removeContainedLocation(@PathVariable Long id, @PathVariable Long childId) {
        return locationService.removeContainedLocation(id, childId);
    }

    @GetMapping("/{id}/would-create-cycle")
    public Mono<LocationCycleCheckResponse> wouldCreateCycle(
            @PathVariable Long id,
            @RequestParam Long childId) {
        return locationService.wouldCreateCycle(id, childId);
    }

    @PostMapping("/{id}/series/{seriesId}")
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<LocationAssociationResponse> addSeriesAssociation(@PathVariable Long id, @PathVariable Long seriesId) {
        return locationService.addSeriesAssociation(id, seriesId);
    }

    @DeleteMapping("/{id}/series/{seriesId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> removeSeriesAssociation(@PathVariable Long id, @PathVariable Long seriesId) {
        return locationService.removeSeriesAssociation(id, seriesId);
    }

    @PostMapping("/{id}/books/{bookId}")
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<LocationAssociationResponse> addBookAssociation(@PathVariable Long id, @PathVariable Long bookId) {
        return locationService.addBookAssociation(id, bookId);
    }

    @DeleteMapping("/{id}/books/{bookId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> removeBookAssociation(@PathVariable Long id, @PathVariable Long bookId) {
        return locationService.removeBookAssociation(id, bookId);
    }
}
