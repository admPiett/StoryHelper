package com.storyhelper.service;

import com.storyhelper.dto.MentionSourceType;
import com.storyhelper.model.StoryElement;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.ChapterRepository;
import com.storyhelper.repository.ElementSeriesRepository;
import com.storyhelper.repository.StoryElementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Finds the element a {{Name}} mention points at, of any kind, by its name (ignoring case and extra
 * spaces). It looks among the elements in the description's own series first, then among every
 * element. Two matches at the same step make the mention ambiguous.
 */
@Component
@RequiredArgsConstructor
public class MentionResolver {

    /**
     * What a mention points at: one element, or none, in which case ambiguous says whether that's
     * because several elements have the name.
     */
    public record Match(MentionParser.MentionToken token, StoryElement element, boolean ambiguous) {
        public boolean found() {
            return element != null;
        }
    }

    private final StoryElementRepository elements;
    private final ElementSeriesRepository seriesLinks;
    private final BookRepository bookRepository;
    private final ChapterRepository chapterRepository;

    /** Matches each token, in order, as seen from the source's series. */
    public Mono<List<Match>> resolve(MentionSourceType sourceType, Long sourceId, List<MentionParser.MentionToken> tokens) {
        if (tokens.isEmpty()) {
            return Mono.just(List.of());
        }
        Set<String> names = tokens.stream().map(token -> normalize(token.value())).collect(Collectors.toSet());
        return sourceSeries(sourceType, sourceId)
                .flatMap(ownSeries -> elements.findByLowerNames(names).collectList()
                        .flatMap(candidates -> seriesLinks.findSeriesIds(candidates.stream().map(StoryElement::id).toList())
                                .map(seriesByElement -> tokens.stream()
                                        .map(token -> match(token, candidates, seriesByElement, ownSeries))
                                        .toList())));
    }

    /**
     * The series a description belongs to: the series itself, a book's or chapter's series, or the
     * series an element is in. None when the source isn't known yet, so every element is looked at once.
     */
    public Mono<Set<Long>> sourceSeries(MentionSourceType sourceType, Long sourceId) {
        if (sourceType == null || sourceId == null) {
            return Mono.just(Set.of());
        }
        Mono<Set<Long>> series = switch (sourceType) {
            case SERIES, SERIES_SETTING -> Mono.just(Set.of(sourceId));
            case BOOK -> bookRepository.findById(sourceId).map(book -> Set.of(book.getSeriesId()));
            case CHAPTER -> chapterRepository.findById(sourceId)
                    .flatMap(chapter -> bookRepository.findById(chapter.getBookId()))
                    .map(book -> Set.of(book.getSeriesId()));
            default -> seriesLinks.findSeriesIds(sourceId).collect(Collectors.toSet());
        };
        return series.defaultIfEmpty(Set.of());
    }

    private static Match match(MentionParser.MentionToken token, List<StoryElement> candidates,
                               Map<Long, List<Long>> seriesByElement, Collection<Long> ownSeries) {
        String name = normalize(token.value());
        List<StoryElement> named = candidates.stream().filter(candidate -> normalize(candidate.name()).equals(name)).toList();
        List<StoryElement> own = named.stream()
                .filter(candidate -> !Collections.disjoint(seriesByElement.getOrDefault(candidate.id(), List.of()), ownSeries))
                .toList();
        List<StoryElement> step = own.isEmpty() ? named : own;
        return step.size() == 1
                ? new Match(token, step.get(0), false)
                : new Match(token, null, step.size() > 1);
    }

    /** A name as mentions compare it: trimmed, single-spaced and in lower case. */
    public static String normalize(String name) {
        return name == null ? "" : name.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
