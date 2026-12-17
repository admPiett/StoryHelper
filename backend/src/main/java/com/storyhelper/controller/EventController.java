package com.storyhelper.controller;

import com.storyhelper.dto.EventDetailResponse;
import com.storyhelper.dto.EventRelationshipRequest;
import com.storyhelper.dto.EventRequest;
import com.storyhelper.dto.EventResponse;
import com.storyhelper.dto.PaginatedResponse;
import com.storyhelper.repository.EventQueryRepository;
import com.storyhelper.service.EventRelationshipService;
import com.storyhelper.service.EventService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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
@RequestMapping("/api/events")
@RequiredArgsConstructor
public class EventController {

    private final EventService eventService;
    private final EventRelationshipService eventRelationshipService;

    /** Active events in timeline order; every filter is optional and they combine. */
    @GetMapping
    public Mono<PaginatedResponse<EventResponse>> getEvents(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) Long seriesId,
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) Long chapterId,
            @RequestParam(required = false) Long characterId,
            @RequestParam(required = false) Long locationId,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String search) {
        return eventService.getEvents(page, size,
                new EventQueryRepository.Filter(seriesId, bookId, chapterId, characterId, locationId, type, search));
    }

    @GetMapping("/{id}")
    public Mono<EventDetailResponse> getEvent(@PathVariable Long id) {
        return eventService.getEventDetail(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<EventDetailResponse> createEvent(@Valid @RequestBody EventRequest request) {
        return eventService.createEvent(request);
    }

    @PutMapping("/{id}")
    public Mono<EventDetailResponse> updateEvent(@PathVariable Long id, @Valid @RequestBody EventRequest request) {
        return eventService.updateEvent(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> deleteEvent(@PathVariable Long id) {
        return eventService.deleteEvent(id);
    }

    /** Relate this event to another; returns this event's updated detail. */
    @PostMapping("/{id}/relationships")
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<EventDetailResponse> addRelationship(@PathVariable Long id,
                                                     @Valid @RequestBody EventRelationshipRequest request) {
        return eventRelationshipService.addRelationship(id, request)
                .then(eventService.getEventDetail(id));
    }

    @DeleteMapping("/relationships/{relationshipId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> removeRelationship(@PathVariable Long relationshipId) {
        return eventRelationshipService.removeRelationship(relationshipId);
    }
}
