package com.storyhelper.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.storyhelper.dto.DocumentDtos.DraftResponse;
import com.storyhelper.dto.DocumentDtos.VersionResponse;
import com.storyhelper.dto.DocumentDtos.VersionSummary;
import com.storyhelper.dto.DocumentSummary;
import com.storyhelper.model.DocumentKind;
import com.storyhelper.model.DocumentOwner;
import com.storyhelper.repository.DocumentStore;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The outlines of chapters and books, and the text of chapters. Each has one working draft,
 * overwritten on every save, and a list of versions that are only ever created when the user
 * explicitly saves a new version.
 *
 * <p>An outline is stored as a JSON array of {@code {id, text, depth}} items (a flat list where depth
 * gives the nesting); text is the editor's HTML.
 */
@Service
@RequiredArgsConstructor
public class StoryDocumentService {

    static final int MAX_CONTENT_LENGTH = 5_000_000;
    static final int MAX_OUTLINE_ITEMS = 2_000;
    static final int MAX_OUTLINE_DEPTH = 8;
    static final int MAX_LABEL_LENGTH = 255;

    private static final Pattern TAG = Pattern.compile("<[^>]*>");
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]");

    private final DocumentStore store;
    private final ObjectMapper objectMapper;

    public Mono<DraftResponse> getDraft(DocumentOwner owner, Long ownerId, DocumentKind kind) {
        return requireOwner(owner, ownerId, kind)
                .then(store.findDraft(owner, ownerId, kind))
                .map(draft -> toDraft(kind, draft))
                .defaultIfEmpty(new DraftResponse(kind.name(), emptyContent(kind), 0, null));
    }

    @Transactional
    public Mono<DraftResponse> saveDraft(DocumentOwner owner, Long ownerId, DocumentKind kind, String content) {
        return Mono.defer(() -> {
            String checked = validate(kind, content);
            int words = countWords(kind, checked);
            return requireOwner(owner, ownerId, kind)
                    .then(store.saveDraft(owner, ownerId, kind, checked, words))
                    .map(draft -> toDraft(kind, draft));
        });
    }

    /** Saves the content as the draft and as the next version, together. */
    @Transactional
    public Mono<VersionSummary> saveVersion(DocumentOwner owner, Long ownerId, DocumentKind kind, String content, String label) {
        return Mono.defer(() -> {
            String cleanLabel = label == null || label.isBlank() ? null : label.trim();
            if (cleanLabel != null && cleanLabel.length() > MAX_LABEL_LENGTH) {
                return badRequest("Version label must be at most " + MAX_LABEL_LENGTH + " characters");
            }
            return saveDraft(owner, ownerId, kind, content)
                    .flatMap(draft -> store.insertVersion(owner, ownerId, kind, cleanLabel, draft.content(), draft.wordCount()))
                    .map(StoryDocumentService::toSummary);
        });
    }

    public Mono<List<VersionSummary>> listVersions(DocumentOwner owner, Long ownerId, DocumentKind kind) {
        return requireOwner(owner, ownerId, kind)
                .thenMany(store.listVersions(owner, ownerId, kind))
                .map(StoryDocumentService::toSummary)
                .collectList();
    }

    public Mono<VersionResponse> getVersion(DocumentOwner owner, Long ownerId, DocumentKind kind, Long versionId) {
        return findVersion(owner, ownerId, kind, versionId)
                .map(v -> new VersionResponse(v.id(), kind.name(), v.versionNumber(), v.label(), v.content(), v.wordCount(), v.createdAt()));
    }

    /** Replaces the draft with a saved version. The version list is left as it is. */
    @Transactional
    public Mono<DraftResponse> restoreVersion(DocumentOwner owner, Long ownerId, DocumentKind kind, Long versionId) {
        return findVersion(owner, ownerId, kind, versionId)
                .flatMap(version -> saveDraft(owner, ownerId, kind, version.content()));
    }

    /** Word count, last save and number of versions, for overview pages. */
    public Mono<DocumentSummary> summary(DocumentOwner owner, Long ownerId, DocumentKind kind) {
        return Mono.zip(
                store.findDraft(owner, ownerId, kind).map(Optional::of).defaultIfEmpty(Optional.empty()),
                store.countVersions(owner, ownerId, kind))
                .map(t -> new DocumentSummary(
                        t.getT1().map(DocumentStore.Draft::wordCount).orElse(0),
                        t.getT1().map(DocumentStore.Draft::updatedAt).orElse(null),
                        t.getT2()));
    }

    // --- Validation and word counts ---

    private String validate(DocumentKind kind, String content) {
        String value = content == null ? emptyContent(kind) : content;
        if (value.length() > MAX_CONTENT_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "That's too long to save (over 5 million characters)");
        }
        if (kind == DocumentKind.OUTLINE) {
            readOutline(value);
        }
        return value;
    }

    /** Checks the outline's shape and returns its items. */
    private JsonNode readOutline(String content) {
        JsonNode items;
        try {
            items = objectMapper.readTree(content);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The outline isn't valid JSON");
        }
        if (items == null || !items.isArray()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The outline must be a list of items");
        }
        if (items.size() > MAX_OUTLINE_ITEMS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An outline can have at most " + MAX_OUTLINE_ITEMS + " items");
        }
        for (JsonNode item : items) {
            if (!item.isObject() || !item.path("text").isTextual() || !item.path("depth").canConvertToInt()
                    || item.path("depth").asInt() < 0 || item.path("depth").asInt() > MAX_OUTLINE_DEPTH) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Each outline item needs text and a depth from 0 to " + MAX_OUTLINE_DEPTH);
            }
        }
        return items;
    }

    int countWords(DocumentKind kind, String content) {
        if (kind == DocumentKind.OUTLINE) {
            int words = 0;
            for (JsonNode item : readOutline(content)) {
                words += countPlainWords(item.path("text").asText());
            }
            return words;
        }
        String plain = TAG.matcher(content).replaceAll(" ").replace("&nbsp;", " ");
        return countPlainWords(plain);
    }

    private static int countPlainWords(String text) {
        int words = 0;
        for (String token : text.trim().split("\\s+")) {
            if (WORD.matcher(token).find()) {
                words++;
            }
        }
        return words;
    }

    // --- Helpers ---

    private Mono<DocumentStore.Version> findVersion(DocumentOwner owner, Long ownerId, DocumentKind kind, Long versionId) {
        return requireOwner(owner, ownerId, kind)
                .then(store.findVersion(owner, ownerId, kind, versionId))
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Version not found with id: " + versionId)));
    }

    private Mono<Void> requireOwner(DocumentOwner owner, Long ownerId, DocumentKind kind) {
        if (!owner.supports(kind)) {
            return Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                    owner.label() + "s don't have a " + kind.name().toLowerCase() + " document"));
        }
        return store.ownerExists(owner, ownerId)
                .flatMap(exists -> exists
                        ? Mono.<Void>empty()
                        : Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, owner.label() + " not found with id: " + ownerId)));
    }

    private static String emptyContent(DocumentKind kind) {
        return kind == DocumentKind.OUTLINE ? "[]" : "";
    }

    private static DraftResponse toDraft(DocumentKind kind, DocumentStore.Draft draft) {
        return new DraftResponse(kind.name(), draft.content(), draft.wordCount(), draft.updatedAt());
    }

    private static VersionSummary toSummary(DocumentStore.Version v) {
        return new VersionSummary(v.id(), v.versionNumber(), v.label(), v.wordCount(), v.createdAt());
    }

    private static <T> Mono<T> badRequest(String message) {
        return Mono.error(new ResponseStatusException(HttpStatus.BAD_REQUEST, message));
    }
}
