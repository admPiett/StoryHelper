package com.storyhelper.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

/**
 * Create/update payload. The link lists replace the event's current links.
 * Every book's series must be in seriesIds and every chapter's book in bookIds.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventRequest {

    @NotBlank(message = "Name is required")
    @Size(max = 255, message = "Name must be at most 255 characters")
    private String name;

    @Size(max = 5000, message = "Description must be at most 5000 characters")
    private String description;

    /** Optional, like endDate: an undated event is placed by its Before/After relationships. */
    private LocalDate startDate;

    private LocalDate endDate;

    @NotBlank(message = "Type is required")
    private String type;

    private List<Long> seriesIds;
    private List<Long> bookIds;
    private List<Long> chapterIds;
    private List<Long> characterIds;
    private List<Long> locationIds;
}
