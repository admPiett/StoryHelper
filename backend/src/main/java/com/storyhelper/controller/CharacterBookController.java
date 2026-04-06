package com.storyhelper.controller;

import com.storyhelper.model.CharacterBook;
import com.storyhelper.service.CharacterBookService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/characters/{charId}/books")
@RequiredArgsConstructor
@CrossOrigin(origins = "http://localhost:5173")
public class CharacterBookController {

    private final CharacterBookService characterBookService;

    @PostMapping("/{bookId}")
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<CharacterBook> associateCharacterToBook(
            @PathVariable("charId") Long characterId,
            @PathVariable Long bookId) {
        return characterBookService.associateCharacterToBook(characterId, bookId);
    }

    @DeleteMapping("/{bookId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> disassociateCharacterFromBook(
            @PathVariable("charId") Long characterId,
            @PathVariable Long bookId) {
        return characterBookService.disassociateCharacterFromBook(characterId, bookId);
    }
}
