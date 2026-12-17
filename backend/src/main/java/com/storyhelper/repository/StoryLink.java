package com.storyhelper.repository;

/**
 * How a character, event, location or object features in a chapter or a book, or how a character is
 * tied to an object: the join table, its two
 * columns, and whether it carries a "key" flag. Table and column names come only from here, never
 * from user input. Character links have no key flag: their POV role covers that.
 */
public enum StoryLink {
    CHAPTER_CHARACTER("character_chapters", "chapter_id", "character_id", false),
    CHAPTER_EVENT("event_chapters", "chapter_id", "event_id", true),
    CHAPTER_LOCATION("location_chapters", "chapter_id", "location_id", true),
    BOOK_CHARACTER("character_books", "book_id", "character_id", false),
    BOOK_EVENT("event_books", "book_id", "event_id", true),
    BOOK_LOCATION("location_books", "book_id", "location_id", true),
    CHAPTER_OBJECT("object_chapters", "chapter_id", "object_id", true),
    BOOK_OBJECT("object_books", "book_id", "object_id", true),
    /** An object's characters: here the object is the parent. */
    OBJECT_CHARACTER("object_characters", "object_id", "character_id", false);

    private final String table;
    private final String parentColumn;
    private final String column;
    private final boolean hasImportant;

    StoryLink(String table, String parentColumn, String column, boolean hasImportant) {
        this.table = table;
        this.parentColumn = parentColumn;
        this.column = column;
        this.hasImportant = hasImportant;
    }

    public String table() {
        return table;
    }

    /** The chapter or book column. */
    public String parentColumn() {
        return parentColumn;
    }

    /** The character, event or location column. */
    public String column() {
        return column;
    }

    public boolean hasImportant() {
        return hasImportant;
    }
}
