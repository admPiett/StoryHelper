package com.storyhelper.model;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * The pairs of kinds that can be linked in {@code element_links}, each with the direction it's
 * stored in and its own roles. A pair has one direction, so a link is never stored twice; it can be
 * made and read from either side. Links within a kind that has its own relationship table
 * (characters, locations, events) are never stored as element links. The frontend's
 * {@code lib/links.ts} holds how each role reads from either side.
 */
public enum ElementLinkType {

    /** The characters in an event, and how they're involved. */
    EVENT_CHARACTER(ElementKind.EVENT, ElementKind.CHARACTER,
            List.of("PARTICIPANT", "CAUSE", "WITNESS", "DIES"), "PARTICIPANT"),

    /** Where an event happens. */
    EVENT_LOCATION(ElementKind.EVENT, ElementKind.LOCATION, List.of("HAPPENS_AT"), "HAPPENS_AT"),

    /** Who owns, carries, made or looks after an object. */
    OBJECT_CHARACTER(ElementKind.OBJECT, ElementKind.CHARACTER,
            List.of("OWNER", "CARRIER", "CREATOR", "HANDLER", "OTHER"), "OWNER"),

    /** Where a character lives, was born or rules. */
    CHARACTER_LOCATION(ElementKind.CHARACTER, ElementKind.LOCATION,
            List.of("HOME", "BIRTHPLACE", "RULES", "OTHER"), "HOME"),

    /** Where an object is kept, was made or was found. */
    OBJECT_LOCATION(ElementKind.OBJECT, ElementKind.LOCATION,
            List.of("KEPT_AT", "MADE_AT", "FOUND_AT", "OTHER"), "KEPT_AT"),

    /** The events an object is used, made, lost or destroyed in. */
    OBJECT_EVENT(ElementKind.OBJECT, ElementKind.EVENT,
            List.of("USED_IN", "MADE_IN", "LOST_IN", "DESTROYED_IN", "OTHER"), "USED_IN");

    private final ElementKind source;
    private final ElementKind target;
    private final List<String> roles;
    private final String defaultRole;

    ElementLinkType(ElementKind source, ElementKind target, List<String> roles, String defaultRole) {
        this.source = source;
        this.target = target;
        this.roles = roles;
        this.defaultRole = defaultRole;
    }

    public ElementKind source() {
        return source;
    }

    public ElementKind target() {
        return target;
    }

    /** The roles a link can have, in the order they're shown. */
    public List<String> roles() {
        return roles;
    }

    public String defaultRole() {
        return defaultRole;
    }

    /** "Object–character", for messages. */
    public String label() {
        return source.label() + "–" + target.noun();
    }

    /** The link type for two kinds, in either order; empty if they can't be linked. */
    public static Optional<ElementLinkType> between(ElementKind a, ElementKind b) {
        return Arrays.stream(values())
                .filter(type -> (type.source == a && type.target == b) || (type.source == b && type.target == a))
                .findFirst();
    }
}
