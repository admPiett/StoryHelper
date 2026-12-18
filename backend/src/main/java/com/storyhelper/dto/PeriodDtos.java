package com.storyhelper.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * When a relationship is true: its period, with a start and an end bound, each optional. A bound is a
 * day on the period's timeline series, or the start or end of an event or chapter plus an offset in
 * days, which follows the event or chapter when it moves.
 */
public final class PeriodDtos {

    private PeriodDtos() {
    }

    /** What a bound is tied to. */
    public enum BoundType {
        DAY, EVENT, CHAPTER
    }

    /** Which end of an event or chapter a bound is tied to. */
    public enum Edge {
        START, END
    }

    /**
     * A bound as requested. DAY needs a day; EVENT an eventId; CHAPTER a chapterId. edge defaults to
     * START for a period's start and END for its end, and offset to 0.
     */
    public record BoundRequest(BoundType type, Integer day, Long eventId, Long chapterId, Edge edge, Integer offset) {
    }

    /**
     * A period as requested. A missing bound is open. timelineSeriesId can be left out when the two
     * related things share exactly one series. A period with no bounds means "always".
     */
    public record PeriodRequest(Long timelineSeriesId, BoundRequest start, BoundRequest end) {
    }

    /**
     * A bound as stored, and the day it resolves to: null when its event or chapter has no days yet.
     * name is the event's name or the chapter's title; chapterNumber and bookTitle place a chapter.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Bound(BoundType type, Integer day, Long eventId, Long chapterId, String name,
                        Integer chapterNumber, String bookTitle, Edge edge, Integer offset, Integer resolvedDay) {
    }

    /** A period, with its bounds resolved. endsBeforeStart is true when both resolve and the end is earlier. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Period(Long timelineSeriesId, Bound start, Bound end, boolean endsBeforeStart) {
    }
}
