package com.storyhelper.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * A location: a story element with a row in the {@code locations} table, which containment points
 * at. Its type is one of {@link ElementKind#LOCATION}'s types. Read and written by
 * {@code LocationRepository}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Location {

    private Long id;
    private String name;
    private String description;
    private String type;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
