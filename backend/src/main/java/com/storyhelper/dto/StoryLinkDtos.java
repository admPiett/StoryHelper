package com.storyhelper.dto;

import java.time.LocalDate;

/** How a character, event or location features in a chapter or book, as shown on their pages. */
public final class StoryLinkDtos {

    private StoryLinkDtos() {
    }

    public record CharacterLink(Long id, String name, String role, String notes) {
    }

    public record EventLink(Long id, String name, String type, LocalDate startDate, LocalDate endDate,
                            String role, boolean important, String notes) {
    }

    public record LocationLink(Long id, String name, String type, String role, boolean important, String notes) {
    }
}
