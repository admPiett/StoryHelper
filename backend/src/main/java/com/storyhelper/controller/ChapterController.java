package com.storyhelper.controller;

import com.storyhelper.dto.ChapterRequest;
import com.storyhelper.model.Chapter;
import com.storyhelper.service.ChapterService;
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
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/chapters")
@RequiredArgsConstructor
@CrossOrigin(origins = "http://localhost:5173")
public class ChapterController {

    private final ChapterService chapterService;

    @GetMapping
    public Flux<Chapter> getChaptersByBook(@RequestParam Long bookId) {
        return chapterService.getChaptersByBookId(bookId);
    }

    @GetMapping("/{id}")
    public Mono<Chapter> getChapterById(@PathVariable Long id) {
        return chapterService.getChapter(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<Chapter> createChapter(@Valid @RequestBody ChapterRequest request) {
        return chapterService.createChapter(
                request.getBookId(),
                request.getTitle(),
                request.getDescription(),
                request.getOrderNumber()
        );
    }

    @PutMapping("/{id}")
    public Mono<Chapter> updateChapter(@PathVariable Long id, @Valid @RequestBody ChapterRequest request) {
        return chapterService.updateChapter(
                id,
                request.getTitle(),
                request.getDescription(),
                request.getPurpose(),
                request.getOrderNumber()
        );
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> deleteChapter(@PathVariable Long id) {
        return chapterService.deleteChapter(id);
    }
}
