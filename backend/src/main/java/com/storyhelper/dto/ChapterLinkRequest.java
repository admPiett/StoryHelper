package com.storyhelper.dto;

/**
 * How an element features in a chapter or book. The roles depend on the element's kind, and a null
 * role gets the kind's default; important is ignored for characters (their POV role marks them on the
 * overview).
 */
public record ChapterLinkRequest(String role, Boolean important, String notes) {
}
