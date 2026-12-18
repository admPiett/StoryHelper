package com.storyhelper.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * An event: a story element whose days are in the {@code events} table. Its type is one of
 * {@link ElementKind#EVENT}'s types. Read and written by {@code EventRepository}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Event {

    private Long id;
    private String name;
    private String description;

    /** Day numbers on the timeline of {@link #timelineSeriesId}; both optional. */
    private Integer startDay;
    private Integer endDay;

    /** The series whose timeline the days are counted on: one the event is in. */
    private Long timelineSeriesId;

    private String type;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
