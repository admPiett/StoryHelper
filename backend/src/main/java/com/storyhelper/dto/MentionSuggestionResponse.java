package com.storyhelper.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.storyhelper.model.ElementKind;

/** An element a {{mention}} can point at, with its kind and type so names that repeat can be told apart. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record MentionSuggestionResponse(Long elementId, ElementKind kind, String name, String type) {
}
