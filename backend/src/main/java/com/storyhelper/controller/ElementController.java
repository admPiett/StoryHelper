package com.storyhelper.controller;

import com.storyhelper.dto.ElementLinkDtos.LinkRequest;
import com.storyhelper.dto.ElementLinkDtos.LinkedElement;
import com.storyhelper.dto.ElementLinkDtos.NewLinkRequest;
import com.storyhelper.dto.ElementLookup;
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
import org.springframework.web.bind.annotation.PostMapping;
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

    private static final LinkRequest NO_DETAILS = new LinkRequest(null, null, null);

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

    /**
     * The element's links, from either end: { linkId, id, kind, name, type, role, notes, period,
     * sharedSeriesIds }, with the element at the other end.
     */
    @GetMapping("/{id}/links")
    public Mono<List<LinkedElement>> getLinks(@PathVariable Long id) {
        return linkService.linksOf(id);
    }

    /** Links the element to another: { "otherId", "role", "notes", "period" }. Returns the element's links. */
    @PostMapping("/{id}/links")
    public Mono<List<LinkedElement>> createLink(@PathVariable Long id, @RequestBody(required = false) NewLinkRequest request) {
        return linkService.create(id, request);
    }

    /** Changes one of the element's links: { "role", "notes", "period" }. Returns the element's links. */
    @PutMapping("/{id}/links/{linkId}")
    public Mono<List<LinkedElement>> updateLink(@PathVariable Long id, @PathVariable Long linkId,
                                                @RequestBody(required = false) LinkRequest request) {
        return linkService.update(id, linkId, request == null ? NO_DETAILS : request);
    }

    /** Removes one of the element's links. Returns the element's links. */
    @DeleteMapping("/{id}/links/{linkId}")
    public Mono<List<LinkedElement>> removeLink(@PathVariable Long id, @PathVariable Long linkId) {
        return linkService.remove(id, linkId);
    }

    /**
     * The elements with the given ids, as { id, kind, name }: what shown mentions need. Ids that
     * name nothing are left out. At most 200 ids (400).
     */
    @GetMapping("/lookup")
    public Mono<List<ElementLookup>> lookup(@RequestParam(required = false) List<Long> ids) {
        return mentionService.lookup(ids);
    }

    /** The descriptions that mention the element. */
    @GetMapping("/{id}/references")
    public Mono<List<MentionReference>> getReferences(@PathVariable Long id) {
        return placement.findElement(id).then(mentionService.references(id));
    }
}
