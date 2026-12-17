package com.storyhelper.service;

import java.util.List;

/** The roles a character, event, location or object can play in a chapter, in the order they're shown. */
public final class ChapterLinkRoles {

    public static final List<String> CHARACTER = List.of("POV", "MAJOR", "MINOR", "MENTIONED");
    public static final List<String> EVENT = List.of("OCCURS", "FLASHBACK", "REFERENCED", "FORESHADOWED");
    public static final List<String> LOCATION = List.of("MAIN_SETTING", "SETTING", "MENTIONED");
    public static final List<String> OBJECT = List.of("APPEARS", "USED", "MENTIONED");

    public static final String DEFAULT_CHARACTER_ROLE = "MINOR";
    public static final String DEFAULT_EVENT_ROLE = "OCCURS";
    public static final String DEFAULT_LOCATION_ROLE = "SETTING";
    public static final String DEFAULT_OBJECT_ROLE = "APPEARS";

    private ChapterLinkRoles() {
    }
}
