package com.storyhelper.controller;

import com.storyhelper.dto.ElementLinkDtos.LinkRequest;
import com.storyhelper.dto.ElementLinkDtos.LinkedElement;
import com.storyhelper.dto.ElementSummary;
import com.storyhelper.dto.MentionReference;
import com.storyhelper.dto.PaginatedResponse;
import com.storyhelper.service.ElementLinkService;
import com.storyhelper.service.ElementPlacementService;
import com.storyhelper.service.ElementService;
import com.storyhelper.service.MentionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Elements of every kind: listing them for pickers, their links to each other, and where they're
 * mentioned. Each kind's own endpoints have its own fields.
 */
@RestController
@RequestMapping("/api/elements")
@RequiredArgsConstructor
public class ElementController {

    private static final LinkRequest NO_DETAILS = new LinkRequest(null, null);

    private final ElementService elementService;
    private final ElementLinkService linkService;
    private final ElementPlacementService placement;
    private final MentionService mentionService;

    /**
     * Elements by name, as { id, kind, name, type, seriesIds }. Every filter is optional and they
     * combine: kind (repeat it, or separate with commas, for several), seriesId, bookId, chapterId,
     * and search for part of the name.
     */
    @GetMapping
    public Mono<PaginatedResponse<ElementSummary>> getElements(
            @RequestParam(required = false) List<String> kind,
            @RequestParam(required = false) Long seriesId,
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) Long chapterId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return elementService.list(kind, seriesId, bookId, chapterId, search, page, size);
    }

    /** The element's links, from either end, as { id, kind, name, type, role, notes } of the other element. */
    @GetMapping("/{id}/links")
    public Mono<List<LinkedElement>> getLinks(@PathVariable Long id) {
        return linkService.linksOf(id);
    }

    /** Links two elements, or changes their link's role and notes: { "role", "notes" }. Returns the element's links. */
    @PutMapping("/{id}/links/{otherId}")
    public Mono<List<LinkedElement>> saveLink(@PathVariable Long id, @PathVariable Long otherId,
                                              @RequestBody(required = false) LinkRequest request) {
        return linkService.save(id, otherId, request == null ? NO_DETAILS : request);
    }

    /** Unlinks two elements. Returns the element's links. */
    @DeleteMapping("/{id}/links/{otherId}")
    public Mono<List<LinkedElement>> removeLink(@PathVariable Long id, @PathVariable Long otherId) {
        return linkService.remove(id, otherId);
    }

    /** The descriptions that mention the element. */
    @GetMapping("/{id}/references")
    public Mono<List<MentionReference>> getReferences(@PathVariable Long id) {
        return placement.findElement(id).then(mentionService.references(id));
    }
}
