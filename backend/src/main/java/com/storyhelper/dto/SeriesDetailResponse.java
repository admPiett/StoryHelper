package com.storyhelper.dto;

import java.time.LocalDateTime;

/** A series with its description and setting, for its About page. */
public record SeriesDetailResponse(Long id, String title, String description, String setting,
                                   LocalDateTime createdAt, LocalDateTime updatedAt) {
}
