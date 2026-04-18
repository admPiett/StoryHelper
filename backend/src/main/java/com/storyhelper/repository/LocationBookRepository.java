package com.storyhelper.repository;

import com.storyhelper.model.LocationBook;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface LocationBookRepository extends R2dbcRepository<LocationBook, Long> {

    @Query("SELECT * FROM location_books WHERE location_id = :locationId")
    Flux<LocationBook> findByLocationId(Long locationId);

    @Query("SELECT * FROM location_books WHERE book_id = :bookId")
    Flux<LocationBook> findByBookId(Long bookId);

    @Query("SELECT COUNT(*) FROM location_books WHERE location_id = :locationId AND book_id = :bookId")
    Mono<Long> countByLocationIdAndBookId(Long locationId, Long bookId);

    @Query("DELETE FROM location_books WHERE location_id = :locationId AND book_id = :bookId")
    Mono<Void> deleteByLocationIdAndBookId(Long locationId, Long bookId);
}
