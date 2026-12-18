package com.storyhelper.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.storyhelper.model.ElementKind;

/** Links between story elements, as {@code /api/elements/{id}/links} reads and writes them. */
public final class ElementLinkDtos {

    private ElementLinkDtos() {
    }

    /** How two elements are linked. A missing role gets the pair's default. */
    public record LinkRequest(String role, String notes) {
    }

    /** A link seen from one element: the element at the other end, the role and notes. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record LinkedElement(Long id, ElementKind kind, String name, String type, String role, String notes) {
    }
}
