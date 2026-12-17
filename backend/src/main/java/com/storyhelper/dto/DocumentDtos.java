package com.storyhelper.dto;

import java.time.LocalDateTime;

/** Requests and responses for outline and text drafts (of chapters and books) and their saved versions. */
public final class DocumentDtos {

    private DocumentDtos() {
    }

    public record DraftRequest(String content) {
    }

    /** Saves the given content as the draft and as a new version, in one step. */
    public record NewVersionRequest(String content, String label) {
    }

    /** updatedAt is null when nothing has been saved yet. */
    public record DraftResponse(String kind, String content, int wordCount, LocalDateTime updatedAt) {
    }

    public record VersionSummary(Long id, int versionNumber, String label, int wordCount, LocalDateTime createdAt) {
    }

    public record VersionResponse(Long id, String kind, int versionNumber, String label, String content,
                                  int wordCount, LocalDateTime createdAt) {
    }
}
