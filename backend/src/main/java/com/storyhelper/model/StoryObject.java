package com.storyhelper.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * A thing in the story, such as a ring, a sword or a horse: a story element with a row in the
 * {@code story_objects} table. It's in one series, which can be changed. Its category is the
 * element's type, one of {@link ElementKind#OBJECT}'s types; animals are objects in their own
 * category. Read and written by {@code StoryObjectRepository}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StoryObject {

    private Long id;
    private Long seriesId;
    private String name;
    private String category;
    private String description;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
