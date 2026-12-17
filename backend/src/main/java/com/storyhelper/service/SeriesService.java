package com.storyhelper.service;

import com.storyhelper.dto.SeriesNavigationInfo;
import com.storyhelper.dto.MentionSourceType;
import com.storyhelper.model.Book;
import com.storyhelper.model.Series;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.SeriesRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class SeriesService {

    private final SeriesRepository seriesRepository;
    private final BookRepository bookRepository;
    private final MentionService mentionService;

    /**
     * Get all active (non-deleted) series with computed navigation info.
     */
    public Flux<SeriesNavigationInfo> getActiveSeriesForNavigation() {
        return seriesRepository.findAllActive()
                .flatMap(this::enrichSeriesWithNavigationInfo);
    }

    /**
     * Get a specific series with navigation info.
     */
    public Mono<SeriesNavigationInfo> getSeriesNavigationInfo(Long seriesId) {
        return seriesRepository.findById(seriesId)
                .flatMap(series -> {
                    if (Boolean.TRUE.equals(series.getIsDeleted())) {
                        return Mono.error(new IllegalArgumentException("Series is deleted"));
                    }
                    return enrichSeriesWithNavigationInfo(series);
                });
    }

    /**
     * Create a new active series.
     */
    @Transactional
    public Mono<Series> createSeries(String title, String description) {
        String normalizedTitle = title == null ? "" : title.trim();
        if (normalizedTitle.isBlank()) {
            return Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Series title is required"));
        }

        return seriesRepository.countByNormalizedTitle(normalizedTitle)
                .flatMap(count -> {
                    if (count > 0) {
                        return Mono.error(new ResponseStatusException(HttpStatus.CONFLICT,
                                "Series title already exists"));
                    }

                    Series series = new Series();
                    series.setTitle(normalizedTitle);
                    series.setDescription(description == null ? null : description.trim());
                    series.setIsDeleted(false);
                    LocalDateTime now = LocalDateTime.now();
                    series.setCreatedAt(now);
                    series.setUpdatedAt(now);
                    return seriesRepository.save(series);
                });
    }

    /**
     * Update a series.
     */
    @Transactional
    public Mono<Series> updateSeries(Long seriesId, String title, String description) {
        return seriesRepository.findById(seriesId)
                .flatMap(series -> {
                    if (Boolean.TRUE.equals(series.getIsDeleted())) {
                        return Mono.error(new IllegalArgumentException("Cannot update deleted series"));
                    }
                    series.setTitle(title);
                    series.setDescription(description);
                    series.setUpdatedAt(LocalDateTime.now());
                        return seriesRepository.save(series)
                            .flatMap(saved -> mentionService
                                .replaceSourceMentions(MentionSourceType.SERIES, saved.getId(), saved.getDescription())
                                .thenReturn(saved));
                });
    }

    /**
     * Soft-delete a series. Child records remain intact.
     */
    @Transactional
    public Mono<Series> deleteSeries(Long seriesId) {
        return seriesRepository.findById(seriesId)
                .flatMap(series -> {
                    series.setIsDeleted(true);
                    series.setDeletedAt(LocalDateTime.now());
                    series.setUpdatedAt(LocalDateTime.now());
                    return seriesRepository.save(series);
                });
    }

    /**
     * Get a series by ID (active only).
     */
    public Mono<Series> getActiveSeries(Long seriesId) {
        return seriesRepository.findById(seriesId)
                .flatMap(series -> {
                    if (Boolean.TRUE.equals(series.getIsDeleted())) {
                        return Mono.empty();
                    }
                    return Mono.just(series);
                });
    }

    /**
     * Enrich a series with navigation metadata (book count, default book ID, next step).
     */
    private Mono<SeriesNavigationInfo> enrichSeriesWithNavigationInfo(Series series) {
        return bookRepository.countBySeriesId(series.getId())
                .flatMap(bookCount -> {
                    SeriesNavigationInfo info = new SeriesNavigationInfo();
                    info.setSeriesId(series.getId());
                    info.setTitle(series.getTitle());
                    info.setBookCount(Math.toIntExact(bookCount));

                    if (bookCount == 1) {
                        // Single-book series: go directly to the book
                        return bookRepository.findFirstBySeriesId(series.getId())
                                .map(book -> {
                                    info.setDefaultBookId(book.getId());
                                    info.setNextStep(SeriesNavigationInfo.NavigationNextStep.BOOK_DIRECT);
                                    return info;
                                });
                    } else if (bookCount > 1) {
                        // Multi-book series: show book selection first
                        info.setNextStep(SeriesNavigationInfo.NavigationNextStep.BOOK_SELECT);
                        return Mono.just(info);
                    } else {
                        // No books: still show selection interface but indicate empty state
                        info.setNextStep(SeriesNavigationInfo.NavigationNextStep.BOOK_SELECT);
                        return Mono.just(info);
                    }
                });
    }
}
