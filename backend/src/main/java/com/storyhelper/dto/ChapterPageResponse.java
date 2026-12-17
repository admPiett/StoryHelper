package com.storyhelper.dto;

import com.storyhelper.dto.StoryLinkDtos.CharacterLink;
import com.storyhelper.dto.StoryLinkDtos.EventLink;
import com.storyhelper.dto.StoryLinkDtos.LocationLink;
import com.storyhelper.dto.StoryLinkDtos.ObjectLink;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Everything a chapter's pages show apart from the outline and text themselves: the chapter, where it
 * sits in its book, its linked characters, events, locations and objects, and a summary of its drafts.
 */
public record ChapterPageResponse(
        ChapterInfo chapter,
        BookInfo book,
        SeriesInfo series,
        int chapterCount,
        ChapterRef previousChapter,
        ChapterRef nextChapter,
        List<CharacterLink> characters,
        List<EventLink> events,
        List<LocationLink> locations,
        List<ObjectLink> objects,
        DocumentSummary outline,
        DocumentSummary text) {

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
