package com.storyhelper.repository;

/**
 * The records an event can be linked to, with their join table and column.
 * Table and column names come only from here, never from user input.
 */
public enum EventLink {
    SERIES("event_series", "series_id"),
    BOOK("event_books", "book_id"),
    CHAPTER("event_chapters", "chapter_id"),
    CHARACTER("event_characters", "character_id"),
    LOCATION("event_locations", "location_id");

    private final String table;
    private final String column;

    EventLink(String table, String column) {
        this.table = table;
        this.column = column;
    }

    public String table() {
        return table;
    }

    public String column() {
        return column;
    }
}
