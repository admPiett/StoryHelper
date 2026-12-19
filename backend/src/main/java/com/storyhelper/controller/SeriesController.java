package com.storyhelper.controller;

import com.storyhelper.dto.SeriesDetailResponse;
import com.storyhelper.dto.SeriesNavigationInfo;
import com.storyhelper.dto.SeriesRequest;
import com.storyhelper.model.Series;
import com.storyhelper.service.SeriesService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/series")
@RequiredArgsConstructor
@CrossOrigin(origins = "http://localhost:5173")
public class SeriesController {

    private final SeriesService seriesService;

    @GetMapping
    public Flux<SeriesNavigationInfo> getActiveSeries() {
        return seriesService.getActiveSeriesForNavigation();
    }

    @GetMapping("/{id}")
    public Mono<SeriesNavigationInfo> getSeriesById(@PathVariable Long id) {
        return seriesService.getSeriesNavigationInfo(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<Series> createSeries(@Valid @RequestBody SeriesRequest request) {
        return seriesService.createSeries(request.getTitle(), request.getDescription(), request.getSetting());
    }

    /** The series with its description and setting. */
    @GetMapping("/{id}/details")
    public Mono<SeriesDetailResponse> getSeriesDetail(@PathVariable Long id) {
        return seriesService.getSeriesDetail(id);
    }

    /** Replace the series' title, description and setting. */
    @PutMapping("/{id}")
    public Mono<SeriesDetailResponse> updateSeries(@PathVariable Long id, @Valid @RequestBody SeriesRequest request) {
        return seriesService.updateSeries(id, request.getTitle(), request.getDescription(), request.getSetting());
    }
}
