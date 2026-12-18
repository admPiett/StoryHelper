package com.storyhelper.service;

import com.storyhelper.exception.CrossSeriesAssociationException;
import com.storyhelper.model.Book;
import com.storyhelper.model.CharacterBook;
import com.storyhelper.model.ElementKind;
import com.storyhelper.repository.BookRepository;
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
 * Adding characters to books and taking them out, for the character screens. The placement rules
 * are {@link ElementPlacementService}'s; this keeps the character endpoints' own answers.
 */
@Service
@RequiredArgsConstructor
public class CharacterBookService {

    private final CharacterRepository characterRepository;
    private final BookRepository bookRepository;
    private final StoryLinkRepository storyLinkRepository;
    private final ElementPlacementService placement;

    /** Adds the character to a book of its series, with the default role. */
    @Transactional
    public Mono<CharacterBook> associateCharacterToBook(Long characterId, Long bookId) {
        Mono<Book> bookMono = bookRepository.findById(bookId)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Book not found with id: " + bookId)));

        return characterRepository.findById(characterId)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Character not found with id: " + characterId)))
                .zipWith(bookMono)
                .flatMap(t -> {
                    if (!Objects.equals(t.getT1().getSeriesId(), t.getT2().getSeriesId())) {
                        return Mono.error(new CrossSeriesAssociationException("Character in series " + t.getT1().getSeriesId()
                                + " cannot associate with book in series " + t.getT2().getSeriesId()));
                    }
                    return placement.lockElement(ElementKind.CHARACTER, characterId)
                            .flatMap(character -> storyLinkRepository.exists(StoryLink.BOOK, bookId, characterId)
                                    .flatMap(linked -> linked
                                            ? Mono.<Boolean>error(new ResponseStatusException(HttpStatus.CONFLICT,
                                                    "Character is already associated with this book"))
                                            : placement.saveInBook(character, t.getT2(), null)));
                })
                .thenReturn(new CharacterBook(null, characterId, bookId, LocalDateTime.now()));
    }

    /**
     * Takes the character out of a book. Refused (409) if it's the character's last book, or while one
     * of the book's chapters still has the character.
     */
    @Transactional
    public Mono<Void> disassociateCharacterFromBook(Long characterId, Long bookId) {
        return placement.lock(ElementKind.CHARACTER, characterId)
                .flatMap(character -> storyLinkRepository.findParentIds(StoryLink.BOOK, characterId).count()
                        .filter(books -> books > 1)
                        .flatMap(books -> placement.removeFromBook(character, bookId)))
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.CONFLICT,
                        "Character must remain associated with at least one book")))
                .then();
    }
}
