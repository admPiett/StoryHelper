package com.storyhelper.dto;

import com.storyhelper.model.EventRelationKind;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** "This event {kind} the target event", e.g. kind CAUSED_BY: this event is caused by the target. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventRelationshipRequest {

    @NotNull(message = "Relationship kind is required")
    private EventRelationKind kind;

    @NotNull(message = "Related event is required")
    private Long targetEventId;
}
