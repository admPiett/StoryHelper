package com.storyhelper.service;

import com.storyhelper.dto.ElementLinkDtos.LinkRequest;
import com.storyhelper.dto.ElementLinkDtos.LinkedElement;
import com.storyhelper.dto.ElementLinkDtos.NewLinkRequest;
import com.storyhelper.dto.PeriodDtos.Period;
import com.storyhelper.model.ElementKind;
import com.storyhelper.model.ElementLinkType;
import com.storyhelper.model.StoryElement;
import com.storyhelper.repository.ElementLinkRepository;
import com.storyhelper.repository.ElementSeriesRepository;
import com.storyhelper.repository.RelationshipPeriodRepository;
import com.storyhelper.repository.RelationshipPeriodRepository.Owner;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.util.function.Tuple2;
import reactor.util.function.Tuples;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Links between elements, such as an object and its owner, stored in {@code element_links}. Only
 * the pairs of kinds listed in {@link ElementLinkType} can be linked, each with its own roles. A link
 * is made, changed and read from either end: it's stored in its pair's direction. Two elements can be
 * linked more than once, each link with its own period ({@link PeriodService}).
 * <p>
 * For a pair whose ends are the same kind, roles are given and returned as seen from the element in
 * the path: a link given a reversed role such as PARENT_OF is stored from the other end as PART_OF,
 * and changing it between the two swaps its stored ends. Links with the pair's acyclic role can't
 * form a loop.
 */
@Service
@RequiredArgsConstructor
public class ElementLinkService {

    private static final int NOTES_MAX = 5000;

    /** A link's role and notes, checked. */
    public record Details(String role, String notes) {
    }

    private final ElementLinkRepository links;
    private final ElementSeriesRepository seriesLinks;
    private final ElementPlacementService placement;
    private final RelationshipPeriodRepository periods;
    private final PeriodService periodService;

