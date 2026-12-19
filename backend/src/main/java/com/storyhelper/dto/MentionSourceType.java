package com.storyhelper.dto;

import com.storyhelper.model.ElementKind;

import java.util.Optional;

/**
 * What a description with mentions belongs to: a series, book or chapter, or an element of any kind.
 * A series has two texts that can mention elements: its description (SERIES) and its setting
 * (SERIES_SETTING).
 */
public enum MentionSourceType {
    SERIES,
    SERIES_SETTING,
    BOOK,
    CHAPTER,
    CHARACTER,
    LOCATION,
    EVENT,
    OBJECT,
    ORGANIZATION;

    /** The source type of an element's description. */
    public static MentionSourceType of(ElementKind kind) {
        return valueOf(kind.name());
    }

    /** The element kind, for an element's description; empty for a series, book or chapter. */
    public Optional<ElementKind> elementKind() {
        return switch (this) {
            case SERIES, SERIES_SETTING, BOOK, CHAPTER -> Optional.empty();
            default -> Optional.of(ElementKind.valueOf(name()));
        };
    }
}
