package com.storyhelper.service;

import com.storyhelper.model.Book;
import com.storyhelper.model.Chapter;
import com.storyhelper.model.Character;
import com.storyhelper.model.CharacterChapter;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.ChapterRepository;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.CharacterChapterRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class CharacterChapterService {

    private final CharacterRepository characterRepository;
    private final ChapterRepository chapterRepository;
    private final BookRepository bookRepository;
    private final CharacterChapterRepository characterChapterRepository;
    private final CharacterAssociationValidator associationValidator;

    /**
     * Associate a character with a chapter.
     */
    @Transactional
    public Mono<CharacterChapter> associateCharacterToChapter(Long characterId, Long chapterId) {
        Mono<Character> characterMono = characterRepository.findById(characterId)
            .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Character not found with id: " + characterId)));

        Mono<Chapter> chapterMono = chapterRepository.findById(chapterId)
            .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Chapter not found with id: " + chapterId)));

        Mono<Book> bookMono = chapterMono.flatMap(ch -> bookRepository.findById(ch.getBookId())
            .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Chapter references missing book: " + ch.getBookId()))));

        return Mono.zip(characterMono, chapterMono, bookMono)
            .flatMap(tuple -> associationValidator.validateCharacterChapterAssociation(
                tuple.getT1(), tuple.getT2(), tuple.getT3()))
            .then(characterChapterRepository.countByCharacterIdAndChapterId(characterId, chapterId))
            .flatMap(count -> {
                if (count > 0) {
                return Mono.error(new ResponseStatusException(HttpStatus.CONFLICT,
                    "Character is already associated with this chapter"));
                }
                CharacterChapter characterChapter = new CharacterChapter();
                characterChapter.setCharacterId(characterId);
                characterChapter.setChapterId(chapterId);
                characterChapter.setRole(ChapterLinkRoles.DEFAULT_CHARACTER_ROLE);
                characterChapter.setCreatedAt(LocalDateTime.now());
                return characterChapterRepository.save(characterChapter);
            });
    }

    /**
     * Remove a character-chapter association.
     */
    @Transactional
    public Mono<Void> disassociateCharacterFromChapter(Long characterId, Long chapterId) {
        return characterChapterRepository.deleteByCharacterIdAndChapterId(characterId, chapterId);
    }

    /**
     * Get the count of chapter associations for a character.
     */
    public Mono<Long> getCharacterChapterAssociationCount(Long characterId) {
        return characterChapterRepository.countByCharacterId(characterId);
    }
}
