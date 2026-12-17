package com.storyhelper;

import com.storyhelper.model.EventRelationship;
import com.storyhelper.service.Timeline;
import com.storyhelper.service.Timeline.Entry;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** The timeline order on its own, without a database. */
class TimelineTests {

    @Test
    void datedEventsGoByDateThenId() {
        Timeline timeline = Timeline.of(List.of(entry(3, "3000-01-01"), entry(1, "2000-01-01"), entry(2, "2000-01-01")), List.of());
        assertThat(timeline.order()).containsExactly(1L, 2L, 3L);
        assertThat(timeline.conflict()).isEmpty();
    }

    @Test
    void anUndatedEventBeforeADatedOneComesJustAheadOfIt() {
        // 4 is undated but must come before 2 (3020); 3 (3021) must not jump ahead of 2.
        Timeline timeline = Timeline.of(
                List.of(entry(1, "3019-01-01"), entry(2, "3020-01-01"), entry(3, "3021-01-01"), entry(4, null)),
                List.of(link(4, 2, "BEFORE")));
        assertThat(timeline.order()).containsExactly(1L, 4L, 2L, 3L);
    }

    @Test
    void relationshipsWinOverIdsForUndatedEvents() {
        Timeline timeline = Timeline.of(List.of(entry(1, null), entry(2, null), entry(3, null)),
                List.of(link(3, 2, "BEFORE"), link(2, 1, "BEFORE")));
        assertThat(timeline.order()).containsExactly(3L, 2L, 1L);
    }

    @Test
    void anEventWithOnlyAnEndDateIsPlacedByIt() {
        Timeline timeline = Timeline.of(
                List.of(entry(1, "2000-01-01"), new Entry(2L, "Ends", null, day("1500-01-01"))), List.of());
        assertThat(timeline.order()).containsExactly(2L, 1L);
    }

    @Test
    void aGroupAtTheSameTimeCountsFromItsEarliestStart() {
        Timeline timeline = Timeline.of(
                List.of(entry(1, "2000-03-01"), new Entry(2L, "Long", day("2000-01-01"), day("2000-12-31")),
                        entry(3, "2000-02-01")),
                List.of(link(1, 2, "SAME_TIME")));
        assertThat(timeline.order()).containsExactly(2L, 1L, 3L);
        assertThat(timeline.conflict()).isEmpty();
    }

    /** ISO dates in the tests, as day numbers. */
    private static Integer day(String isoDate) {
        return isoDate == null ? null : Math.toIntExact(LocalDate.parse(isoDate).toEpochDay());
    }

    private static Entry entry(long id, String start) {
        return new Entry(id, "E" + id, day(start), null);
    }

    private static EventRelationship link(long source, long target, String type) {
        return EventRelationship.builder().sourceEventId(source).targetEventId(target).relationshipType(type).build();
    }
}
