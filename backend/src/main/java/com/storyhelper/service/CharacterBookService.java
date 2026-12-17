package com.storyhelper.service;

import com.storyhelper.model.Book;
import com.storyhelper.model.Character;
import com.storyhelper.model.CharacterBook;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.CharacterBookRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class CharacterBookService {

    private final CharacterRepository characterRepository;
    private final BookRepository bookRepository;
    private final CharacterBookRepository characterBookRepository;
    private final CharacterAssociationValidator associationValidator;

    /**
     * Associate a character with a book.
     */
    @Transactional
    public Mono<CharacterBook> associateCharacterToBook(Long characterId, Long bookId) {
        Mono<Character> characterMono = characterRepository.findById(characterId)
            .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Character not found with id: " + characterId)));

        Mono<Book> bookMono = bookRepository.findById(bookId)
            .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                "Book not found with id: " + bookId)));

        return Mono.zip(characterMono, bookMono)
            .flatMap(tuple -> associationValidator.validateCharacterBookAssociation(tuple.getT1(), tuple.getT2()))
            .then(characterBookRepository.countByCharacterIdAndBookId(characterId, bookId))
            .flatMap(count -> {
                if (count > 0) {
                return Mono.error(new ResponseStatusException(HttpStatus.CONFLICT,
                    "Character is already associated with this book"));
                }
                CharacterBook characterBook = new CharacterBook();
                characterBook.setCharacterId(characterId);
                characterBook.setBookId(bookId);
                characterBook.setCreatedAt(LocalDateTime.now());
                return characterBookRepository.save(characterBook);
            });
    }

    /**
     * Remove a character-book association.
     */
    @Transactional
    public Mono<Void> disassociateCharacterFromBook(Long characterId, Long bookId) {
        return characterBookRepository.countByCharacterId(characterId)
                .flatMap(count -> {
                    if (count <= 1) {
                        return Mono.error(new ResponseStatusException(HttpStatus.CONFLICT,
                                "Character must remain associated with at least one book"));
                    }
                    return characterBookRepository.deleteByCharacterIdAndBookId(characterId, bookId);
                });
    }

    /**
     * Get the count of book associations for a character.
     */
    public Mono<Long> getCharacterBookAssociationCount(Long characterId) {
        return characterBookRepository.countByCharacterId(characterId);
    }
}
