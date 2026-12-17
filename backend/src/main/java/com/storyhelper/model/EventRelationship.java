package com.storyhelper.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.LocalDateTime;

/**
 * A relationship between two events, stored once in its forward direction
 * (see {@link EventRelationKind}); the inverse is derived when read from the other side.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("event_relationships")
public class EventRelationship {

    @Id
    private Long id;

    @Column("source_event_id")
    private Long sourceEventId;

    @Column("target_event_id")
    private Long targetEventId;

    /** One of the stored types: BEFORE, SAME_TIME, CAUSES, PART_OF, RELATED_TO. */
    @Column("relationship_type")
    private String relationshipType;

    @Column("created_at")
    private LocalDateTime createdAt;
}
