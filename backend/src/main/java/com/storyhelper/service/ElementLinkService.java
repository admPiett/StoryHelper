package com.storyhelper.service;

import com.storyhelper.model.ElementLinkType;
import com.storyhelper.repository.ElementLinkRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Links between elements, such as an object and its owner, stored in {@code element_links}. Only
 * the pairs of kinds listed in {@link ElementLinkType} can be linked, each with its own roles.
 */
@Service
@RequiredArgsConstructor
public class ElementLinkService {

    private static final int NOTES_MAX = 5000;

    /** A link's role and notes, checked. */
    public record Details(String role, String notes) {
    }

    private final ElementLinkRepository links;

    /**
     * Checks a requested role and notes against the link type. A missing role gets the type's
     * default. Throws 400 (call inside Mono.defer).
     */
    public static Details details(ElementLinkType type, String role, String notes) {
        String checkedRole = role == null || role.isBlank() ? type.defaultRole() : role;
        if (!type.roles().contains(checkedRole)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    type.target().label() + " role must be one of: " + String.join(", ", type.roles()));
        }
        String checkedNotes = notes == null || notes.isBlank() ? null : notes.trim();
        if (checkedNotes != null && checkedNotes.length() > NOTES_MAX) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Notes must be at most " + NOTES_MAX + " characters");
        }
        return new Details(checkedRole, checkedNotes);
    }

    /** Links with the type's default role and no notes, as the event form makes them. */
    public static Map<Long, Details> plain(ElementLinkType type, Collection<Long> targetIds) {
        Map<Long, Details> plain = new LinkedHashMap<>();
        targetIds.forEach(id -> plain.put(id, new Details(type.defaultRole(), null)));
        return plain;
    }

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

    /**
     * Replaces the source's links of one type: targets not listed are unlinked, and the listed ones
     * are saved with their role and notes. The targets must be elements of the type's target kind:
     * callers check that first, with their own messages.
     */
    public Mono<Void> replace(ElementLinkType type, Long sourceId, Map<Long, Details> targets) {
        return links.findTargets(type, sourceId)
                .map(ElementLinkRepository.Row::id)
                .filter(id -> !targets.containsKey(id))
                .concatMap(id -> links.delete(sourceId, id))
                .then(Flux.fromIterable(targets.entrySet())
                        .concatMap(entry -> links.save(sourceId, entry.getKey(), entry.getValue().role(), entry.getValue().notes()))
                        .then());
    }
}
