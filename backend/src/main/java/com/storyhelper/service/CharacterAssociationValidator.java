package com.storyhelper.service;

import com.storyhelper.exception.CrossSeriesAssociationException;
import com.storyhelper.model.Book;
import com.storyhelper.model.Chapter;
import com.storyhelper.model.Character;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * Validates character associations to ensure they follow series scoping rules.
 */
@Service
@RequiredArgsConstructor
public class CharacterAssociationValidator {

    /**
     * Validate that character and book are in the same series.
     */
    public Mono<Void> validateCharacterBookAssociation(Character character, Book book) {
        if (!character.getSeriesId().equals(book.getSeriesId())) {
            return Mono.error(new CrossSeriesAssociationException(
                    "Character in series " + character.getSeriesId() + " cannot associate with book in series " + book.getSeriesId()
            ));
        }
        return Mono.empty();
    }

    /**
     * Validate that character and chapter's book are in the same series.
     */
    public Mono<Void> validateCharacterChapterAssociation(Character character, Chapter chapter, Book book) {
        if (!character.getSeriesId().equals(book.getSeriesId())) {
            return Mono.error(new CrossSeriesAssociationException(
                    "Character in series " + character.getSeriesId() + " cannot associate with chapter in series " + book.getSeriesId()
            ));
        }
        return Mono.empty();
    }

    /**
     * Validate that a character has at least one book association.
     */
    public Mono<Void> validateCharacterHasBookAssociation(Long bookAssociationCount) {
        if (bookAssociationCount < 1) {
            return Mono.error(new CrossSeriesAssociationException(
                    "Character must be linked to at least one book"
            ));
        }
        return Mono.empty();
    }
}
