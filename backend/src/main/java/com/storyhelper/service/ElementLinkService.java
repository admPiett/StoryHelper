package com.storyhelper.service;

import com.storyhelper.dto.ElementLinkDtos.LinkRequest;
import com.storyhelper.dto.ElementLinkDtos.LinkedElement;
import com.storyhelper.model.ElementKind;
import com.storyhelper.model.ElementLinkType;
import com.storyhelper.model.StoryElement;
import com.storyhelper.repository.ElementLinkRepository;
import com.storyhelper.repository.ElementSeriesRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.util.function.Tuples;

import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Links between elements, such as an object and its owner, stored in {@code element_links}. Only
 * the pairs of kinds listed in {@link ElementLinkType} can be linked, each with its own roles. A link
 * is made, changed and read from either end: it's stored in its pair's direction.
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
     * place in its pair's list, then name. 404 if there's no such element.
     */
    public Mono<List<LinkedElement>> linksOf(Long elementId) {
        return placement.findElement(elementId)
                .flatMap(element -> links.findAll(elementId)
                        .map(other -> new LinkedElement(other.id(), other.kind(), other.name(), other.type(), other.role(), other.notes()))
                        .collectSortedList(Comparator.comparing((LinkedElement link) -> link.kind().ordinal())
                                .thenComparing(link -> roleRank(element.kind(), link))
                                .thenComparing(LinkedElement::name, String.CASE_INSENSITIVE_ORDER)));
    }

    /**
     * Links two elements, or changes the role and notes of their link. 404 for a missing element;
     * 400 for kinds that can't be linked, an element linked to itself, a role the pair doesn't have,
     * or two elements that each have exactly one series and don't share it.
     */
    @Transactional
    public Mono<List<LinkedElement>> save(Long elementId, Long otherId, LinkRequest request) {
        if (elementId.equals(otherId)) {
            return Mono.error(badRequest("An element can't be linked to itself"));
        }
        // Lock both, in id order, so a link can't be made while the other end moves series.
        Long first = Math.min(elementId, otherId);
        Long second = Math.max(elementId, otherId);
        return placement.lockElement(first)
                .flatMap(a -> placement.lockElement(second).map(b -> Tuples.of(a, b)))
                .flatMap(locked -> {
                    boolean elementFirst = locked.getT1().id().equals(elementId);
                    StoryElement element = elementFirst ? locked.getT1() : locked.getT2();
                    StoryElement other = elementFirst ? locked.getT2() : locked.getT1();
                    ElementLinkType type = ElementLinkType.between(element.kind(), other.kind())
                            .orElseThrow(() -> badRequest(element.kind().label() + "s can't be linked to " + other.kind().noun() + "s"));
                    return Mono.defer(() -> {
                        Details details = details(type, request == null ? null : request.role(), request == null ? null : request.notes());
                        boolean forward = element.kind() == type.source();
                        Long sourceId = forward ? element.id() : other.id();
                        Long targetId = forward ? other.id() : element.id();
                        return sameSeries(element, other)
                                .then(links.save(sourceId, targetId, details.role(), details.notes()));
                    });
                })
                .then(linksOf(elementId));
    }

    /** Unlinks two elements. 404 for a missing element, or if they aren't linked. */
    @Transactional
    public Mono<List<LinkedElement>> remove(Long elementId, Long otherId) {
        return placement.findElement(elementId)
                .then(placement.findElement(otherId))
                .then(links.deleteBetween(elementId, otherId))
                .flatMap(deleted -> deleted == 0
                        ? Mono.<List<LinkedElement>>error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Those aren't linked"))
                        : linksOf(elementId));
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
