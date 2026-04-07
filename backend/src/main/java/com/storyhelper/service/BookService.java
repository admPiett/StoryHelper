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
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class BookService {

    private final BookRepository bookRepository;
    private final SeriesRepository seriesRepository;
    private final MentionService mentionService;

    /**
     * Create a new book in an existing series or auto-create a stand-alone series.
     * If seriesId is null, creates a new series with the book's title.
     */
    public Mono<Book> createBook(Long seriesId, String title, String description, Integer orderNumber) {
        Mono<Long> finalSeriesId = seriesId != null 
                ? Mono.just(seriesId) 
                : createStandAloneSeriesForBook(title);

        return finalSeriesId.flatMap(fId -> validateAndCreateBook(fId, title, description, orderNumber));
    }

    /**
     * Validate contiguous ordering and create book.
     */
    private Mono<Book> validateAndCreateBook(Long seriesId, String title, String description, Integer orderNumber) {
        // Verify series exists
        return seriesRepository.findById(seriesId)
                .flatMap(series -> {
                    if (Boolean.TRUE.equals(series.getIsDeleted())) {
                        return Mono.error(new IllegalArgumentException("Cannot add book to deleted series"));
                    }
                    // Validate contiguous ordering
                    return validateContiguousBookOrder(seriesId, orderNumber)
                            .then(saveBook(seriesId, title, description, orderNumber));
                });
    }

    /**
     * Auto-create a stand-alone series with same title as the book.
     */
    private Mono<Long> createStandAloneSeriesForBook(String title) {
        Series series = new Series();
        series.setTitle(title);
        series.setIsDeleted(false);
        series.setCreatedAt(LocalDateTime.now());
        series.setUpdatedAt(LocalDateTime.now());
        return seriesRepository.save(series).map(Series::getId);
    }

    /**
     * Validate that book order numbers are contiguous within the series.
     */
    private Mono<Void> validateContiguousBookOrder(Long seriesId, Integer newOrderNumber) {
        return bookRepository.countBySeriesId(seriesId)
                .flatMap(count -> {
                    // Expected next order is count + 1
                    if (!newOrderNumber.equals(Math.toIntExact(count + 1))) {
                        return Mono.error(new ContiguousOrderingException(
                                "Book order must be sequential; gaps detected (expected " + (count + 1) + ", got " + newOrderNumber + ")"
                        ));
                    }
                    return Mono.empty();
                });
    }

    /**
     * Save the book to database.
     */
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
     * Update a book.
     */
    public Mono<Book> updateBook(Long bookId, String title, String description) {
        return bookRepository.findById(bookId)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Book not found with id: " + bookId)))
                .flatMap(book -> {
                    return updateBook(book, title, description, book.getOrderNumber());
                });
    }

    public Mono<Book> updateBook(Long bookId, String title, String description, Integer orderNumber) {
        return bookRepository.findById(bookId)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Book not found with id: " + bookId)))
                .flatMap(existing -> updateBook(existing, title, description, orderNumber));
    }

    private Mono<Book> updateBook(Book existing, String title, String description, Integer orderNumber) {
        return bookRepository.countBySeriesId(existing.getSeriesId())
                .flatMap(count -> {
                    if (orderNumber < 1 || orderNumber > count) {
                        return Mono.error(new ContiguousOrderingException(
                                "Book order must be sequential in range 1.." + count
                        ));
                    }
                    return bookRepository.findBySeriesIdAndOrderNumber(existing.getSeriesId(), orderNumber)
                            .flatMap(other -> {
                                if (!other.getId().equals(existing.getId())) {
                                    return Mono.error(new ContiguousOrderingException(
                                            "Book order number already exists in this series: " + orderNumber
                                    ));
                                }
                                return Mono.just(existing);
                            })
                            .switchIfEmpty(Mono.just(existing));
                })
                .flatMap(book -> {
                    book.setTitle(title);
                    book.setDescription(description);
                    book.setOrderNumber(orderNumber);
                    book.setUpdatedAt(LocalDateTime.now());
                    return bookRepository.save(book)
                            .flatMap(saved -> mentionService
                                    .replaceSourceMentions(MentionSourceType.BOOK, saved.getId(), saved.getDescription())
                                    .thenReturn(saved));
                });
    }

    /**
     * Delete a book. Cascades to chapters and associations (handled by DB).
     */
    public Mono<Void> deleteBook(Long bookId) {
        return bookRepository.findById(bookId)
            .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Book not found with id: " + bookId)))
            .flatMap(book -> bookRepository.deleteById(bookId));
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
