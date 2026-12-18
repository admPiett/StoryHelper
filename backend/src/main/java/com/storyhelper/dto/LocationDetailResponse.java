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
public class LocationDetailResponse {

    private Long id;
    private String name;
    private String description;
    private String type;
    private List<LocationSummary> containedLocations;
    private List<LocationSummary> parentLocations;
    private List<AssociationSummary> associatedSeries;
    private List<AssociationSummary> associatedBooks;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LocationSummary {
        private Long id;
        private String name;
        private String description;
        private String type;

        /** In a location's parents and contained locations: the containment, and when it's true. */
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private Long containmentId;

        @JsonInclude(JsonInclude.Include.NON_NULL)
        private Period period;

        /** The series both locations are in: the timelines the containment's period can be on. */
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private List<Long> sharedSeriesIds;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AssociationSummary {
        private Long id;
        private String title;
    }
}
