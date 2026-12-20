package com.storyhelper.service;

import com.storyhelper.dto.MentionSourceType;
import com.storyhelper.exception.ContiguousOrderingException;
import com.storyhelper.model.Book;
import com.storyhelper.model.Series;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.SeriesRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

/**
 * Books within a series are always numbered 1..n with no gaps.
 * Inserting, moving or deleting a book shifts its siblings to keep that invariant,
 * and every such change runs in a single transaction.
 */
@Service
@RequiredArgsConstructor
public class BookService {

    private final BookRepository bookRepository;
    private final SeriesRepository seriesRepository;
    private final MentionService mentionService;
    private final StoryDayService storyDayService;
    private final PeriodService periodService;

    /**
     * Create a new book in an existing series or auto-create a stand-alone series.
     * If seriesId is null, creates a new series with the book's title.
     * The order number may be anything from 1 to (book count + 1); books at or after
     * that position move down one place.
     */
    @Transactional
    public Mono<Book> createBook(Long seriesId, String title, String description, Integer orderNumber) {
        Mono<Long> finalSeriesId = seriesId != null
                ? Mono.just(seriesId)
                : createStandAloneSeriesForBook(title);

        return finalSeriesId.flatMap(fId -> validateAndCreateBook(fId, title, description, orderNumber));
    }

    private Mono<Book> validateAndCreateBook(Long seriesId, String title, String description, Integer orderNumber) {
        return seriesRepository.findById(seriesId)
                .switchIfEmpty(Mono.error(new IllegalArgumentException("Series not found with id: " + seriesId)))
                .flatMap(series -> {
                    if (Boolean.TRUE.equals(series.getIsDeleted())) {
                        return Mono.error(new IllegalArgumentException("Cannot add book to deleted series"));
                    }
                    return bookRepository.countBySeriesId(seriesId);
                })
                .flatMap(count -> {
                    long maxPosition = count + 1;
                    if (orderNumber < 1 || orderNumber > maxPosition) {
                        return Mono.error(new ContiguousOrderingException(
                                "Book order must be between 1 and " + maxPosition + ", got " + orderNumber));
                    }
                    // Make room: books at orderNumber..end move down one place.
                    return shift(seriesId, orderNumber, Integer.MAX_VALUE, 1)
                            .then(saveBook(seriesId, title, description, orderNumber));
                })
                .flatMap(saved -> syncMentions(saved));
    }

    private Mono<Long> createStandAloneSeriesForBook(String title) {
        Series series = new Series();
        series.setTitle(title);
        series.setIsDeleted(false);
        series.setCreatedAt(LocalDateTime.now());
        series.setUpdatedAt(LocalDateTime.now());
        return seriesRepository.save(series).map(Series::getId);
    }

    private Mono<Book> saveBook(Long seriesId, String title, String description, Integer orderNumber) {
        Book book = new Book();
        book.setSeriesId(seriesId);
        book.setTitle(title);
        book.setDescription(description);
        book.setOrderNumber(orderNumber);
        LocalDateTime now = LocalDateTime.now();
        book.setCreatedAt(now);
        book.setUpdatedAt(now);
        return bookRepository.save(book);
    }

    /**
     * Update a book's title and description, keeping its position.
     */
    @Transactional
    public Mono<Book> updateBook(Long bookId, String title, String description) {
        return findBookOrNotFound(bookId)
                .flatMap(book -> updateBook(book, title, description, book.getPurpose(), book.getOrderNumber()));
    }

    /**
     * Update a book. A changed order number moves the book to that position;
     * the books between its old and new positions shift by one to fill the gap.
     */
    @Transactional
    public Mono<Book> updateBook(Long bookId, String title, String description, Integer orderNumber) {
        return findBookOrNotFound(bookId)
                .flatMap(existing -> updateBook(existing, title, description, existing.getPurpose(), orderNumber));
    }

