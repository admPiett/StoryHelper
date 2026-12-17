package com.storyhelper.service;

import com.storyhelper.model.EventRelationKind;
import com.storyhelper.model.EventRelationship;

import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * The order of events in story time, worked out from their dates and their Before/After and
 * At the same time as relationships. Both dates are optional, so an undated event is placed by its
 * relationships alone.
 *
 * <ul>
 *   <li>Events at the same time as each other form a group that takes one place in the order.
 *       Dated events can only be at the same time if their date ranges overlap; the group counts
 *       from its earliest start.</li>
 *   <li>Before/After between groups must not form a loop, and must not put a later date before an
 *       earlier one, directly or through a chain of undated events.</li>
 *   <li>The order follows the relationships; otherwise groups go by date (an undated group borrows
 *       the latest date before it, or failing that the earliest date after it), then by id.
 *       Groups with no date to go by come last.</li>
 * </ul>
 */
public final class Timeline {

    /** An event's place on the timeline. Its anchor is the start date, or the end date when only that is known. */
    public record Entry(Long id, String name, LocalDate startDate, LocalDate endDate) {

        LocalDate anchor() {
            return startDate != null ? startDate : endDate;
        }

        LocalDate last() {
            return endDate != null ? endDate : anchor();
        }
    }

    private static final class Group {
        final List<Entry> members = new ArrayList<>();
        final Set<Group> after = new LinkedHashSet<>();
        final Set<Group> before = new LinkedHashSet<>();
        Entry earliest;          // member with the earliest anchor, if any member is dated
        Long minId;
        Entry latestUpTo;        // latest-dated entry in this group or any group before it
        LocalDate earliestFrom;  // earliest date in any group after it

        LocalDate date() {
            return earliest == null ? null : earliest.anchor();
        }
    }

    private final List<Long> order;
    private final String conflict;

    private Timeline(List<Long> order, String conflict) {
        this.order = order;
        this.conflict = conflict;
    }

