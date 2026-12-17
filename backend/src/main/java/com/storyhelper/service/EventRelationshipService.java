package com.storyhelper.service;

import com.storyhelper.dto.EventDetailResponse.EventSummary;
import com.storyhelper.dto.EventDetailResponse.RelationshipDetail;
import com.storyhelper.dto.EventRelationshipRequest;
import com.storyhelper.model.Event;
import com.storyhelper.model.EventRelationKind;
import com.storyhelper.model.EventRelationship;
import com.storyhelper.repository.EventRelationshipRepository;
import com.storyhelper.repository.EventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Relationships between events. Each is stored once in its forward direction. Causes and Part of
 * may not form loops; Before/After and At the same time as must agree with each other and with the
 * events' dates (see {@link Timeline}).
 */
@Service
@RequiredArgsConstructor
public class EventRelationshipService {

    private final EventRepository eventRepository;
    private final EventRelationshipRepository relationshipRepository;

    /** "eventId {kind} targetEventId", e.g. CAUSED_BY means the target causes this event. */
    @Transactional
    public Mono<EventRelationship> addRelationship(Long eventId, EventRelationshipRequest request) {
        EventRelationKind kind = request.getKind();
        Long targetId = request.getTargetEventId();
        if (eventId.equals(targetId)) {
            return Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, "An event can't be related to itself"));
        }

        return Mono.zip(findActiveOrNotFound(eventId), findActiveOrNotFound(targetId))
                .flatMap(events -> {
                    // Store in the forward direction; symmetric links go from the lower id to the higher.
                    Long source;
                    Long target;
                    if (kind.isSymmetric()) {
                        source = Math.min(eventId, targetId);
                        target = Math.max(eventId, targetId);
                    } else if (kind.isReversed()) {
                        source = targetId;
                        target = eventId;
                    } else {
                        source = eventId;
                        target = targetId;
                    }
                    String type = kind.getStoredType();
                    EventRelationship relationship = EventRelationship.builder()
                            .sourceEventId(source)
                            .targetEventId(target)
                            .relationshipType(type)
                            .createdAt(LocalDateTime.now())
                            .build();

                    return relationshipRepository.countExisting(source, target, type)
                            .flatMap(count -> count > 0
                                    ? Mono.error(new ResponseStatusException(HttpStatus.CONFLICT,
                                            "\"" + events.getT1().getName() + "\" is already " + kind.getLabel().toLowerCase()
                                                    + " \"" + events.getT2().getName() + "\""))
                                    : Mono.just(false))
                            .then(kind.isAcyclic() ? wouldCreateLoop(source, target, type) : Mono.just(false))
                            .flatMap(loop -> loop
                                    ? Mono.<Void>error(new ResponseStatusException(HttpStatus.BAD_REQUEST,
                                            "That would create a loop of \"" + forwardLabel(type) + "\" relationships"))
                                    : Mono.<Void>empty())
                            .then(kind.isTimeline() ? requireConsistentTimeline(null, relationship) : Mono.empty())
                            .then(Mono.defer(() -> relationshipRepository.save(relationship)));
                });
    }

    /**
     * The timeline of every active event, optionally with one event's new dates or one new
     * relationship in place, to check a change before it is saved.
     */
    public Mono<Timeline> loadTimeline(Event changedEvent, EventRelationship addedRelationship) {
        return Mono.zip(eventRepository.findAllActive().collectList(), relationshipRepository.findTimelineLinks().collectList())
                .map(loaded -> {
                    List<Timeline.Entry> entries = new ArrayList<>();
                    for (Event event : loaded.getT1()) {
                        Event current = changedEvent != null && event.getId().equals(changedEvent.getId()) ? changedEvent : event;
                        entries.add(new Timeline.Entry(current.getId(), current.getName(), current.getStartDay(), current.getEndDay()));
                    }
                    List<EventRelationship> links = new ArrayList<>(loaded.getT2());
                    if (addedRelationship != null) {
                        links.add(addedRelationship);
                    }
                    return Timeline.of(entries, links);
                });
    }

    /** Fails with 400 if the change would leave the timeline contradicting itself. */
    public Mono<Void> requireConsistentTimeline(Event changedEvent, EventRelationship addedRelationship) {
        return loadTimeline(changedEvent, addedRelationship)
                .flatMap(timeline -> timeline.conflict()
                        .<Mono<Void>>map(message -> Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, message)))
                        .orElse(Mono.empty()));
    }

    @Transactional
    public Mono<Void> removeRelationship(Long relationshipId) {
        return relationshipRepository.findById(relationshipId)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Relationship not found with id: " + relationshipId)))
                .flatMap(relationship -> relationshipRepository.deleteById(relationshipId));
    }

    /** The event's relationships as seen from it, grouped by kind and then in timeline order. */
    public Mono<List<RelationshipDetail>> getRelationships(Long eventId) {
        return relationshipRepository.findByEventId(eventId).collectList()
                .flatMap(relationships -> {
                    if (relationships.isEmpty()) {
                        return Mono.just(List.<RelationshipDetail>of());
                    }
                    Set<Long> otherIds = relationships.stream()
                            .map(r -> r.getSourceEventId().equals(eventId) ? r.getTargetEventId() : r.getSourceEventId())
                            .collect(Collectors.toCollection(HashSet::new));
                    return eventRepository.findAllById(otherIds)
                            .filter(event -> !Boolean.TRUE.equals(event.getIsDeleted()))
                            .collectMap(Event::getId, Function.identity())
                            .map(others -> toDetails(eventId, relationships, others));
                });
    }

    private List<RelationshipDetail> toDetails(Long eventId, List<EventRelationship> relationships, Map<Long, Event> others) {
        return relationships.stream()
                .map(r -> {
                    boolean viewerIsSource = r.getSourceEventId().equals(eventId);
                    Event other = others.get(viewerIsSource ? r.getTargetEventId() : r.getSourceEventId());
                    if (other == null) {
                        return null;
                    }
                    EventRelationKind kind = EventRelationKind.forViewer(r.getRelationshipType(), viewerIsSource);
                    return RelationshipDetail.builder()
                            .relationshipId(r.getId())
                            .kind(kind)
                            .label(kind.getLabel())
                            .relatedEvent(EventSummary.builder()
                                    .id(other.getId())
                                    .name(other.getName())
                                    .startDay(other.getStartDay())
                                    .endDay(other.getEndDay())
                                    .timelineSeriesId(other.getTimelineSeriesId())
                                    .type(other.getType())
                                    .build())
                            .build();
                })
                .filter(java.util.Objects::nonNull)
                .sorted(Comparator.comparing((RelationshipDetail d) -> d.getKind().ordinal())
                        .thenComparing(d -> d.getRelatedEvent().getStartDay(), Comparator.nullsLast(Integer::compareTo))
                        .thenComparing(d -> d.getRelatedEvent().getId()))
                .toList();
    }

    /** Adding source→target closes a loop if target already reaches source along the same type. */
    private Mono<Boolean> wouldCreateLoop(Long source, Long target, String type) {
        return reaches(target, source, type, new HashSet<>());
    }

    private Mono<Boolean> reaches(Long from, Long goal, String type, Set<Long> visited) {
        if (from.equals(goal)) {
            return Mono.just(true);
        }
        if (!visited.add(from)) {
            return Mono.just(false);
        }
        return relationshipRepository.findTargetIds(from, type).collectList()
                .flatMap(next -> Flux.fromIterable(next)
                        .concatMap(id -> reaches(id, goal, type, visited))
                        .any(Boolean::booleanValue));
    }

    private Mono<Event> findActiveOrNotFound(Long id) {
        return eventRepository.findActiveById(id)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found with id: " + id)));
    }

    private static String forwardLabel(String storedType) {
        return EventRelationKind.forViewer(storedType, true).getLabel();
    }
}
