package com.storyhelper.model;

import java.util.List;
import java.util.Locale;

/**
 * The kinds of story element. A kind is defined here once: its types, how many series an element
 * can be in, whether it can leave its last book, the roles it can have in books and chapters,
 * whether those links have a key flag, and how unique its names must be. The shared code (placement, links, deleting, listing) reads its
 * rules from here; rules only one kind has stay in that kind's service.
 *
 * <p>Each kind has a detail table keyed by the element, with the kind fixed in a column, so the
 * database refuses details of the wrong kind. Adding a kind: add it here, add its detail table in a
 * new migration, then its store, service, controller and tests.
 */
public enum ElementKind {

    CHARACTER("Character", List.of(), SeriesRule.EXACTLY_ONE_FIXED, BookRule.KEEPS_ONE,
            List.of("POV", "MAJOR", "MINOR", "MENTIONED"), "MINOR", false, NameRule.NONE),

    LOCATION("Location",
            List.of("Inn", "House", "Building", "Farm", "Town", "City", "Region", "Country", "Island", "Mountain", "Landmass"),
            SeriesRule.ANY, BookRule.ANY, List.of("MAIN_SETTING", "SETTING", "MENTIONED"), "SETTING", true,
            NameRule.SERIES_AND_BOOKS),

    EVENT("Event", List.of("War", "Battle", "Birth", "Death", "Beginning", "Ending", "Misc"),
            SeriesRule.ANY, BookRule.ANY, List.of("OCCURS", "FLASHBACK", "REFERENCED", "FORESHADOWED"), "OCCURS", true,
            NameRule.NONE),

    OBJECT("Object",
            List.of("WEAPON", "ARMOR", "JEWELRY", "ARTIFACT", "TOOL", "DOCUMENT", "CLOTHING", "VEHICLE", "ANIMAL", "OTHER"),
            SeriesRule.EXACTLY_ONE, BookRule.ANY, List.of("APPEARS", "USED", "MENTIONED"), "APPEARS", true, NameRule.SERIES),

    ORGANIZATION("Organization",
            List.of("ARMY", "GOVERNMENT", "RELIGIOUS_ORDER", "SCHOOL", "CLUB", "GUILD", "COMPANY", "NOBLE_HOUSE",
                    "SECRET_SOCIETY", "COUNCIL", "TRIBE", "OTHER"),
            SeriesRule.ANY, BookRule.ANY, List.of("MAJOR", "APPEARS", "MENTIONED"), "APPEARS", true,
            NameRule.SERIES_AND_BOOKS);

    /** How many series an element of the kind is in. */
    public enum SeriesRule {
        /** Exactly one, chosen when the element is made and never changed. */
        EXACTLY_ONE_FIXED,
        /** Exactly one, which can be changed. */
        EXACTLY_ONE,
        /** Any number, including none. */
        ANY
    }

    /** Whether an element of the kind can leave its last book. */
    public enum BookRule {
        /** Any number of books, including none. */
        ANY,
        /** Once in a book, at least one: taking it out of its last book is refused (409). */
        KEEPS_ONE
    }

    /** Where an element's name must be unique among elements of its kind (compared ignoring case). */
    public enum NameRule {
        NONE,
        /** Within its series. */
        SERIES,
        /** Within each of its series and books, and among those in no series and no book. */
        SERIES_AND_BOOKS
    }

    private final String label;
    private final List<String> types;
    private final SeriesRule seriesRule;
    private final BookRule bookRule;
    private final List<String> roles;
    private final String defaultRole;
    private final boolean keyFlag;
    private final NameRule nameRule;

    ElementKind(String label, List<String> types, SeriesRule seriesRule, BookRule bookRule, List<String> roles,
                String defaultRole, boolean keyFlag, NameRule nameRule) {
        this.label = label;
        this.types = types;
        this.seriesRule = seriesRule;
        this.bookRule = bookRule;
        this.roles = roles;
        this.defaultRole = defaultRole;
        this.keyFlag = keyFlag;
        this.nameRule = nameRule;
    }

    /** "Character", as in "Character not found with id: 4". */
    public String label() {
        return label;
    }

    /** "character", as in "This character is still in chapter …". */
    public String noun() {
        return label.toLowerCase(Locale.ROOT);
    }

    /** The allowed values of the element's type, in the order they're listed; empty if the kind has none. */
    public List<String> types() {
        return types;
    }

    public SeriesRule seriesRule() {
        return seriesRule;
    }

    /** True if an element of the kind is in exactly one series. */
    public boolean singleSeries() {
        return seriesRule != SeriesRule.ANY;
    }

    public BookRule bookRule() {
        return bookRule;
    }

    /** The roles the element can have in a book or chapter, in the order they're shown. */
    public List<String> roles() {
        return roles;
    }

    /** The role a link gets when it's made without one, such as a book added because one of its chapters was. */
    public String defaultRole() {
        return defaultRole;
    }

    /** Whether book and chapter links can mark the element as key. Characters use the POV role instead. */
    public boolean keyFlag() {
        return keyFlag;
    }

    public NameRule nameRule() {
        return nameRule;
    }
}
