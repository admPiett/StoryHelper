package com.storyhelper.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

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
}