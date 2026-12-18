package com.storyhelper.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.storyhelper.model.ElementKind;

/** How an element features in a chapter or book, as shown on their pages. */
public final class StoryLinkDtos {

    private StoryLinkDtos() {
    }

    /**
     * One element in a chapter or book, of any kind, with its role there, key flag and notes. The
     * type is the kind's own classification (an object's category); characters have none. Only
     * events have days. Empty values are left out of the JSON.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ElementLink(Long id, ElementKind kind, String name, String type, String role, boolean important,
                              String notes, Integer startDay, Integer endDay, Long timelineSeriesId) {
    }
}