    /** Builds the timeline; relationships that aren't Before or At the same time as, or name unknown events, are ignored. */
    public static Timeline of(Collection<Entry> entries, Collection<EventRelationship> relationships) {
        Map<Long, Entry> byId = new LinkedHashMap<>();
        entries.stream().sorted(Comparator.comparing(Entry::id)).forEach(entry -> byId.put(entry.id(), entry));
        List<EventRelationship> links = relationships.stream()
                .filter(r -> byId.containsKey(r.getSourceEventId()) && byId.containsKey(r.getTargetEventId()))
                .filter(r -> EventRelationKind.STORED_BEFORE.equals(r.getRelationshipType())
                        || EventRelationKind.STORED_SAME_TIME.equals(r.getRelationshipType()))
                .sorted(Comparator.comparing(EventRelationship::getSourceEventId).thenComparing(EventRelationship::getTargetEventId))
                .toList();

        String conflict = null;

        // Group events that happen at the same time.
        Map<Long, Long> parent = new HashMap<>();
        byId.keySet().forEach(id -> parent.put(id, id));
        for (EventRelationship link : links) {
            if (!EventRelationKind.STORED_SAME_TIME.equals(link.getRelationshipType())) {
                continue;
            }
            Entry a = byId.get(link.getSourceEventId());
            Entry b = byId.get(link.getTargetEventId());
            if (conflict == null && a.anchor() != null && b.anchor() != null
                    && (a.anchor().isAfter(b.last()) || b.anchor().isAfter(a.last()))) {
                conflict = quote(a) + " and " + quote(b) + " can't happen at the same time: their dates don't overlap";
            }
            parent.put(find(parent, a.id()), find(parent, b.id()));
        }

        Map<Long, Group> groups = new LinkedHashMap<>();
        for (Entry entry : byId.values()) {
            Group group = groups.computeIfAbsent(find(parent, entry.id()), root -> new Group());
            group.members.add(entry);
            if (group.minId == null) {
                group.minId = entry.id();
            }
            if (entry.anchor() != null && (group.earliest == null || entry.anchor().isBefore(group.earliest.anchor()))) {
                group.earliest = entry;
            }
        }

        for (EventRelationship link : links) {
            if (!EventRelationKind.STORED_BEFORE.equals(link.getRelationshipType())) {
                continue;
            }
            Group from = groups.get(find(parent, link.getSourceEventId()));
            Group to = groups.get(find(parent, link.getTargetEventId()));
            if (from == to) {
                if (conflict == null) {
                    conflict = quote(byId.get(link.getSourceEventId())) + " can't come before "
                            + quote(byId.get(link.getTargetEventId())) + ": they happen at the same time";
                }
                continue;
            }
            from.after.add(to);
            to.before.add(from);
        }

        // Topological order (plain), to check for loops and carry dates along the chains.
        List<Group> topo = topologicalOrder(groups.values(), Comparator.comparing(g -> g.minId));
        if (topo.size() < groups.size() && conflict == null) {
            conflict = "That would create a loop of Before/After relationships";
        }

        for (Group group : topo) {
            Entry latestBefore = null;
            for (Group previous : group.before) {
                latestBefore = later(latestBefore, previous.latestUpTo);
            }
            if (conflict == null && latestBefore != null && group.date() != null && latestBefore.anchor().isAfter(group.date())) {
                conflict = quote(latestBefore) + " (" + latestBefore.anchor() + ") would have to come before "
                        + quote(group.earliest) + " (" + group.date() + "), but it starts later";
            }
            group.latestUpTo = later(latestBefore, group.earliest);
        }
        for (int i = topo.size() - 1; i >= 0; i--) {
            Group group = topo.get(i);
            for (Group next : group.after) {
                group.earliestFrom = earlier(group.earliestFrom, earlier(next.date(), next.earliestFrom));
            }
        }

        // Display order: relationships first, then each group's own or borrowed date, then id.
        Map<Group, LocalDate> sortDate = new HashMap<>();
        for (Group group : groups.values()) {
            LocalDate date = group.date();
            if (date == null) {
                Entry latestBefore = null;
                for (Group previous : group.before) {
                    latestBefore = later(latestBefore, previous.latestUpTo);
                }
                date = latestBefore != null ? latestBefore.anchor() : group.earliestFrom;
            }
            sortDate.put(group, date);
        }
        Comparator<Group> display = Comparator
                .comparing((Group g) -> sortDate.get(g), Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(g -> g.minId);

        List<Group> ordered = topologicalOrder(groups.values(), display);
        if (ordered.size() < groups.size()) {
            // Only reachable with inconsistent stored data: list the rest by date rather than drop them.
            Set<Group> placed = new java.util.HashSet<>(ordered);
            groups.values().stream().filter(g -> !placed.contains(g)).sorted(display).forEach(ordered::add);
        }

        List<Long> order = new ArrayList<>();
        for (Group group : ordered) {
            group.members.stream()
                    .sorted(Comparator.comparing(Entry::anchor, Comparator.nullsLast(Comparator.naturalOrder()))
                            .thenComparing(Entry::id))
                    .forEach(entry -> order.add(entry.id()));
        }
        return new Timeline(List.copyOf(order), conflict);
    }

    /** Every event, first to last. */
    public List<Long> order() {
        return order;
    }

    /** Why the dates and relationships can't all be true, if they can't. */
    public Optional<String> conflict() {
        return Optional.ofNullable(conflict);
    }

    private static List<Group> topologicalOrder(Collection<Group> groups, Comparator<Group> priority) {
        Map<Group, Integer> waiting = new HashMap<>();
        PriorityQueue<Group> ready = new PriorityQueue<>(priority);
        for (Group group : groups) {
            waiting.put(group, group.before.size());
            if (group.before.isEmpty()) {
                ready.add(group);
            }
        }
        List<Group> result = new ArrayList<>();
        while (!ready.isEmpty()) {
            Group group = ready.poll();
            result.add(group);
            for (Group next : group.after) {
                if (waiting.merge(next, -1, Integer::sum) == 0) {
                    ready.add(next);
                }
            }
        }
        return result;
    }

    private static Long find(Map<Long, Long> parent, Long id) {
        Deque<Long> path = new ArrayDeque<>();
        Long root = id;
        while (!parent.get(root).equals(root)) {
            path.push(root);
            root = parent.get(root);
        }
        for (Long node : path) {
            parent.put(node, root);
        }
        return root;
    }

    private static Entry later(Entry a, Entry b) {
        if (a == null) {
            return b;
        }
        if (b == null) {
            return a;
        }
        return b.anchor().isAfter(a.anchor()) ? b : a;
    }

    private static LocalDate earlier(LocalDate a, LocalDate b) {
        if (a == null) {
            return b;
        }
        if (b == null) {
            return a;
        }
        return b.isBefore(a) ? b : a;
    }

    private static String quote(Entry entry) {
        return "\"" + entry.name() + "\"";
    }
}
