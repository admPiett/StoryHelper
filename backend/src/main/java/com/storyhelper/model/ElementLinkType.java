package com.storyhelper.model;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The pairs of kinds that can be linked in {@code element_links}, each with the direction it's
 * stored in and its own roles. A pair has one direction, so a link is never stored twice; it can be
 * made and read from either side. Links within a kind that has its own relationship table
 * (characters, locations, events) are never stored as element links. The frontend's
 * {@code lib/links.ts} holds how each role reads from either side.
 * <p>
 * A pair whose two ends are the same kind (organization–organization) gives and reads its roles as
 * seen from one end. Its reversed roles, such as {@code PARENT_OF}, are stored as another role
 * ({@code PART_OF}) with the two ends swapped, so the same link reads {@code PART_OF} from one end and
 * {@code PARENT_OF} from the other. Roles with no reverse, such as {@code ALLY}, read the same from both.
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
            List.of("USED_IN", "MADE_IN", "LOST_IN", "DESTROYED_IN", "OTHER"), "USED_IN"),

    /** The organizations a character belongs to, leads, founded, works for or fights. */
    CHARACTER_ORGANIZATION(ElementKind.CHARACTER, ElementKind.ORGANIZATION,
            List.of("MEMBER", "LEADER", "FOUNDER", "AGENT", "ENEMY", "OTHER"), "MEMBER"),

    /** Where an organization is, is based or rules. */
    ORGANIZATION_LOCATION(ElementKind.ORGANIZATION, ElementKind.LOCATION,
            List.of("LOCATED_AT", "LOCATED_WITHIN", "BASED_AT", "CONTROLS", "OTHER"), "LOCATED_AT"),

    /** The events an organization takes part in, causes, or is founded or dissolved in. */
    ORGANIZATION_EVENT(ElementKind.ORGANIZATION, ElementKind.EVENT,
            List.of("INVOLVED", "MAJOR_PARTICIPANT", "CAUSED", "FOUNDED_IN", "DISSOLVED_IN", "OTHER"), "INVOLVED"),

    /** The objects an organization owns, made, uses, seeks or guards, or has as its symbol. */
    ORGANIZATION_OBJECT(ElementKind.ORGANIZATION, ElementKind.OBJECT,
            List.of("OWNER", "CREATOR", "USER", "SEEKER", "GUARDIAN", "SYMBOL", "OTHER"), "OWNER"),

    /**
     * Organizations and each other. A part is stored as the source of {@code PART_OF}, and a successor
     * as the source of {@code SUCCESSOR_OF}; {@code PART_OF} links can't loop.
     */
    ORGANIZATION_ORGANIZATION(ElementKind.ORGANIZATION, ElementKind.ORGANIZATION,
            List.of("PART_OF", "PARENT_OF", "ALLY", "ENEMY", "RIVAL", "SUCCESSOR_OF", "PREDECESSOR_OF", "OTHER"), "PART_OF",
            Map.of("PARENT_OF", "PART_OF", "PREDECESSOR_OF", "SUCCESSOR_OF"), "PART_OF");

    private final ElementKind source;
    private final ElementKind target;
    private final List<String> roles;
    private final String defaultRole;
    private final Map<String, String> reversed;
    private final String acyclicRole;

    ElementLinkType(ElementKind source, ElementKind target, List<String> roles, String defaultRole) {
        this(source, target, roles, defaultRole, Map.of(), null);
    }

    ElementLinkType(ElementKind source, ElementKind target, List<String> roles, String defaultRole,
                    Map<String, String> reversed, String acyclicRole) {
        this.source = source;
        this.target = target;
        this.roles = roles;
        this.defaultRole = defaultRole;
        this.reversed = reversed;
        this.acyclicRole = acyclicRole;
    }

    public ElementKind source() {
        return source;
    }

    public ElementKind target() {
        return target;
    }

    /** The roles a link can have, in the order they're shown; for a same-kind pair, as seen from one end. */
    public List<String> roles() {
        return roles;
    }

    public String defaultRole() {
        return defaultRole;
    }

    /** Whether both ends are the same kind, so a role is given and read as seen from one end. */
    public boolean sameKind() {
        return source == target;
    }

    /** The role a link given this role (as seen from one end) is stored with. */
    public String storedRole(String role) {
        return reversed.getOrDefault(role, role);
    }

    /** Whether a link given this role is stored from the other end, as PARENT_OF is stored as the other's PART_OF. */
    public boolean storedFromOther(String role) {
        return reversed.containsKey(role);
    }

    /** How a stored role reads from the target's end: PART_OF reads PARENT_OF; ALLY reads ALLY. */
    public String roleFromTarget(String storedRole) {
        return reversed.entrySet().stream()
                .filter(entry -> entry.getValue().equals(storedRole))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElse(storedRole);
    }

    /** The stored role whose links can't form a loop (an organization part of itself), if there is one. */
    public Optional<String> acyclicRole() {
        return Optional.ofNullable(acyclicRole);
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
