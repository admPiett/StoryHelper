package com.storyhelper.repository;

import com.storyhelper.model.CharacterBook;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface CharacterBookRepository extends R2dbcRepository<CharacterBook, Long> {

    /**
     * Find all books for a character.
     */
    @Query("SELECT * FROM character_books WHERE character_id = :characterId")
    Flux<CharacterBook> findByCharacterId(Long characterId);

    /**
     * Find all characters for a book.
     */
    @Query("SELECT * FROM character_books WHERE book_id = :bookId")
    Flux<CharacterBook> findByBookId(Long bookId);

    /**
     * Check if character is associated with a specific book.
     */
    @Query("SELECT COUNT(*) FROM character_books WHERE character_id = :characterId AND book_id = :bookId")
    Mono<Long> countByCharacterIdAndBookId(Long characterId, Long bookId);

    /**
     * Count total book associations for a character.
     */
    @Query("SELECT COUNT(*) FROM character_books WHERE character_id = :characterId")
    Mono<Long> countByCharacterId(Long characterId);

    /**
     * Delete an association by character ID and book ID.
     */
    @Query("DELETE FROM character_books WHERE character_id = :characterId AND book_id = :bookId")
    Mono<Void> deleteByCharacterIdAndBookId(Long characterId, Long bookId);
}
