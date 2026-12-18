package com.storyhelper.dto;

import com.storyhelper.dto.PeriodDtos.PeriodRequest;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RelationshipRequest {

    @NotNull(message = "Target character ID is required")
    private Long targetCharacterId;

    @NotBlank(message = "Relationship type is required")
    private String relationshipType;

    /** When the relationship is true; none means always. */
    private PeriodRequest period;
}
