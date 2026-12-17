package com.storyhelper.dto;


/** How a character, event, location or object features in a chapter or book, as shown on their pages. */
public final class StoryLinkDtos {

    private StoryLinkDtos() {
    }

    public record CharacterLink(Long id, String name, String role, String notes) {
    }

    public record EventLink(Long id, String name, String type, Integer startDay, Integer endDay, Long timelineSeriesId,
                            String role, boolean important, String notes) {
    }

    public record LocationLink(Long id, String name, String type, String role, boolean important, String notes) {
    }

    public record ObjectLink(Long id, String name, String category, String role, boolean important, String notes) {
    }
}
