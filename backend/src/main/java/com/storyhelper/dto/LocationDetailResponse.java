package com.storyhelper.dto;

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
    private Boolean isDeleted;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LocationSummary {
        private Long id;
        private String name;
        private String description;
        private String type;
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
