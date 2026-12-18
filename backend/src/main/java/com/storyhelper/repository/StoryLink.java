package com.storyhelper.repository;

/**
 * Where an element features with a role, a key flag and notes: in a book or in a chapter. The same
 * two tables serve every kind of element. Table and column names come only from here, never from
 * user input.
 */
public enum StoryLink {
    BOOK("element_books", "book_id", "book"),
    CHAPTER("element_chapters", "chapter_id", "chapter");

    private final String table;
    private final String parentColumn;
    private final String noun;

    StoryLink(String table, String parentColumn, String noun) {
        this.table = table;
        this.parentColumn = parentColumn;
        this.noun = noun;
    }

    public String table() {
        return table;
    }

    /** The book or chapter column. */
    public String parentColumn() {
        return parentColumn;
    }

    /** "book" or "chapter", for messages. */
    public String noun() {
        return noun;
    }
}
