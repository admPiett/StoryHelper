package com.storyhelper.dto;

import com.storyhelper.dto.PeriodDtos.PeriodRequest;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** A change to a character relationship: its type and its period, which both replace what was there. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RelationshipChangeRequest {

    @NotBlank(message = "Relationship type is required")
    private String relationshipType;

    /** When the relationship is true; none means always. */
    private PeriodRequest period;
}
