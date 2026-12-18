package com.storyhelper.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.storyhelper.model.ElementKind;

import java.util.List;

/**
 * An element of any kind as pickers and suggestions list it. The type is the kind's own
 * classification (an object's category); characters have none, and it's left out of the JSON.
 */
public record ElementSummary(Long id, ElementKind kind, String name,
                             @JsonInclude(JsonInclude.Include.NON_NULL) String type, List<Long> seriesIds) {
}
