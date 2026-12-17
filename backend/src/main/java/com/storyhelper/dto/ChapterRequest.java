package com.storyhelper.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChapterRequest {

    @NotNull(message = "Book id is required")
    private Long bookId;

    @NotBlank(message = "Chapter title is required")
    private String title;

    private String description;

    /** Optional. Null on update keeps the current purpose; blank clears it. */
    private String purpose;

    @NotNull(message = "Chapter order number is required")
    @Min(value = 1, message = "Chapter order number must be positive")
    private Integer orderNumber;
}
