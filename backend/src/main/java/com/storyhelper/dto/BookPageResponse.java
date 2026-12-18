package com.storyhelper.dto;

import com.storyhelper.dto.StoryLinkDtos.ElementLink;
import com.storyhelper.model.ElementKind;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Everything a book's pages show apart from its outline: the book in its series, its chapters at a
 * glance, the elements in it (of every kind) with how each features there, and a summary of its outline.
 */
public record BookPageResponse(
        BookInfo book,
        SeriesInfo series,
        int bookCount,
        BookRef previousBook,
        BookRef nextBook,
        List<ChapterSummary> chapters,
        int totalWords,
        List<ElementLink> elements,
        DocumentSummary outline) {

    /** The elements of one kind, in the page's order. */
    public List<ElementLink> elements(ElementKind kind) {
        return elements.stream().filter(element -> element.kind() == kind).toList();
    }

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
