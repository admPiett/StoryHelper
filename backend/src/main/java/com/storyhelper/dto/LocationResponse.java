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
public class LocationResponse {

    private Long id;
    private String name;
    private String description;
    private String type;
    private List<Long> seriesIds;
    private List<Long> bookIds;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
