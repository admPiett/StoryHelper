package com.storyhelper.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Objects: what the API takes and gives. */
public final class ObjectDtos {

    private ObjectDtos() {
    }

    /**
     * Creates or replaces an object. The books and chapters lists replace the current ones; books and
     * chapters already linked keep their role, key flag and notes. A chapter brings its book. Links to
     * characters, locations and events are made at /api/elements/{id}/links.
     */
    public record ObjectRequest(Long seriesId, String name, String category, String description,
                                List<Long> bookIds, List<Long> chapterIds) {
    }

    /** An object as listed: owners are the names of characters with the OWNER role. */
    public record ObjectResponse(Long id, Long seriesId, String name, String category, String description,
                                 List<String> owners, int characterCount, int bookCount, int chapterCount,
                                 LocalDateTime createdAt, LocalDateTime updatedAt) {
    }

    public record ObjectDetailResponse(Long id, Long seriesId, String seriesTitle, String name, String category,
                                       String description, List<ObjectBook> books,
                                       List<ObjectChapter> chapters, LocalDateTime createdAt, LocalDateTime updatedAt) {
    }

    public record ObjectBook(Long id, String title, Integer orderNumber, String role, boolean important, String notes) {
    }

    public record ObjectChapter(Long id, String title, Integer orderNumber, Long bookId, String bookTitle,
                                Integer bookOrderNumber, String role, boolean important, String notes) {
    }
}
