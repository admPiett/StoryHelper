package com.storyhelper.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("events")
public class Event {

    /** Allowed values for {@link #type}; mirrored by the ck_event_type check constraint. */
    public static final List<String> TYPES = List.of("War", "Battle", "Birth", "Death", "Beginning", "Ending", "Misc");

    @Id
    private Long id;

    @Column("name")
    private String name;

    @Column("description")
    private String description;

    /** Day numbers on the timeline of {@link #timelineSeriesId}; both optional. */
    @Column("start_day")
    private Integer startDay;

    @Column("end_day")
    private Integer endDay;

    /** The series whose timeline the days are counted on: one the event is linked to. */
    @Column("timeline_series_id")
    private Long timelineSeriesId;

    @Column("type")
    private String type;

    @Column("is_deleted")
    private Boolean isDeleted;

    @Column("deleted_at")
    private LocalDateTime deletedAt;

    @Column("created_at")
    private LocalDateTime createdAt;

    @Column("updated_at")
    private LocalDateTime updatedAt;
}
