package com.storyhelper.model;

import java.util.Arrays;

/**
 * A relationship as seen from one event. Each kind maps onto a stored type and a direction:
 * "A AFTER B" is stored as "B BEFORE A". SAME_TIME and RELATED_TO are symmetric.
 * BEFORE and SAME_TIME place events on the timeline (see {@link com.storyhelper.service.Timeline}).
 */
public enum EventRelationKind {
    BEFORE("Before", "BEFORE", false, false),
    AFTER("After", "BEFORE", true, false),
    SAME_TIME_AS("At the same time as", "SAME_TIME", false, true),
    CAUSES("Causes", "CAUSES", false, false),
    CAUSED_BY("Caused by", "CAUSES", true, false),
    PART_OF("Part of", "PART_OF", false, false),
    PARENT_OF("Parent of", "PART_OF", true, false),
    RELATED_TO("Related to", "RELATED_TO", false, true);

    public static final String STORED_BEFORE = "BEFORE";
    public static final String STORED_SAME_TIME = "SAME_TIME";

    private final String label;
    private final String storedType;
    private final boolean reversed;
    private final boolean symmetric;

    EventRelationKind(String label, String storedType, boolean reversed, boolean symmetric) {
        this.label = label;
        this.storedType = storedType;
        this.reversed = reversed;
        this.symmetric = symmetric;
    }

    public String getLabel() {
        return label;
    }

    public String getStoredType() {
        return storedType;
    }

    /** True when the viewing event is the stored target rather than the source. */
    public boolean isReversed() {
        return reversed;
    }

    public boolean isSymmetric() {
        return symmetric;
    }

    /** Before/After and At the same time as: checked against dates and each other as a whole timeline. */
    public boolean isTimeline() {
        return STORED_BEFORE.equals(storedType) || STORED_SAME_TIME.equals(storedType);
    }

    /** Causes and Part of must not form loops: an event cannot, through a chain, cause or contain itself. */
    public boolean isAcyclic() {
        return !symmetric && !isTimeline();
    }

    /** The kind a stored relationship has when viewed from one of its two events. */
    public static EventRelationKind forViewer(String storedType, boolean viewerIsSource) {
        return Arrays.stream(values())
                .filter(kind -> kind.storedType.equals(storedType))
                .filter(kind -> kind.isSymmetric() || kind.reversed != viewerIsSource)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Unknown event relationship type: " + storedType));
    }
}
