package com.storyhelper.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SeriesRequest {

    @NotBlank(message = "Series title is required")
    private String title;

    private String description;

    /** The world the story takes place in; optional. */
    private String setting;
}
