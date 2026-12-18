package com.storyhelper.service;

import com.storyhelper.exception.CrossSeriesAssociationException;
import com.storyhelper.model.Book;
import com.storyhelper.model.Chapter;
import com.storyhelper.model.CharacterChapter;
import com.storyhelper.model.ElementKind;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.ChapterRepository;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.StoryLink;
import com.storyhelper.repository.StoryLinkRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Adding characters to chapters and taking them out, for the character screens. Adding a character
 * to a chapter adds it to the chapter's book too; the placement rules are
 * {@link ElementPlacementService}'s, and this keeps the character endpoints' own answers.
 */
@Service
@RequiredArgsConstructor
public class CharacterChapterService {

    private final CharacterRepository characterRepository;
    private final ChapterRepository chapterRepository;
    private final BookRepository bookRepository;
    private final StoryLinkRepository storyLinkRepository;
    private final ElementPlacementService placement;

    /** Adds the character to a chapter of its series, with the default role, and to the chapter's book. */
    @Transactional
    public Mono<CharacterChapter> associateCharacterToChapter(Long characterId, Long chapterId) {
        Mono<Chapter> chapterMono = chapterRepository.findById(chapterId)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Chapter not found with id: " + chapterId)));
        Mono<Book> bookMono = chapterMono.flatMap(chapter -> bookRepository.findById(chapter.getBookId())
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Chapter references missing book: " + chapter.getBookId()))));

        return Mono.zip(
                        characterRepository.findById(characterId).switchIfEmpty(Mono.error(
                                new ResponseStatusException(HttpStatus.NOT_FOUND, "Character not found with id: " + characterId))),
                        chapterMono,
                        bookMono)
                .flatMap(t -> {
                    if (!Objects.equals(t.getT1().getSeriesId(), t.getT3().getSeriesId())) {
                        return Mono.error(new CrossSeriesAssociationException("Character in series " + t.getT1().getSeriesId()
                                + " cannot associate with chapter in series " + t.getT3().getSeriesId()));
                    }
                    return placement.lockElement(ElementKind.CHARACTER, characterId)
                            .flatMap(character -> storyLinkRepository.exists(StoryLink.CHAPTER, chapterId, characterId)
                                    .flatMap(linked -> linked
                                            ? Mono.<Boolean>error(new ResponseStatusException(HttpStatus.CONFLICT,
                                                    "Character is already associated with this chapter"))
                                            : placement.saveInChapter(character, t.getT2(), null)));
                })
                .thenReturn(new CharacterChapter(null, characterId, chapterId, ElementKind.CHARACTER.defaultRole(), null,
                        LocalDateTime.now()));
    }

    /** Takes the character out of a chapter; it stays in the chapter's book. */
    @Transactional
    public Mono<Void> disassociateCharacterFromChapter(Long characterId, Long chapterId) {
        return placement.lock(ElementKind.CHARACTER, characterId)
                .flatMap(character -> placement.removeFromChapter(character, chapterId))
                .then();
    }
}
