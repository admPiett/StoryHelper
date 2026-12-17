package com.storyhelper.repository;

import com.storyhelper.model.Chapter;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface ChapterRepository extends R2dbcRepository<Chapter, Long> {

    /**
     * Find all chapters in a book, ordered by order_number.
     */
    @Query("SELECT * FROM chapters WHERE book_id = :bookId ORDER BY order_number ASC")
    Flux<Chapter> findByBookIdOrderByOrderNumber(Long bookId);

    /**
     * Find a specific chapter by book ID and order number.
     */
    @Query("SELECT * FROM chapters WHERE book_id = :bookId AND order_number = :orderNumber")
    Mono<Chapter> findByBookIdAndOrderNumber(Long bookId, Integer orderNumber);

    /**
     * Count chapters in a book.
     */
    @Query("SELECT COUNT(*) FROM chapters WHERE book_id = :bookId")
    Mono<Long> countByBookId(Long bookId);

    /**
     * Temporarily park a chapter at order 0 so its slot is free while siblings shift.
     * Order numbers are always >= 1, so 0 never collides.
     */
    @Modifying
    @Query("UPDATE chapters SET order_number = 0 WHERE id = :chapterId")
    Mono<Integer> parkOrder(Long chapterId);

    /**
     * Step 1 of a collision-free shift: negate order numbers in [fromOrder, toOrder].
     * See BookRepository#negateOrderRange for why.
     */
    @Modifying
    @Query("UPDATE chapters SET order_number = -order_number "
            + "WHERE book_id = :bookId AND order_number BETWEEN :fromOrder AND :toOrder")
    Mono<Integer> negateOrderRange(Long bookId, Integer fromOrder, Integer toOrder);

    /**
     * Step 2 of a collision-free shift: restore negated order numbers, offset by delta.
     */
    @Modifying
    @Query("UPDATE chapters SET order_number = :delta - order_number "
            + "WHERE book_id = :bookId AND order_number < 0")
    Mono<Integer> restoreNegatedOrders(Long bookId, Integer delta);
}
