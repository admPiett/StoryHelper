package com.storyhelper.model;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * The pairs of kinds that can be linked in {@code element_links}, each with the direction it's
 * stored in and its own roles. A pair has one direction, so a link is never stored twice. Links
 * within a kind that has its own relationship table (characters, locations, events) are never
 * stored as element links.
 */
public enum ElementLinkType {

    /** The characters taking part in an event. */
    EVENT_CHARACTER(ElementKind.EVENT, ElementKind.CHARACTER, List.of("LINKED"), "LINKED"),

    /** Where an event happens. */
    EVENT_LOCATION(ElementKind.EVENT, ElementKind.LOCATION, List.of("LINKED"), "LINKED"),

    /** Who owns, carries, made or looks after an object. */
    OBJECT_CHARACTER(ElementKind.OBJECT, ElementKind.CHARACTER,
            List.of("OWNER", "CARRIER", "CREATOR", "HANDLER", "OTHER"), "OWNER");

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

    /** The link type for two kinds, in either order; empty if they can't be linked. */
    public static Optional<ElementLinkType> between(ElementKind a, ElementKind b) {
        return Arrays.stream(values())
                .filter(type -> (type.source == a && type.target == b) || (type.source == b && type.target == a))
                .findFirst();
    }
}
