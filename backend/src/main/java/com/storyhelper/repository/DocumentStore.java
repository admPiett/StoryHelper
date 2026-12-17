package com.storyhelper.repository;

import com.storyhelper.model.DocumentKind;
import com.storyhelper.model.DocumentOwner;
import io.r2dbc.spi.Readable;
import lombok.RequiredArgsConstructor;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.Collection;

/** Drafts and versions of chapter and book documents, in each owner's own pair of tables. */
@Repository
@RequiredArgsConstructor
public class DocumentStore {

    public record Draft(String content, int wordCount, LocalDateTime updatedAt) {
    }

    /** Content is empty in lists, where only the summary is loaded. */
    public record Version(Long id, int versionNumber, String label, String content, int wordCount, LocalDateTime createdAt) {
    }

    public record DraftSummary(Long ownerId, DocumentKind kind, int wordCount, LocalDateTime updatedAt) {
    }

    private final DatabaseClient databaseClient;

    public Mono<Boolean> ownerExists(DocumentOwner owner, Long ownerId) {
        return databaseClient.sql("SELECT COUNT(*) AS n FROM " + owner.ownerTable() + " WHERE id = :id")
                .bind("id", ownerId)
                .map(row -> row.get("n", Long.class))
                .one()
                .map(count -> count > 0);
    }

    public Mono<Draft> findDraft(DocumentOwner owner, Long ownerId, DocumentKind kind) {
        return databaseClient.sql("SELECT content, word_count, updated_at FROM " + owner.draftTable()
                        + " WHERE " + owner.ownerColumn() + " = :ownerId AND kind = :kind")
                .bind("ownerId", ownerId)
                .bind("kind", kind.name())
                .map(row -> new Draft(row.get("content", String.class), intOf(row, "word_count"),
                        row.get("updated_at", LocalDateTime.class)))
                .one();
    }

    /** Insert or overwrite the draft. */
    public Mono<Draft> saveDraft(DocumentOwner owner, Long ownerId, DocumentKind kind, String content, int wordCount) {
        LocalDateTime now = LocalDateTime.now();
        return findDraft(owner, ownerId, kind).hasElement().flatMap(found -> databaseClient.sql(found
                                ? "UPDATE " + owner.draftTable() + " SET content = :content, word_count = :words, updated_at = :now"
                                        + " WHERE " + owner.ownerColumn() + " = :ownerId AND kind = :kind"
                                : "INSERT INTO " + owner.draftTable() + " (" + owner.ownerColumn() + ", kind, content, word_count, updated_at)"
                                        + " VALUES (:ownerId, :kind, :content, :words, :now)")
                        .bind("ownerId", ownerId)
                        .bind("kind", kind.name())
                        .bind("content", content)
                        .bind("words", wordCount)
                        .bind("now", now)
                        .then())
                .thenReturn(new Draft(content, wordCount, now));
    }

    /** Word counts and save times of the drafts of many owners at once, e.g. every chapter of a book. */
    public Flux<DraftSummary> findDraftSummaries(DocumentOwner owner, Collection<Long> ownerIds) {
        if (ownerIds.isEmpty()) {
            return Flux.empty();
        }
        return databaseClient.sql("SELECT " + owner.ownerColumn() + " AS owner_id, kind, word_count, updated_at FROM "
                        + owner.draftTable() + " WHERE " + owner.ownerColumn() + " IN (:ownerIds)")
                .bind("ownerIds", ownerIds)
                .map(row -> new DraftSummary(row.get("owner_id", Long.class), DocumentKind.valueOf(row.get("kind", String.class)),
                        intOf(row, "word_count"), row.get("updated_at", LocalDateTime.class)))
                .all();
    }

    public Mono<Version> insertVersion(DocumentOwner owner, Long ownerId, DocumentKind kind, String label, String content, int wordCount) {
        LocalDateTime now = LocalDateTime.now();
        return latestVersionNumber(owner, ownerId, kind).flatMap(latest -> {
            int number = latest + 1;
            DatabaseClient.GenericExecuteSpec spec = databaseClient.sql("INSERT INTO " + owner.versionTable()
                            + " (" + owner.ownerColumn() + ", kind, version_number, label, content, word_count, created_at)"
                            + " VALUES (:ownerId, :kind, :number, :label, :content, :words, :now)")
                    .bind("ownerId", ownerId)
                    .bind("kind", kind.name())
                    .bind("number", number)
                    .bind("content", content)
                    .bind("words", wordCount)
                    .bind("now", now);
            spec = label == null ? spec.bindNull("label", String.class) : spec.bind("label", label);
            return spec.filter(statement -> statement.returnGeneratedValues("id"))
                    .map(row -> row.get("id", Long.class))
                    .one()
                    .map(id -> new Version(id, number, label, content, wordCount, now));
        });
    }

    public Flux<Version> listVersions(DocumentOwner owner, Long ownerId, DocumentKind kind) {
        return databaseClient.sql("SELECT id, version_number, label, word_count, created_at FROM " + owner.versionTable()
                        + " WHERE " + owner.ownerColumn() + " = :ownerId AND kind = :kind ORDER BY version_number DESC")
                .bind("ownerId", ownerId)
                .bind("kind", kind.name())
                .map(row -> new Version(row.get("id", Long.class), intOf(row, "version_number"), row.get("label", String.class), "",
                        intOf(row, "word_count"), row.get("created_at", LocalDateTime.class)))
                .all();
    }

    public Mono<Version> findVersion(DocumentOwner owner, Long ownerId, DocumentKind kind, Long versionId) {
        return databaseClient.sql("SELECT id, version_number, label, content, word_count, created_at FROM " + owner.versionTable()
                        + " WHERE id = :id AND " + owner.ownerColumn() + " = :ownerId AND kind = :kind")
                .bind("id", versionId)
                .bind("ownerId", ownerId)
                .bind("kind", kind.name())
                .map(row -> new Version(row.get("id", Long.class), intOf(row, "version_number"), row.get("label", String.class),
                        row.get("content", String.class), intOf(row, "word_count"), row.get("created_at", LocalDateTime.class)))
                .one();
    }

    public Mono<Long> countVersions(DocumentOwner owner, Long ownerId, DocumentKind kind) {
        return databaseClient.sql("SELECT COUNT(*) AS n FROM " + owner.versionTable()
                        + " WHERE " + owner.ownerColumn() + " = :ownerId AND kind = :kind")
                .bind("ownerId", ownerId)
                .bind("kind", kind.name())
                .map(row -> row.get("n", Long.class))
                .one();
    }

    private Mono<Integer> latestVersionNumber(DocumentOwner owner, Long ownerId, DocumentKind kind) {
        return databaseClient.sql("SELECT COALESCE(MAX(version_number), 0) AS latest FROM " + owner.versionTable()
                        + " WHERE " + owner.ownerColumn() + " = :ownerId AND kind = :kind")
                .bind("ownerId", ownerId)
                .bind("kind", kind.name())
                .map(row -> intOf(row, "latest"))
                .one();
    }

    private static int intOf(Readable row, String column) {
        // Drivers differ in the integer type they return for INT, COUNT and MAX columns.
        return row.get(column) instanceof Number value ? value.intValue() : 0;
    }
}
