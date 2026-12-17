package com.storyhelper.model;

import java.util.Set;

/**
 * What a versionable document belongs to, with its tables. Table and column names come only from
 * here, never from user input.
 */
public enum DocumentOwner {
    CHAPTER("Chapter", "chapters", "chapter_documents", "chapter_versions", "chapter_id", Set.of(DocumentKind.OUTLINE, DocumentKind.TEXT)),
    BOOK("Book", "books", "book_documents", "book_versions", "book_id", Set.of(DocumentKind.OUTLINE));

    private final String label;
    private final String ownerTable;
    private final String draftTable;
    private final String versionTable;
    private final String ownerColumn;
    private final Set<DocumentKind> kinds;

    DocumentOwner(String label, String ownerTable, String draftTable, String versionTable, String ownerColumn, Set<DocumentKind> kinds) {
        this.label = label;
        this.ownerTable = ownerTable;
        this.draftTable = draftTable;
        this.versionTable = versionTable;
        this.ownerColumn = ownerColumn;
        this.kinds = kinds;
    }

    public String label() {
        return label;
    }

    public String ownerTable() {
        return ownerTable;
    }

    public String draftTable() {
        return draftTable;
    }

    public String versionTable() {
        return versionTable;
    }

    public String ownerColumn() {
        return ownerColumn;
    }

    public boolean supports(DocumentKind kind) {
        return kinds.contains(kind);
    }
}
