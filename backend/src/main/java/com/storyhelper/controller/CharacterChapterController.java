package com.storyhelper.controller;

import com.storyhelper.model.CharacterChapter;
import com.storyhelper.service.CharacterChapterService;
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
@RequestMapping("/api/characters/{charId}/chapters")
@RequiredArgsConstructor
@CrossOrigin(origins = "http://localhost:5173")
public class CharacterChapterController {

    private final CharacterChapterService characterChapterService;

    @PostMapping("/{chapterId}")
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<CharacterChapter> associateCharacterToChapter(
            @PathVariable("charId") Long characterId,
            @PathVariable Long chapterId) {
        return characterChapterService.associateCharacterToChapter(characterId, chapterId);
    }

    @DeleteMapping("/{chapterId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> disassociateCharacterFromChapter(
            @PathVariable("charId") Long characterId,
            @PathVariable Long chapterId) {
        return characterChapterService.disassociateCharacterFromChapter(characterId, chapterId);
    }
}
