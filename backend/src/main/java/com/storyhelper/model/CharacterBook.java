package com.storyhelper.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * The response to adding a character to a book. The link is a row in {@code element_books}, which
 * has no id of its own, so {@code id} is always null; it's kept so the response doesn't change.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CharacterBook {

    private Long id;

    private Long characterId;

    private Long bookId;

    private LocalDateTime createdAt;
}
