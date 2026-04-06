package com.storyhelper.controller;

import com.storyhelper.dto.CharacterResponse;
import com.storyhelper.service.CharacterService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/api/series/{seriesId}/characters")
@RequiredArgsConstructor
@CrossOrigin(origins = "http://localhost:5173")
public class SeriesCharacterController {

    private final CharacterService characterService;

    @GetMapping
    public Flux<CharacterResponse> getSeriesCharacters(@PathVariable Long seriesId) {
        return characterService.getCharactersBySeries(seriesId);
    }
}
