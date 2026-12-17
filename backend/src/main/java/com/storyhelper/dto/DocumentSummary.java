package com.storyhelper.dto;

import java.time.LocalDateTime;

/** An outline or text at a glance. Null updatedAt means nothing has been written yet. */
public record DocumentSummary(int wordCount, LocalDateTime updatedAt, long versionCount) {
}
