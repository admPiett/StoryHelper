package com.storyhelper.dto;

import com.storyhelper.dto.StoryLinkDtos.CharacterLink;
import com.storyhelper.dto.StoryLinkDtos.EventLink;
import com.storyhelper.dto.StoryLinkDtos.LocationLink;
import com.storyhelper.dto.StoryLinkDtos.ObjectLink;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Everything a book's pages show apart from its outline: the book in its series, its chapters at a
 * glance, its linked characters, events, locations and objects, and a summary of its outline.
 */
public record BookPageResponse(
        BookInfo book,
        SeriesInfo series,
        int bookCount,
        BookRef previousBook,
        BookRef nextBook,
        List<ChapterSummary> chapters,
        int totalWords,
        List<CharacterLink> characters,
        List<EventLink> events,
        List<LocationLink> locations,
        List<ObjectLink> objects,
        DocumentSummary outline) {

    public record BookInfo(Long id, Long seriesId, String title, String description, String purpose,
                           Integer orderNumber, LocalDateTime createdAt, LocalDateTime updatedAt) {
    }

    public record SeriesInfo(Long id, String title) {
    }

    public record BookRef(Long id, String title, Integer orderNumber) {
    }

    /** A chapter as listed on its book's Chapters page. Null textUpdatedAt means no text yet. */
    public record ChapterSummary(Long id, String title, String description, String purpose, Integer orderNumber,
                                 boolean prelude, Integer startDay, Integer endDay, boolean dayZero,
                                 int textWords, LocalDateTime textUpdatedAt, int outlineWords,
                                 List<String> povCharacters) {
    }
}
