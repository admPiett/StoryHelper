package com.storyhelper.dto;

/**
 * A description that mentions an element: what it belongs to (a series, book, chapter or element),
 * its title, and the mention's text.
 */
public record MentionReference(MentionSourceType sourceType, Long sourceId, String sourceTitle, String excerpt) {
}
