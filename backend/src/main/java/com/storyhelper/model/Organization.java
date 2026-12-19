package com.storyhelper.model;

import java.time.LocalDateTime;

/**
 * A group in the story, such as an army, a government, a school or a religious order: a story element
 * with a row in the {@code organizations} table. Its type is the element's type, one of
 * {@link ElementKind#ORGANIZATION}'s types. It can be in any number of series, books and chapters.
 * Read and written by {@code OrganizationRepository}.
 */
public record Organization(Long id, String name, String type, String description,
                           LocalDateTime createdAt, LocalDateTime updatedAt) {
}
