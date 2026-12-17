package com.storyhelper.repository;

import com.storyhelper.model.Book;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface BookRepository extends R2dbcRepository<Book, Long> {

    /**
     * Find all books in a series, ordered by order_number.
     */
    @Query("SELECT * FROM books WHERE series_id = :seriesId ORDER BY order_number ASC")
    Flux<Book> findBySeriesIdOrderByOrderNumber(Long seriesId);

    /**
     * Find a specific book by series ID and order number.
     */
    @Query("SELECT * FROM books WHERE series_id = :seriesId AND order_number = :orderNumber")
    Mono<Book> findBySeriesIdAndOrderNumber(Long seriesId, Integer orderNumber);

    /**
     * Count books in a series.
     */
    @Query("SELECT COUNT(*) FROM books WHERE series_id = :seriesId")
    Mono<Long> countBySeriesId(Long seriesId);

    /**
     * Find the single book if a series has exactly one book.
     */
    @Query("SELECT * FROM books WHERE series_id = :seriesId LIMIT 1")
    Mono<Book> findFirstBySeriesId(Long seriesId);

    /**
     * Temporarily park a book at order 0 so its slot is free while siblings shift.
     * Order numbers are always >= 1, so 0 never collides.
     */
    @Modifying
    @Query("UPDATE books SET order_number = 0 WHERE id = :bookId")
    Mono<Integer> parkOrder(Long bookId);

    /**
     * Step 1 of a collision-free shift: negate order numbers in [fromOrder, toOrder].
     * Negated values cannot collide with the positive ones, which matters because
     * the unique constraint on (series_id, order_number) is checked row by row.
     */
    @Modifying
    @Query("UPDATE books SET order_number = -order_number "
            + "WHERE series_id = :seriesId AND order_number BETWEEN :fromOrder AND :toOrder")
    Mono<Integer> negateOrderRange(Long seriesId, Integer fromOrder, Integer toOrder);

    /**
     * Step 2 of a collision-free shift: restore negated order numbers, offset by delta.
     */
    @Modifying
    @Query("UPDATE books SET order_number = :delta - order_number "
            + "WHERE series_id = :seriesId AND order_number < 0")
    Mono<Integer> restoreNegatedOrders(Long seriesId, Integer delta);
}