    /**
     * Update a book including its purpose. A null purpose keeps the current one; a blank one clears it.
     */
    @Transactional
    public Mono<Book> updateBook(Long bookId, String title, String description, String purpose, Integer orderNumber) {
        return findBookOrNotFound(bookId)
                .flatMap(existing -> updateBook(existing, title, description,
                        purpose == null ? existing.getPurpose() : (purpose.isBlank() ? null : purpose.trim()), orderNumber));
    }

    private Mono<Book> updateBook(Book existing, String title, String description, String purpose, Integer orderNumber) {
        Long seriesId = existing.getSeriesId();
        int from = existing.getOrderNumber();

        return bookRepository.countBySeriesId(seriesId)
                .flatMap(count -> {
                    if (orderNumber < 1 || orderNumber > count) {
                        return Mono.error(new ContiguousOrderingException(
                                "Book order must be between 1 and " + count + ", got " + orderNumber));
                    }
                    return moveBook(existing.getId(), seriesId, from, orderNumber);
                })
                .then(Mono.defer(() -> {
                    existing.setTitle(title);
                    existing.setDescription(description);
                    existing.setPurpose(purpose);
                    existing.setOrderNumber(orderNumber);
                    existing.setUpdatedAt(LocalDateTime.now());
                    return bookRepository.save(existing);
                }))
                .flatMap(this::syncMentions)
                // Moving a book can change which chapter is day 0.
                .flatMap(saved -> from == orderNumber ? Mono.just(saved) : storyDayService.rebase(seriesId).thenReturn(saved));
    }

    /**
     * Free the target slot by shifting the books between the old and new positions.
     * The moving book is parked at 0 first so its old slot is free; the caller then
     * saves it at the target position.
     */
    private Mono<Void> moveBook(Long bookId, Long seriesId, int from, int to) {
        if (from == to) {
            return Mono.empty();
        }
        Mono<Void> shiftSiblings = from < to
                ? shift(seriesId, from + 1, to, -1)   // moving later: books in between move up
                : shift(seriesId, to, from - 1, 1);   // moving earlier: books in between move down
        return bookRepository.parkOrder(bookId).then(shiftSiblings);
    }

    /**
     * Delete a book and close the gap it leaves. Chapters and associations cascade in the DB; periods
     * that follow its chapters keep the days they had.
     */
    @Transactional
    public Mono<Void> deleteBook(Long bookId) {
        return findBookOrNotFound(bookId)
                .flatMap(book -> periodService.freezeBook(bookId)
                        .then(bookRepository.deleteById(bookId))
                        .then(shift(book.getSeriesId(), book.getOrderNumber() + 1, Integer.MAX_VALUE, -1))
                        .then(storyDayService.rebase(book.getSeriesId())));
    }

    /**
     * Add delta to the order number of every book in [fromOrder, toOrder] without
     * tripping the per-row unique constraint check: negate the range, then restore it shifted.
     */
    private Mono<Void> shift(Long seriesId, int fromOrder, int toOrder, int delta) {
        if (fromOrder > toOrder) {
            return Mono.empty();
        }
        return bookRepository.negateOrderRange(seriesId, fromOrder, toOrder)
                .then(bookRepository.restoreNegatedOrders(seriesId, delta))
                .then();
    }

    private Mono<Book> syncMentions(Book saved) {
        return mentionService
                .replaceSourceMentions(MentionSourceType.BOOK, saved.getId(), saved.getDescription())
                .doOnNext(saved::setDescription)
                .thenReturn(saved);
    }

    private Mono<Book> findBookOrNotFound(Long bookId) {
        return bookRepository.findById(bookId)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Book not found with id: " + bookId)));
    }

    /**
     * Get books in a series (ordered).
     */
    public Flux<Book> getBooksBySeriesId(Long seriesId) {
        return bookRepository.findBySeriesIdOrderByOrderNumber(seriesId);
    }

    /**
     * Get a single book by ID.
     */
    public Mono<Book> getBook(Long bookId) {
        return bookRepository.findById(bookId);
    }
}
