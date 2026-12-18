package com.storyhelper.controller;

import com.storyhelper.dto.ElementSummary;
import com.storyhelper.dto.PaginatedResponse;
import com.storyhelper.service.ElementService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.List;

/** Elements of every kind, for pickers and suggestions. Each kind's own endpoints have its own fields. */
@RestController
@RequestMapping("/api/elements")
@RequiredArgsConstructor
public class ElementController {

    private final ElementService elementService;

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
}
