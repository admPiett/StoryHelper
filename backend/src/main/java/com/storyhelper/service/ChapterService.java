package com.storyhelper.service;

import com.storyhelper.dto.MentionSourceType;
import com.storyhelper.exception.ContiguousOrderingException;
import com.storyhelper.model.Chapter;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.ChapterRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

/**
 * Chapters within a book are always numbered 1..n with no gaps.
 * Inserting, moving or deleting a chapter shifts its siblings to keep that invariant,
 * and every such change runs in a single transaction. Mirrors {@link BookService}.
 */
@Service
@RequiredArgsConstructor
public class ChapterService {

    private final ChapterRepository chapterRepository;
    private final BookRepository bookRepository;
    private final MentionService mentionService;
    private final StoryDayService storyDayService;
    private final PeriodService periodService;

    /**
     * Create a new chapter. The order number may be anything from 1 to (chapter count + 1);
     * chapters at or after that position move down one place.
     */
    @Transactional
    public Mono<Chapter> createChapter(Long bookId, String title, String description, Integer orderNumber) {
        return bookRepository.findById(bookId)
                .switchIfEmpty(Mono.error(new IllegalArgumentException("Book not found with id: " + bookId)))
                .then(chapterRepository.countByBookId(bookId))
                .flatMap(count -> {
                    long maxPosition = count + 1;
                    if (orderNumber < 1 || orderNumber > maxPosition) {
                        return Mono.error(new ContiguousOrderingException(
                                "Chapter order must be between 1 and " + maxPosition + ", got " + orderNumber));
                    }
                    // Make room: chapters at orderNumber..end move down one place.
                    return shift(bookId, orderNumber, Integer.MAX_VALUE, 1)
                            .then(saveChapter(bookId, title, description, orderNumber));
                })
                .flatMap(this::syncMentions)
                // A new first chapter becomes day 0.
                .flatMap(saved -> storyDayService.rebaseForBook(bookId).then(chapterRepository.findById(saved.getId())));
    }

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
     * Update a chapter's title and description, keeping its position.
     */
    @Transactional
    public Mono<Chapter> updateChapter(Long chapterId, String title, String description) {
        return findChapterOrNotFound(chapterId)
                .flatMap(chapter -> updateChapter(chapter, title, description, chapter.getPurpose(), chapter.getOrderNumber()));
    }

    /**
     * Update a chapter. A changed order number moves the chapter to that position;
     * the chapters between its old and new positions shift by one to fill the gap.
     */
    @Transactional
    public Mono<Chapter> updateChapter(Long chapterId, String title, String description, Integer orderNumber) {
        return findChapterOrNotFound(chapterId)
                .flatMap(existing -> updateChapter(existing, title, description, existing.getPurpose(), orderNumber));
    }

    /**
     * Update a chapter including its purpose. A null purpose keeps the current one; a blank one clears it.
     */
    @Transactional
    public Mono<Chapter> updateChapter(Long chapterId, String title, String description, String purpose, Integer orderNumber) {
        return findChapterOrNotFound(chapterId)
                .flatMap(existing -> updateChapter(existing, title, description,
                        purpose == null ? existing.getPurpose() : (purpose.isBlank() ? null : purpose.trim()), orderNumber));
    }

    private Mono<Chapter> updateChapter(Chapter existing, String title, String description, String purpose, Integer orderNumber) {
        Long bookId = existing.getBookId();
        int from = existing.getOrderNumber();

        return chapterRepository.countByBookId(bookId)
                .flatMap(count -> {
                    if (orderNumber < 1 || orderNumber > count) {
                        return Mono.error(new ContiguousOrderingException(
                                "Chapter order must be between 1 and " + count + ", got " + orderNumber));
                    }
                    return moveChapter(existing.getId(), bookId, from, orderNumber);
                })
                .then(Mono.defer(() -> {
                    existing.setTitle(title);
                    existing.setDescription(description);
                    existing.setPurpose(purpose);
                    existing.setOrderNumber(orderNumber);
                    existing.setUpdatedAt(LocalDateTime.now());
                    return chapterRepository.save(existing);
                }))
                .flatMap(this::syncMentions)
                // Moving a chapter can change which one is day 0.
                .flatMap(saved -> from == orderNumber
                        ? Mono.just(saved)
                        : storyDayService.rebaseForBook(bookId).then(chapterRepository.findById(saved.getId())));
    }

    /**
     * Free the target slot by shifting the chapters between the old and new positions.
     * The moving chapter is parked at 0 first so its old slot is free; the caller then
     * saves it at the target position.
     */
    private Mono<Void> moveChapter(Long chapterId, Long bookId, int from, int to) {
        if (from == to) {
            return Mono.empty();
        }
        Mono<Void> shiftSiblings = from < to
                ? shift(bookId, from + 1, to, -1)   // moving later: chapters in between move up
                : shift(bookId, to, from - 1, 1);   // moving earlier: chapters in between move down
        return chapterRepository.parkOrder(chapterId).then(shiftSiblings);
    }

    /**
     * Delete a chapter and close the gap it leaves. Associations cascade in the DB; periods that
     * follow the chapter keep the days they had.
     */
    @Transactional
    public Mono<Void> deleteChapter(Long chapterId) {
        return findChapterOrNotFound(chapterId)
                .flatMap(chapter -> periodService.freezeChapter(chapterId)
                        .then(chapterRepository.deleteById(chapterId))
                        .then(shift(chapter.getBookId(), chapter.getOrderNumber() + 1, Integer.MAX_VALUE, -1))
                        .then(storyDayService.rebaseForBook(chapter.getBookId())));
    }

    /**
     * Add delta to the order number of every chapter in [fromOrder, toOrder] without
     * tripping the per-row unique constraint check: negate the range, then restore it shifted.
     */
    private Mono<Void> shift(Long bookId, int fromOrder, int toOrder, int delta) {
        if (fromOrder > toOrder) {
            return Mono.empty();
        }
        return chapterRepository.negateOrderRange(bookId, fromOrder, toOrder)
                .then(chapterRepository.restoreNegatedOrders(bookId, delta))
                .then();
    }

    private Mono<Chapter> syncMentions(Chapter saved) {
        return mentionService
                .replaceSourceMentions(MentionSourceType.CHAPTER, saved.getId(), saved.getDescription())
                .doOnNext(saved::setDescription)
                .thenReturn(saved);
    }

    private Mono<Chapter> findChapterOrNotFound(Long chapterId) {
        return chapterRepository.findById(chapterId)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Chapter not found with id: " + chapterId)));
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