    /**
     * Checks a requested role and notes against the link type. A missing role gets the type's
     * default. Throws 400 (call inside Mono.defer).
     */
    public static Details details(ElementLinkType type, String role, String notes) {
        String checkedRole = role == null || role.isBlank() ? type.defaultRole() : role;
        if (!type.roles().contains(checkedRole)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    type.label() + " link role must be one of: " + String.join(", ", type.roles()));
        }
        String checkedNotes = notes == null || notes.isBlank() ? null : notes.trim();
        if (checkedNotes != null && checkedNotes.length() > NOTES_MAX) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Notes must be at most " + NOTES_MAX + " characters");
        }
        return new Details(checkedRole, checkedNotes);
    }

    // --- Any element's links ---

    /**
     * Every link the element has, from either end: by the other element's kind, then the role's
     * place in its pair's list, then name, then (for an element linked more than once) when each
     * link starts. 404 if there's no such element.
     */
    public Mono<List<LinkedElement>> linksOf(Long elementId) {
        return placement.findElement(elementId)
                .flatMap(element -> links.findAll(elementId).collectList()
                        .flatMap(others -> {
                            Set<Long> elementIds = new HashSet<>();
                            elementIds.add(elementId);
                            others.forEach(other -> elementIds.add(other.id()));
                            return periods.findByOwners(Owner.ELEMENT_LINK, others.stream().map(ElementLinkRepository.Other::linkId).toList())
                                    .zipWith(seriesLinks.findSeriesIds(elementIds))
                                    .map(found -> {
                                        List<Long> own = found.getT2().getOrDefault(elementId, List.of());
                                        List<LinkedElement> result = new ArrayList<>();
                                        for (ElementLinkRepository.Other other : others) {
                                            List<Long> shared = new ArrayList<>(found.getT2().getOrDefault(other.id(), List.of()));
                                            shared.retainAll(own);
                                            RelationshipPeriodRepository.Stored stored = found.getT1().get(other.linkId());
                                            Period period = stored == null ? null : periodService.toResponse(stored);
                                            result.add(new LinkedElement(other.linkId(), other.id(), other.kind(), other.name(),
                                                    other.type(), roleSeenFrom(element.kind(), other), other.notes(), period,
                                                    shared.stream().sorted().toList()));
                                        }
                                        result.sort(Comparator.comparing((LinkedElement link) -> link.kind().ordinal())
                                                .thenComparing(link -> roleRank(element.kind(), link))
                                                .thenComparing(LinkedElement::name, String.CASE_INSENSITIVE_ORDER)
                                                .thenComparing(LinkedElement::id)
                                                .thenComparing(ElementLinkService::startDay, Comparator.nullsFirst(Comparator.naturalOrder()))
                                                .thenComparing(LinkedElement::linkId));
                                        return result;
                                    });
                        }));
    }

    /**
     * Links the element to another, with a role, notes and a period. 404 for a missing element; 400 for
     * kinds that can't be linked, an element linked to itself, a role the pair doesn't have, two
     * elements that each have exactly one series and don't share it, a loop of PART_OF links, or a
     * period that doesn't check out. Returns the element's links.
     */
    @Transactional
    public Mono<List<LinkedElement>> create(Long elementId, NewLinkRequest request) {
        if (request == null || request.otherId() == null) {
            return Mono.error(badRequest("Choose what to link to"));
        }
        Long otherId = request.otherId();
        if (elementId.equals(otherId)) {
            return Mono.error(badRequest("An element can't be linked to itself"));
        }
        return lockBoth(elementId, otherId)
                .flatMap(locked -> {
                    StoryElement element = locked.getT1();
                    StoryElement other = locked.getT2();
                    ElementLinkType type = typeBetween(element, other);
                    return Mono.defer(() -> {
                        Details details = details(type, request.role(), request.notes());
                        boolean forward = type.sameKind() ? !type.storedFromOther(details.role()) : element.kind() == type.source();
                        StoryElement source = forward ? element : other;
                        StoryElement target = forward ? other : element;
                        String storedRole = type.storedRole(details.role());
                        return sameSeries(element, other)
                                .then(noLoop(type, storedRole, source, target, null))
                                .then(periodService.check(request.period(), element, other))
                                .flatMap(period -> links.insert(source.id(), target.id(), storedRole, details.notes())
                                        .flatMap(linkId -> periods.replace(Owner.ELEMENT_LINK, linkId, period)));
                    });
                })
                .then(Mono.defer(() -> linksOf(elementId)));
    }

    /**
     * Changes a link's role, notes and period; a missing period makes it always true. For a same-kind
     * pair the role is as seen from the element, and a change of direction swaps the stored ends. 404
     * if the link doesn't exist or isn't one of the element's; 400 for a loop of PART_OF links.
     * Returns the element's links.
     */
    @Transactional
    public Mono<List<LinkedElement>> update(Long elementId, Long linkId, LinkRequest request) {
        LinkRequest changes = request == null ? new LinkRequest(null, null, null) : request;
        return findLink(elementId, linkId)
                .flatMap(link -> lockBoth(link.sourceId(), link.targetId())
                        .flatMap(locked -> {
                            ElementLinkType type = typeBetween(locked.getT1(), locked.getT2());
                            return Mono.defer(() -> {
                                Details details = details(type, changes.role(), changes.notes());
                                // The element in the path, and the other end, as the link is stored now.
                                boolean elementIsSource = link.sourceId().equals(elementId);
                                StoryElement element = elementIsSource ? locked.getT1() : locked.getT2();
                                StoryElement other = elementIsSource ? locked.getT2() : locked.getT1();
                                boolean swap = type.sameKind() && type.storedFromOther(details.role()) == elementIsSource;
                                boolean forward = type.sameKind() ? !type.storedFromOther(details.role()) : elementIsSource;
                                StoryElement source = forward ? element : other;
                                StoryElement target = forward ? other : element;
                                String storedRole = type.storedRole(details.role());
                                return noLoop(type, storedRole, source, target, linkId)
                                        .then(periodService.check(changes.period(), locked.getT1(), locked.getT2()))
                                        .flatMap(period -> (swap ? links.swapEnds(linkId) : Mono.<Void>empty())
                                                .then(links.update(linkId, storedRole, details.notes()))
                                                .then(periods.replace(Owner.ELEMENT_LINK, linkId, period)));
                            });
                        }))
                .then(Mono.defer(() -> linksOf(elementId)));
    }

    /** The role as the element sees it: for a same-kind pair, read from the target's end when it's the target. */
    private static String roleSeenFrom(ElementKind kind, ElementLinkRepository.Other other) {
        return ElementLinkType.between(kind, other.kind())
                .filter(type -> type.sameKind() && !other.fromSource())
                .map(type -> type.roleFromTarget(other.role()))
                .orElse(other.role());
    }

    /**
     * A link with the pair's acyclic role from source to target can't close a loop: the target mustn't
     * already be, through a chain of such links, under the source (400). One link can be left out of
     * the chain: the one being changed.
     */
    private Mono<Void> noLoop(ElementLinkType type, String storedRole, StoryElement source, StoryElement target, Long excludeLinkId) {
        if (type.acyclicRole().filter(storedRole::equals).isEmpty()) {
            return Mono.empty();
        }
        Set<Long> seen = new HashSet<>(List.of(target.id()));
        return reaches(type, storedRole, Set.of(target.id()), seen, source.id(), excludeLinkId)
                .flatMap(loops -> loops
                        ? Mono.error(badRequest("\"" + source.name() + "\" can't be part of \"" + target.name()
                                + "\": \"" + target.name() + "\" is already part of \"" + source.name() + "\""))
                        : Mono.empty());
    }

    /** Whether the goal can be reached from the frontier by following links with the role, one step at a time. */
    private Mono<Boolean> reaches(ElementLinkType type, String role, Set<Long> frontier, Set<Long> seen, Long goal, Long excludeLinkId) {
        if (frontier.isEmpty()) {
            return Mono.just(false);
        }
        return links.findTargetIdsWithRole(type, frontier, role, excludeLinkId).collectList().flatMap(next -> {
            if (next.contains(goal)) {
                return Mono.just(true);
            }
            Set<Long> fresh = new HashSet<>(next);
            fresh.removeAll(seen);
            seen.addAll(fresh);
            return reaches(type, role, fresh, seen, goal, excludeLinkId);
        });
    }

    /** Removes one link. 404 if it doesn't exist or isn't one of the element's. Returns the element's links. */
    @Transactional
    public Mono<List<LinkedElement>> remove(Long elementId, Long linkId) {
        return findLink(elementId, linkId)
                .flatMap(link -> links.deleteById(linkId))
                .then(Mono.defer(() -> linksOf(elementId)));
    }

    private Mono<ElementLinkRepository.Link> findLink(Long elementId, Long linkId) {
        return placement.findElement(elementId)
                .then(links.findById(linkId))
                .filter(link -> link.sourceId().equals(elementId) || link.targetId().equals(elementId))
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Link not found with id: " + linkId)));
    }

    /** Locks two elements in id order, so a link can't be made while one of them moves series, and returns them in the order given. */
    private Mono<Tuple2<StoryElement, StoryElement>> lockBoth(Long a, Long b) {
        Long first = Math.min(a, b);
        Long second = Math.max(a, b);
        return placement.lockElement(first)
                .flatMap(x -> placement.lockElement(second).map(y -> x.id().equals(a) ? Tuples.of(x, y) : Tuples.of(y, x)));
    }

    private static ElementLinkType typeBetween(StoryElement element, StoryElement other) {
        return ElementLinkType.between(element.kind(), other.kind())
                .orElseThrow(() -> badRequest(element.kind().label() + "s can't be linked to " + other.kind().noun() + "s"));
    }

    private static Integer startDay(LinkedElement link) {
        return link.period() == null || link.period().start() == null ? null : link.period().start().resolvedDay();
    }

    /** Whether the element has links to elements of the kind, e.g. an object to characters. */
    public Mono<Boolean> hasLinksTo(Long elementId, ElementKind kind) {
        return links.countWithKind(elementId, kind).map(count -> count > 0);
    }

    // --- One type of link, for the kinds' own pages ---

    /** The source's links of one type, by target id. */
    public Flux<ElementLinkRepository.Row> targets(ElementLinkType type, Long sourceId) {
        return links.findTargets(type, sourceId);
    }

    /** The targets of many sources at once, keyed by source id. */
    public Mono<Map<Long, List<Long>>> targetIds(ElementLinkType type, Collection<Long> sourceIds) {
        return links.findTargetIds(type, sourceIds);
    }

    /** How many targets each of many sources has. */
    public Mono<Map<Long, Integer>> countTargets(ElementLinkType type, Collection<Long> sourceIds) {
        return links.countBySources(type, sourceIds);
    }

    /** (source id, target id) pairs with the role across many sources, e.g. every object's owners. */
    public Flux<Map.Entry<Long, Long>> withRole(ElementLinkType type, Collection<Long> sourceIds, String role) {
        return links.findBySourcesAndRole(type, sourceIds, role);
    }

    /** Two elements that each have exactly one series must share it, as an object and its owner do. */
    private Mono<Void> sameSeries(StoryElement element, StoryElement other) {
        if (!element.kind().singleSeries() || !other.kind().singleSeries()) {
            return Mono.empty();
        }
        return seriesLinks.findSeriesIds(element.id()).collectList()
                .zipWith(seriesLinks.findSeriesIds(other.id()).collectList())
                .flatMap(series -> Collections.disjoint(series.getT1(), series.getT2())
                        ? Mono.error(badRequest("\"" + other.name() + "\" belongs to a different series"))
                        : Mono.empty());
    }

    private static int roleRank(ElementKind kind, LinkedElement link) {
        return ElementLinkType.between(kind, link.kind())
                .map(type -> type.roles().indexOf(link.role()))
                .filter(rank -> rank >= 0)
                .orElse(Integer.MAX_VALUE);
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
