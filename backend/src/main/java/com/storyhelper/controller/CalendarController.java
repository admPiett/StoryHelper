package com.storyhelper.controller;

import com.storyhelper.dto.CalendarDtos.CalendarRequest;
import com.storyhelper.dto.CalendarDtos.CalendarResponse;
import com.storyhelper.service.CalendarService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Custom calendars for reading a series' day numbers as dates. A series has at most one for now. */
@RestController
@RequiredArgsConstructor
@CrossOrigin(origins = "http://localhost:5173")
public class CalendarController {

    private final CalendarService calendarService;

    @GetMapping("/api/series/{seriesId}/calendars")
    public Flux<CalendarResponse> list(@PathVariable Long seriesId) {
        return calendarService.list(seriesId);
    }

    @PostMapping("/api/series/{seriesId}/calendars")
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<CalendarResponse> create(@PathVariable Long seriesId, @RequestBody CalendarRequest request) {
        return calendarService.create(seriesId, request);
    }

    @GetMapping("/api/calendars/{id}")
    public Mono<CalendarResponse> get(@PathVariable Long id) {
        return calendarService.get(id);
    }

    @PutMapping("/api/calendars/{id}")
    public Mono<CalendarResponse> update(@PathVariable Long id, @RequestBody CalendarRequest request) {
        return calendarService.update(id, request);
    }

    @DeleteMapping("/api/calendars/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> delete(@PathVariable Long id) {
        return calendarService.delete(id);
    }
}
