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
public class LocationAssociationResponse {

    private Long locationId;
    private Long seriesId;
    private Long bookId;
    private LocalDateTime createdAt;
}
