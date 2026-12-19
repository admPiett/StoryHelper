package com.storyhelper.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Organizations: what the API takes and gives. */
public final class OrganizationDtos {

    private OrganizationDtos() {
    }

    /**
     * Creates or replaces an organization. The series, books and chapters lists replace the current
     * ones; a chapter brings its book and a book its series. Books and chapters already linked keep
     * their role, key flag and notes. Links to other elements are made at /api/elements/{id}/links.
     */
    public record OrganizationRequest(String name, String type, String description,
                                      List<Long> seriesIds, List<Long> bookIds, List<Long> chapterIds) {
    }

    /** An organization as listed. */
    public record OrganizationResponse(Long id, String name, String type, String description, List<Long> seriesIds,
                                       int bookCount, int chapterCount, LocalDateTime createdAt, LocalDateTime updatedAt) {
    }

    public record OrganizationDetailResponse(Long id, String name, String type, String description,
                                             List<OrganizationSeries> series, List<OrganizationBook> books,
                                             List<OrganizationChapter> chapters,
                                             LocalDateTime createdAt, LocalDateTime updatedAt) {
    }

    public record OrganizationSeries(Long id, String title) {
    }

    public record OrganizationBook(Long id, String title, Integer orderNumber, Long seriesId, String role,
                                   boolean important, String notes) {
    }

    public record OrganizationChapter(Long id, String title, Integer orderNumber, Long bookId, String bookTitle,
                                      Integer bookOrderNumber, String role, boolean important, String notes) {
    }
}
