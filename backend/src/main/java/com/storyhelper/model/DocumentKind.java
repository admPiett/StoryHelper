package com.storyhelper.model;

import java.util.Locale;

/** The versionable documents: an outline (chapters and books) and the text (chapters only). */
public enum DocumentKind {
    OUTLINE,
    TEXT;

    /** From a URL segment such as "outline"; null if it isn't one. */
    public static DocumentKind fromPath(String value) {
        try {
            return valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
