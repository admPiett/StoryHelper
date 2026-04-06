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
public class BookRequest {

    private Long seriesId;

    @NotBlank(message = "Book title is required")
    private String title;

    private String description;

    @NotNull(message = "Book order number is required")
    @Min(value = 1, message = "Book order number must be positive")
    private Integer orderNumber;
}
