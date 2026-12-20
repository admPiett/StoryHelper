package com.storyhelper.dto;

import com.storyhelper.model.ElementKind;

/** What a mention needs to link to an element: its kind, for the page, and its name. */
public record ElementLookup(Long id, ElementKind kind, String name) {
}
