package com.storyhelper.service;

import com.storyhelper.dto.MentionSourceType;
import com.storyhelper.exception.ContiguousOrderingException;
import com.storyhelper.model.Chapter;
import com.storyhelper.repository.ChapterRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class ChapterService {

    private final ChapterRepository chapterRepository;
    private final MentionService mentionService;

    /**
     * Create a new chapter with contiguous order validation.
     */
    public Mono<Chapter> createChapter(Long bookId, String title, String description, Integer orderNumber) {
        return validateContiguousChapterOrder(bookId, orderNumber)
                .then(saveChapter(bookId, title, description, orderNumber));
    }

    /**
     * Validate that chapter order numbers are contiguous within the book.
     */
    private Mono<Void> validateContiguousChapterOrder(Long bookId, Integer newOrderNumber) {
        return chapterRepository.countByBookId(bookId)
                .flatMap(count -> {
                    // Expected next order is count + 1
                    if (!newOrderNumber.equals(Math.toIntExact(count + 1))) {
                        return Mono.error(new ContiguousOrderingException(
                                "Chapter order must be sequential; expected next order " + (count + 1) + " but got " + newOrderNumber
                        ));
                    }
                    return Mono.empty();
                });
    }

    /**
     * Save the chapter to database.
     */
    private Mono<Chapter> saveChapter(Long bookId, String title, String description, Integer orderNumber) {
        Chapter chapter = new Chapter();
        chapter.setBookId(bookId);
        chapter.setTitle(title);
        chapter.setDescription(description);
        chapter.setOrderNumber(orderNumber);
        LocalDateTime now = LocalDateTime.now();
        chapter.setCreatedAt(now);
        chapter.setUpdatedAt(now);
        return chapterRepository.save(chapter);
    }

    /**
     * Update a chapter.
     */
    public Mono<Chapter> updateChapter(Long chapterId, String title, String description) {
        return chapterRepository.findById(chapterId)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Chapter not found with id: " + chapterId)))
                .flatMap(chapter -> {
                    return updateChapter(chapter, title, description, chapter.getOrderNumber());
                });
    }

    public Mono<Chapter> updateChapter(Long chapterId, String title, String description, Integer orderNumber) {
        return chapterRepository.findById(chapterId)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Chapter not found with id: " + chapterId)))
                .flatMap(existing -> updateChapter(existing, title, description, orderNumber));
    }

    private Mono<Chapter> updateChapter(Chapter existing, String title, String description, Integer orderNumber) {
        return chapterRepository.countByBookId(existing.getBookId())
                .flatMap(count -> {
                    if (orderNumber < 1 || orderNumber > count) {
                        return Mono.error(new ContiguousOrderingException(
                                "Chapter order must be sequential in range 1.." + count
                        ));
                    }
                    return chapterRepository.findByBookIdAndOrderNumber(existing.getBookId(), orderNumber)
                            .flatMap(other -> {
                                if (!other.getId().equals(existing.getId())) {
                                    return Mono.error(new ContiguousOrderingException(
                                            "Chapter order number already exists in this book: " + orderNumber
                                    ));
                                }
                                return Mono.just(existing);
                            })
                            .switchIfEmpty(Mono.just(existing));
                })
                .flatMap(chapter -> {
                    chapter.setTitle(title);
                    chapter.setDescription(description);
                    chapter.setOrderNumber(orderNumber);
                    chapter.setUpdatedAt(LocalDateTime.now());
                    return chapterRepository.save(chapter)
                            .flatMap(saved -> mentionService
                                    .replaceSourceMentions(MentionSourceType.CHAPTER, saved.getId(), saved.getDescription())
                                    .thenReturn(saved));
                });
    }

    /**
     * Delete a chapter. Cascades to associations (handled by DB).
     */
    public Mono<Void> deleteChapter(Long chapterId) {
        return chapterRepository.findById(chapterId)
            .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Chapter not found with id: " + chapterId)))
            .flatMap(chapter -> chapterRepository.deleteById(chapterId));
    }

    /**
     * Get chapters in a book (ordered).
     */
    public Flux<Chapter> getChaptersByBookId(Long bookId) {
        return chapterRepository.findByBookIdOrderByOrderNumber(bookId);
    }

    /**
     * Get a single chapter by ID.
     */
    public Mono<Chapter> getChapter(Long chapterId) {
        return chapterRepository.findById(chapterId);
    }
}
