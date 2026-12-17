package com.storyhelper.dto;

import com.storyhelper.model.EventRelationKind;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventDetailResponse {

    private Long id;
    private String name;
    private String description;
    private Integer startDay;
    private Integer endDay;
    private Long timelineSeriesId;
    private String type;
    private List<LinkSummary> associatedSeries;
    private List<LinkSummary> associatedBooks;
    private List<LinkSummary> associatedChapters;
    private List<LinkSummary> characters;
    private List<LinkSummary> locations;
    /** Relationships as seen from this event, e.g. "Caused by" for a stored "X CAUSES this". */
    private List<RelationshipDetail> relationships;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EventSummary {
        private Long id;
        private String name;
        private Integer startDay;
        private Integer endDay;
        private Long timelineSeriesId;
        private String type;
    }

    /** A linked record: series/book/chapter title, character display name or location name. */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LinkSummary {
        private Long id;
        private String title;
        /** Series id for a book, book id for a chapter; null otherwise. */
        private Long parentId;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RelationshipDetail {
        private Long relationshipId;
        private EventRelationKind kind;
        private String label;
        private EventSummary relatedEvent;
    }
}
