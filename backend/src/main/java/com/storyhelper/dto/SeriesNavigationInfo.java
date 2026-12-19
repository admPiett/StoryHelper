package com.storyhelper.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SeriesNavigationInfo {

    private Long seriesId;

    private String title;

    private String description;

    private Integer bookCount;

    private Long defaultBookId;

    private NavigationNextStep nextStep;

    public enum NavigationNextStep {
        BOOK_DIRECT,    // Single book series: go directly to book page
        BOOK_SELECT     // Multi-book series: show book selection first
    }
}
