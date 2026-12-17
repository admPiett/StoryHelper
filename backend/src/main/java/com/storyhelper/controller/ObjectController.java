package com.storyhelper.controller;

import com.storyhelper.dto.ObjectDtos.ObjectDetailResponse;
import com.storyhelper.dto.ObjectDtos.ObjectRequest;
import com.storyhelper.dto.ObjectDtos.ObjectResponse;
import com.storyhelper.dto.PaginatedResponse;
import com.storyhelper.repository.StoryObjectQueryRepository;
import com.storyhelper.service.ObjectService;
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

/** Objects such as a ring, a sword or a horse, each in one series. */
@RestController
@RequestMapping("/api/objects")
@RequiredArgsConstructor
public class ObjectController {

    private final ObjectService objectService;

    /** Objects by name; every filter is optional and they combine. */
    @GetMapping
    public Mono<PaginatedResponse<ObjectResponse>> getObjects(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) Long seriesId,
            @RequestParam(required = false) Long bookId,
            @RequestParam(required = false) Long chapterId,
            @RequestParam(required = false) Long characterId,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String search) {
        return objectService.getObjects(page, size,
                new StoryObjectQueryRepository.Filter(seriesId, bookId, chapterId, characterId, category, search));
    }

    @GetMapping("/{id}")
    public Mono<ObjectDetailResponse> getObject(@PathVariable Long id) {
        return objectService.getObject(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<ObjectDetailResponse> createObject(@RequestBody ObjectRequest request) {
        return objectService.createObject(request);
    }

    @PutMapping("/{id}")
    public Mono<ObjectDetailResponse> updateObject(@PathVariable Long id, @RequestBody ObjectRequest request) {
        return objectService.updateObject(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> deleteObject(@PathVariable Long id) {
        return objectService.deleteObject(id);
    }
}
