package com.storyhelper.dto;

/**
 * How a character, event or location features in a chapter. Role defaults per kind when null;
 * important is ignored for characters (their POV role marks them on the overview).
 */
public record ChapterLinkRequest(String role, Boolean important, String notes) {
}
