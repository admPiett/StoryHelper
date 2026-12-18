package com.storyhelper.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.storyhelper.model.ElementKind;

/**
 * A piece of a description as shown: TEXT, a MENTION_LINK to the element it names, or a
 * MENTION_MISSING mention that names no element, or more than one.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RenderedMentionSegmentResponse(String type, String text, Long elementId, ElementKind kind) {

    public static RenderedMentionSegmentResponse text(String text) {
        return new RenderedMentionSegmentResponse("TEXT", text, null, null);
    }

    public static RenderedMentionSegmentResponse link(String text, Long elementId, ElementKind kind) {
        return new RenderedMentionSegmentResponse("MENTION_LINK", text, elementId, kind);
    }

    public static RenderedMentionSegmentResponse missing(String text) {
        return new RenderedMentionSegmentResponse("MENTION_MISSING", text, null, null);
    }
}
