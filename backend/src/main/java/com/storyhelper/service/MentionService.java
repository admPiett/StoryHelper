package com.storyhelper.service;

import com.storyhelper.dto.ElementLookup;
import com.storyhelper.dto.MentionReference;
import com.storyhelper.dto.MentionSourceType;
import com.storyhelper.dto.MentionSuggestionResponse;
import com.storyhelper.exception.MentionAmbiguityException;
import com.storyhelper.model.ElementMention;
import com.storyhelper.model.StoryElement;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.ChapterRepository;
import com.storyhelper.repository.ElementMentionRepository;
import com.storyhelper.repository.MentionTextRepository;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.repository.StoryElementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * {{text|id}} mentions in descriptions: suggestions while typing, saving a description's mentions,
 * and where an element is mentioned. A mention can point at an element of any kind. A mention written
 * by name, {{Name}}, gets its id when saved; {@link MentionResolver} finds which element it names.
 */
@Service
@RequiredArgsConstructor
public class MentionService {

    private static final int SUGGESTIONS = 10;
    private static final int LOOKUP_LIMIT = 200;

    private final MentionParser mentionParser;
    private final MentionResolver resolver;
    private final StoryElementRepository elements;
    private final ElementMentionRepository mentionRepository;
    private final SeriesRepository seriesRepository;
    private final BookRepository bookRepository;
    private final ChapterRepository chapterRepository;
    private final MentionTextRepository texts;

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

    /** A description as it's stored, with every mention's id, and its mentions of elements that exist. */
    public record Prepared(String text, List<ElementMention> mentions) {
    }

    /**
     * The description as it would be stored, and its mentions. A mention by name gets the id of the
     * element it names: 400 if it names nothing, 409 if it names more than one. A mention with an id
     * keeps it, and gets the element's name if it has no text; one whose element is gone is kept.
     */
    public Mono<Prepared> resolveMentions(MentionSourceType sourceType, Long sourceId, String description) {
        if (description == null) {
            return Mono.just(new Prepared(null, List.of()));
        }
        List<MentionParser.MentionToken> tokens = mentionParser.parseTokens(description);
        List<MentionParser.MentionToken> byName = tokens.stream().filter(token -> !token.hasId()).toList();
        Set<Long> ids = tokens.stream().filter(MentionParser.MentionToken::hasId)
                .map(MentionParser.MentionToken::elementId).collect(Collectors.toSet());
        Mono<Map<Long, StoryElement>> known = ids.isEmpty() ? Mono.just(Map.of())
                : elements.findAllById(ids).collectMap(StoryElement::id);
        return known.flatMap(found -> resolver.resolve(sourceType, sourceId, byName)
                .map(matches -> prepare(sourceType, sourceId, description, tokens, found, matches)));
    }

    /**
     * Saves the description's mentions in place of the ones it had, and stores the description with
     * every mention's id. Gives the stored description; empty when it's null.
     */
    @Transactional
    public Mono<String> replaceSourceMentions(MentionSourceType sourceType, Long sourceId, String description) {
        MentionTextRepository.Source source = new MentionTextRepository.Source(sourceType, sourceId);
        return resolveMentions(sourceType, sourceId, description)
                .flatMap(prepared -> (Objects.equals(prepared.text(), description) ? Mono.<Void>empty()
                        : texts.write(source, prepared.text()))
                        .then(mentionRepository.deleteBySourceTypeAndSourceId(sourceType.name(), sourceId))
                        .thenMany(mentionRepository.saveAll(prepared.mentions()))
                        .then(Mono.justOrEmpty(prepared.text())));
    }

    /** The elements with the given ids, for showing mentions of them; ids that name nothing are left out. */
    public Mono<List<ElementLookup>> lookup(List<Long> ids) {
        List<Long> wanted = ids == null ? List.of() : ids.stream().filter(Objects::nonNull).distinct().toList();
        if (wanted.size() > LOOKUP_LIMIT) {
            return Mono.error(new IllegalArgumentException("At most " + LOOKUP_LIMIT + " elements can be looked up at once"));
        }
        return elements.findAllById(wanted)
                .map(element -> new ElementLookup(element.id(), element.kind(), element.name()))
                .collectList();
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

    private static Prepared prepare(MentionSourceType sourceType, Long sourceId, String description,
                                    List<MentionParser.MentionToken> tokens, Map<Long, StoryElement> found,
                                    List<MentionResolver.Match> byName) {
        StringBuilder text = new StringBuilder();
        List<ElementMention> mentions = new ArrayList<>();
        Iterator<MentionResolver.Match> matches = byName.iterator();
        LocalDateTime now = LocalDateTime.now();
        int cursor = 0;
        for (MentionParser.MentionToken token : tokens) {
            text.append(description, cursor, token.startOffset());
            cursor = token.endOffset();
            String shown = token.value();
            StoryElement element;
            if (token.hasId()) {
                element = found.get(token.elementId());
                if (element != null && shown.isEmpty()) {
                    shown = element.name();
                }
            } else {
                element = named(matches.next());
            }
            Long elementId = element != null ? element.id() : token.elementId();
            int start = text.length();
            text.append(MentionParser.format(shown, elementId));
            if (element != null) {
                mentions.add(ElementMention.builder()
                        .sourceType(sourceType.name())
                        .sourceId(sourceId)
                        .targetElementId(element.id())
                        .mentionText(shown)
                        .startOffset(start)
                        .endOffset(text.length())
                        .createdAt(now)
                        .updatedAt(now)
                        .build());
            }
        }
        text.append(description.substring(cursor));
        return new Prepared(text.toString(), mentions);
    }

    /** The element a mention by name names: 409 for several, 400 for none. */
    private static StoryElement named(MentionResolver.Match match) {
        String name = match.token().value();
        if (match.ambiguous()) {
            throw new MentionAmbiguityException("More than one element is called \"" + name
                    + "\", and not just one of them is in this series: rename one to mention it");
        }
        if (!match.found()) {
            throw new IllegalArgumentException("Nothing is called \"" + name + "\": a {{mention}} must name a character, location, event, object or organization");
        }
        return match.element();
    }
}
