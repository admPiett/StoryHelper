package com.storyhelper.model;

import java.time.LocalDateTime;

/**
 * The core row every kind shares, in {@code story_elements}. The rest of an element is in its
 * kind's detail table, read by the kind's store (such as {@code CharacterRepository}).
 *
 * @param name a character's full name: title, first, middle and last name
 * @param type the kind's own classification, such as a location's Town; null for characters
 * @param description a character's biography
 */
public record StoryElement(Long id, ElementKind kind, String name, String type, String description,
                           LocalDateTime createdAt, LocalDateTime updatedAt) {
}
