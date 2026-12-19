package com.storyhelper.service;

import com.storyhelper.dto.MentionReference;
import com.storyhelper.dto.MentionSourceType;
import com.storyhelper.dto.MentionSuggestionResponse;
import com.storyhelper.exception.MentionAmbiguityException;
import com.storyhelper.model.ElementMention;
import com.storyhelper.model.StoryElement;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.ChapterRepository;
import com.storyhelper.repository.ElementMentionRepository;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.repository.StoryElementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * {{Name}} mentions in descriptions: suggestions while typing, saving a description's mentions, and
 * where an element is mentioned. A mention can name an element of any kind; {@link MentionResolver}
 * finds which.
 */
@Service
@RequiredArgsConstructor
public class MentionService {

    private static final int SUGGESTIONS = 10;

    private final MentionParser mentionParser;
    private final MentionResolver resolver;
    private final StoryElementRepository elements;
    private final ElementMentionRepository mentionRepository;
    private final SeriesRepository seriesRepository;
    private final BookRepository bookRepository;
    private final ChapterRepository chapterRepository;

    /**
     * Elements whose names contain the text, for the description of the given source: those in its
     * own series first, then by name.
     */
    public Flux<MentionSuggestionResponse> getSuggestions(String query, MentionSourceType sourceType, Long sourceId) {
        String text = query == null ? "" : query.trim();
        return resolver.sourceSeries(sourceType, sourceId)
                .flatMapMany(series -> elements.findForSuggestions(text, series, SUGGESTIONS))
                .map(element -> new MentionSuggestionResponse(element.id(), element.kind(), element.name(), element.type()));
    }

    /**
     * The mentions in a description, each pointing at the element it names. 400 for a mention that
     * names nothing, 409 for one that names more than one element.
     */
    public Mono<List<ElementMention>> resolveMentions(MentionSourceType sourceType, Long sourceId, String description) {
        return resolver.resolve(sourceType, sourceId, mentionParser.parseTokens(description))
                .map(matches -> matches.stream().map(match -> toMention(sourceType, sourceId, match)).toList());
    }

    /** Saves the description's mentions in place of the ones it had. */
    @Transactional
    public Mono<List<ElementMention>> replaceSourceMentions(MentionSourceType sourceType, Long sourceId, String description) {
        return resolveMentions(sourceType, sourceId, description)
                .flatMap(resolved -> mentionRepository
                        .deleteBySourceTypeAndSourceId(sourceType.name(), sourceId)
                        .thenMany(mentionRepository.saveAll(resolved))
                        .collectList());
    }

    /**
     * Where an element is mentioned: one entry per description, by kind of source and then title.
     * Descriptions that no longer exist are left out.
     */
    public Mono<List<MentionReference>> references(Long elementId) {
        return mentionRepository.findByTargetElementId(elementId)
                .collectList()
                .flatMap(mentions -> {
                    Map<String, ElementMention> bySource = mentions.stream().collect(Collectors.toMap(
                            mention -> mention.getSourceType() + ":" + mention.getSourceId(), Function.identity(),
                            (first, second) -> first, LinkedHashMap::new));
                    return Flux.fromIterable(bySource.values())
                            .concatMap(this::toReference)
                            .collectSortedList(Comparator.comparing((MentionReference ref) -> ref.sourceType().ordinal())
                                    .thenComparing(MentionReference::sourceTitle, String.CASE_INSENSITIVE_ORDER));
                });
    }

    private Mono<MentionReference> toReference(ElementMention mention) {
        MentionSourceType sourceType = MentionSourceType.valueOf(mention.getSourceType());
        Long sourceId = mention.getSourceId();
        Mono<String> title = switch (sourceType) {
            case SERIES, SERIES_SETTING -> seriesRepository.findById(sourceId).map(series -> series.getTitle());
            case BOOK -> bookRepository.findById(sourceId).map(book -> book.getTitle());
            case CHAPTER -> chapterRepository.findById(sourceId).map(chapter -> chapter.getTitle());
            default -> elements.findById(sourceId)
                    .filter(element -> sourceType.elementKind().filter(kind -> kind == element.kind()).isPresent())
                    .map(StoryElement::name);
        };
        return title.map(sourceTitle -> new MentionReference(sourceType, sourceId, sourceTitle, mention.getMentionText()));
    }

    private static ElementMention toMention(MentionSourceType sourceType, Long sourceId, MentionResolver.Match match) {
        String name = match.token().value();
        if (match.ambiguous()) {
            throw new MentionAmbiguityException("More than one element is called \"" + name
                    + "\", and not just one of them is in this series: rename one to mention it");
        }
        if (!match.found()) {
            throw new IllegalArgumentException("Nothing is called \"" + name + "\": a {{mention}} must name a character, location, event, object or organization");
        }
        LocalDateTime now = LocalDateTime.now();
        return ElementMention.builder()
                .sourceType(sourceType.name())
                .sourceId(sourceId)
                .targetElementId(match.element().id())
                .mentionText(name)
                .startOffset(match.token().startOffset())
                .endOffset(match.token().endOffset())
                .createdAt(now)
                .updatedAt(now)
                .build();
    }
}
