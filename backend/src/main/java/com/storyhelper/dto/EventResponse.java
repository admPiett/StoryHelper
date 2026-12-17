package com.storyhelper.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/** List item. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventResponse {
    private Long id;
    private String name;
    private String description;
    private Integer startDay;
    private Integer endDay;
    private Long timelineSeriesId;
    private String type;
    private List<Long> seriesIds;
    private List<Long> bookIds;
    private List<Long> chapterIds;
    private List<Long> characterIds;
    private List<Long> locationIds;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
