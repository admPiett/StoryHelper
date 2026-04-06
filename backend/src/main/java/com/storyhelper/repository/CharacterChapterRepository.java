package com.storyhelper.repository;

import com.storyhelper.model.CharacterChapter;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.r2dbc.repository.R2dbcRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface CharacterChapterRepository extends R2dbcRepository<CharacterChapter, Long> {

    /**
     * Find all chapters for a character.
     */
    @Query("SELECT * FROM character_chapters WHERE character_id = :characterId")
    Flux<CharacterChapter> findByCharacterId(Long characterId);

    /**
     * Find all characters for a chapter.
     */
    @Query("SELECT * FROM character_chapters WHERE chapter_id = :chapterId")
    Flux<CharacterChapter> findByChapterId(Long chapterId);

    /**
     * Check if character is associated with a specific chapter.
     */
    @Query("SELECT COUNT(*) FROM character_chapters WHERE character_id = :characterId AND chapter_id = :chapterId")
    Mono<Long> countByCharacterIdAndChapterId(Long characterId, Long chapterId);

    /**
     * Count total chapter associations for a character.
     */
    @Query("SELECT COUNT(*) FROM character_chapters WHERE character_id = :characterId")
    Mono<Long> countByCharacterId(Long characterId);

    /**
     * Delete an association by character ID and chapter ID.
     */
    @Query("DELETE FROM character_chapters WHERE character_id = :characterId AND chapter_id = :chapterId")
    Mono<Void> deleteByCharacterIdAndChapterId(Long characterId, Long chapterId);
}
