package com.storyhelper.dto;

import com.storyhelper.dto.StoryLinkDtos.ElementLink;
import com.storyhelper.model.ElementKind;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Everything a chapter's pages show apart from the outline and text themselves: the chapter, where it
 * sits in its book, the elements in it (of every kind) with how each features there, and a summary of
 * its drafts.
 */
public record ChapterPageResponse(
        ChapterInfo chapter,
        BookInfo book,
        SeriesInfo series,
        int chapterCount,
        ChapterRef previousChapter,
        ChapterRef nextChapter,
        List<ElementLink> elements,
        DocumentSummary outline,
        DocumentSummary text) {

    /** The elements of one kind, in the page's order. */
    public List<ElementLink> elements(ElementKind kind) {
        return elements.stream().filter(element -> element.kind() == kind).toList();
    }

    /**
     * dayZero marks the series' first chapter that isn't a prelude, which always starts on day 0;
     * startDay and endDay are day numbers on the series' timeline.
     */
    public record ChapterInfo(Long id, Long bookId, String title, String description, String purpose,
                              Integer orderNumber, boolean prelude, Integer startDay, Integer endDay, boolean dayZero,
                              LocalDateTime createdAt, LocalDateTime updatedAt) {
    }

    public record BookInfo(Long id, String title, Integer orderNumber, Long seriesId) {
    }

    public record SeriesInfo(Long id, String title) {
    }

    public record ChapterRef(Long id, String title, Integer orderNumber) {
    }
}
