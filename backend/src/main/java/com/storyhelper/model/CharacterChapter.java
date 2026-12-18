package com.storyhelper.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * The response to adding a character to a chapter. The link is a row in {@code element_chapters},
 * which has no id of its own, so {@code id} is always null; it's kept so the response doesn't change.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CharacterChapter {

    private Long id;

    private Long characterId;

    private Long chapterId;

    /** One of {@link ElementKind#CHARACTER}'s roles: POV, MAJOR, MINOR or MENTIONED. */
    private String role;

    private String notes;

    private LocalDateTime createdAt;
}
