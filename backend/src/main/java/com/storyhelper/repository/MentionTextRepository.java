package com.storyhelper.repository;

import com.storyhelper.dto.MentionSourceType;
import com.storyhelper.model.ElementMention;
import com.storyhelper.service.MentionParser;
import com.storyhelper.service.MentionParser.MentionToken;
import com.storyhelper.service.MentionResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The texts that can hold mentions, wherever they're stored, and the {@code element_mentions} rows
 * that index them. When an element is renamed, its mentions that show its old name are given the
 * new one here.
 */
@Repository
@RequiredArgsConstructor
public class MentionTextRepository {

    /** A text that can hold mentions: whose it is. */
    public record Source(MentionSourceType type, Long id) {
    }

    private final DatabaseClient db;
    private final MentionParser parser;
    private final ElementMentionRepository mentions;

    /** The table and column a source's text is in. */
    private static String[] column(MentionSourceType type) {
        return switch (type) {
            case SERIES -> new String[]{"series", "description"};
            case SERIES_SETTING -> new String[]{"series", "setting"};
            case BOOK -> new String[]{"books", "description"};
            case CHAPTER -> new String[]{"chapters", "description"};
            default -> new String[]{"story_elements", "description"};
        };
    }

    /** The source's text; empty when it has none or no longer exists. */
    public Mono<String> read(Source source) {
        String[] column = column(source.type());
        return db.sql("SELECT " + column[1] + " FROM " + column[0] + " WHERE id = :id")
                .bind("id", source.id())
                .map(row -> Optional.ofNullable(row.get(0, String.class)))
                .one()
                .flatMap(Mono::justOrEmpty);
    }

    /** Stores the source's text, leaving its updated_at alone. */
    public Mono<Void> write(Source source, String text) {
        String[] column = column(source.type());
        DatabaseClient.GenericExecuteSpec spec = db.sql("UPDATE " + column[0] + " SET " + column[1] + " = :text WHERE id = :id")
                .bind("id", source.id());
        return Bind.nullable(spec, "text", text, String.class).fetch().rowsUpdated().then();
    }

    /**
     * Rebuilds the source's rows from its text: one per mention of an element that exists, with the
     * mention's text and where it is.
     */
    public Mono<Void> replaceRows(Source source, String text) {
        List<MentionToken> tokens = parser.parseTokens(text).stream().filter(MentionToken::hasId).toList();
        Set<Long> ids = new HashSet<>(tokens.stream().map(MentionToken::elementId).toList());
        LocalDateTime now = LocalDateTime.now();
        return existing(ids)
                .flatMap(found -> mentions.deleteBySourceTypeAndSourceId(source.type().name(), source.id())
                        .thenMany(mentions.saveAll(tokens.stream()
                                .filter(token -> found.contains(token.elementId()))
                                .map(token -> ElementMention.builder()
                                        .sourceType(source.type().name())
                                        .sourceId(source.id())
                                        .targetElementId(token.elementId())
                                        .mentionText(token.value())
                                        .startOffset(token.startOffset())
                                        .endOffset(token.endOffset())
                                        .createdAt(now)
                                        .updatedAt(now)
                                        .build())
                                .toList()))
                        .then());
    }

    /** Which of the ids name an element. */
    public Mono<Set<Long>> existing(Set<Long> ids) {
        if (ids.isEmpty()) {
            return Mono.just(Set.of());
        }
        return db.sql("SELECT id FROM story_elements WHERE id IN (:ids)")
                .bind("ids", ids)
                .map(row -> row.get(0, Long.class))
                .all()
                .collect(Collectors.toSet());
    }

    /**
     * The element was renamed: in every text that mentions it, mentions of it showing the old name
     * (ignoring case and extra spaces) now show the new one. Mentions with their own text keep it.
     */
    public Mono<Void> renamed(Long elementId, String oldName, String newName) {
        if (oldName == null || newName == null || oldName.equals(newName)) {
            return Mono.empty();
        }
        String old = MentionResolver.normalize(oldName);
        return db.sql("SELECT DISTINCT source_type, source_id FROM element_mentions WHERE target_element_id = :id")
                .bind("id", elementId)
                .map(row -> new Source(MentionSourceType.valueOf(row.get("source_type", String.class)),
                        row.get("source_id", Long.class)))
                .all()
                .collectList()
                .flatMapMany(Flux::fromIterable)
                .concatMap(source -> read(source).flatMap(text -> {
                    String next = relabel(text, elementId, old, newName);
                    return next.equals(text) ? Mono.<Void>empty() : write(source, next).then(replaceRows(source, next));
                }))
                .then();
    }

    private String relabel(String text, Long elementId, String oldName, String newName) {
        StringBuilder result = new StringBuilder();
        int cursor = 0;
        for (MentionToken token : parser.parseTokens(text)) {
            if (elementId.equals(token.elementId()) && MentionResolver.normalize(token.value()).equals(oldName)) {
                result.append(text, cursor, token.startOffset()).append(MentionParser.format(newName, elementId));
                cursor = token.endOffset();
            }
        }
        return result.append(text.substring(cursor)).toString();
    }
}
