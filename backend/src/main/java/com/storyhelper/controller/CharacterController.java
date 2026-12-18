package com.storyhelper.controller;

import com.storyhelper.dto.CharacterRequest;
import com.storyhelper.dto.MentionReference;
import com.storyhelper.dto.CharacterResponse;
import com.storyhelper.dto.RelationshipChangeRequest;
import com.storyhelper.dto.RelationshipRequest;
import com.storyhelper.service.CharacterService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/characters")
@RequiredArgsConstructor
@CrossOrigin(origins = "http://localhost:5173")
public class CharacterController {

    private final CharacterService characterService;

    @GetMapping
    public Flux<CharacterResponse> getAllCharacters(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long seriesId) {
        if (seriesId != null) {
            return characterService.getCharactersBySeries(seriesId);
        }
        if (search != null && !search.isBlank()) {
            return characterService.searchCharacters(search);
        }
        return characterService.getAllCharacters();
    }

    @GetMapping("/{id}")
    public Mono<CharacterResponse> getCharacterById(@PathVariable Long id) {
        return characterService.getCharacterById(id);
    }

    @GetMapping("/by-book/{bookId}")
    public Flux<CharacterResponse> getCharactersByBook(@PathVariable Long bookId) {
        return characterService.getCharactersByBook(bookId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<CharacterResponse> createCharacter(@Valid @RequestBody CharacterRequest request) {
        return characterService.createCharacter(request);
    }

    @PutMapping("/{id}")
    public Mono<CharacterResponse> updateCharacter(
            @PathVariable Long id,
            @Valid @RequestBody CharacterRequest request) {
        return characterService.updateCharacter(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> deleteCharacter(@PathVariable Long id) {
        return characterService.deleteCharacter(id);
    }

    @PostMapping("/{id}/relationships")
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<CharacterResponse> addRelationship(
            @PathVariable Long id,
            @Valid @RequestBody RelationshipRequest request) {
        return characterService.addRelationship(id, request);
    }

    @PutMapping("/relationships/{relationshipId}")
    public Mono<CharacterResponse> updateRelationship(
            @PathVariable Long relationshipId,
            @Valid @RequestBody RelationshipChangeRequest request) {
        return characterService.updateRelationship(relationshipId, request);
    }

    @DeleteMapping("/relationships/{relationshipId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> removeRelationship(@PathVariable Long relationshipId) {
        return characterService.removeRelationship(relationshipId);
    }
}
