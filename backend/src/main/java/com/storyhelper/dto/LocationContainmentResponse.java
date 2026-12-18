package com.storyhelper.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.storyhelper.dto.PeriodDtos.Period;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LocationContainmentResponse {

    private Long id;
    private Long parentLocationId;
    private Long childLocationId;
    private LocationDetailResponse.LocationSummary parentLocation;
    private LocationDetailResponse.LocationSummary childLocation;
    private LocalDateTime createdAt;

    /** When the parent contains the child; none means always. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Period period;

    /** The series both locations are in: the timelines the period can be on. */
    private List<Long> sharedSeriesIds;
}