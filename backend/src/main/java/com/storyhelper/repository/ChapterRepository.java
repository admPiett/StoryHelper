package com.storyhelper.repository;

import com.storyhelper.model.Chapter;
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
}
