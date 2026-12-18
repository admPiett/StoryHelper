package com.storyhelper.service;

import com.storyhelper.dto.PeriodDtos.Bound;
import com.storyhelper.dto.PeriodDtos.BoundRequest;
import com.storyhelper.dto.PeriodDtos.BoundType;
import com.storyhelper.dto.PeriodDtos.Edge;
import com.storyhelper.dto.PeriodDtos.Period;
import com.storyhelper.dto.PeriodDtos.PeriodRequest;
import com.storyhelper.model.StoryElement;
import com.storyhelper.repository.ElementLinkRepository;
import com.storyhelper.repository.ElementSeriesRepository;
import com.storyhelper.repository.RelationshipPeriodRepository;
import com.storyhelper.repository.RelationshipPeriodRepository.BoundValues;
import com.storyhelper.repository.RelationshipPeriodRepository.Owner;
import com.storyhelper.repository.RelationshipPeriodRepository.PeriodValues;
import com.storyhelper.repository.RelationshipPeriodRepository.Stored;
import com.storyhelper.repository.RelationshipPeriodRepository.StoredBound;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.util.function.Tuples;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Periods of relationships: when a relationship is true. A period's bounds are all on one series'
 * timeline. A bound is a day, or the start or end of an event or chapter plus an offset, which
 * follows it as it moves; it resolves to a day, or to nothing while the event or chapter has no days.
 * Both bounds are inclusive.
 */
@Service
@RequiredArgsConstructor
public class PeriodService {

    private final RelationshipPeriodRepository periods;
    private final ElementSeriesRepository seriesLinks;
    private final ElementLinkRepository links;

    /** A checked bound and the day it resolves to now. */
    private record Checked(BoundValues bound, Integer resolvedDay) {
    }

    // --- Checking a requested period ---

    /**
     * Checks a requested period between two elements. Empty when it has no bounds: the relationship
     * is always true. 400 when its timeline can't be worked out or isn't one both elements are in,
     * a bound is incomplete or off the timeline, or it ends before it starts; 404 for a missing
     * event or chapter.
     */
    public Mono<Optional<PeriodValues>> check(PeriodRequest request, StoryElement a, StoryElement b) {
        if (request == null || (request.start() == null && request.end() == null)) {
            return Mono.just(Optional.empty());
        }
        return seriesLinks.findSeriesIds(a.id()).collectList()
                .zipWith(seriesLinks.findSeriesIds(b.id()).collectList())
                .flatMap(series -> {
                    List<Long> shared = new ArrayList<>(series.getT1());
                    shared.retainAll(series.getT2());
                    return Mono.defer(() -> {
                        Long timeline = timeline(request.timelineSeriesId(), shared, a, b);
                        return checkBound(request.start(), Edge.START, timeline)
                                .map(Optional::of).defaultIfEmpty(Optional.empty())
                                .zipWith(checkBound(request.end(), Edge.END, timeline)
                                        .map(Optional::of).defaultIfEmpty(Optional.empty()))
                                .map(bounds -> {
                                    Checked start = bounds.getT1().orElse(null);
                                    Checked end = bounds.getT2().orElse(null);
                                    if (start != null && end != null && start.resolvedDay() != null && end.resolvedDay() != null
                                            && end.resolvedDay() < start.resolvedDay()) {
                                        throw badRequest("The period can't end before it starts: it starts on day "
                                                + start.resolvedDay() + " and ends on day " + end.resolvedDay());
                                    }
                                    return Optional.of(new PeriodValues(timeline,
                                            start == null ? null : start.bound(), end == null ? null : end.bound()));
                                });
                    });
                });
    }

    /** The timeline a period is on: the one asked for, which both must be in, or their only shared series. */
    private static Long timeline(Long requested, List<Long> shared, StoryElement a, StoryElement b) {
        String pair = "\"" + a.name() + "\" and \"" + b.name() + "\"";
        if (requested != null) {
            if (!shared.contains(requested)) {
                throw badRequest(pair + " aren't both in that series, so their period can't be on its timeline");
            }
            return requested;
        }
        if (shared.isEmpty()) {
            throw badRequest(pair + " aren't in a series together, so there's no timeline for their period");
        }
        if (shared.size() > 1) {
            throw badRequest(pair + " are in more than one series together: choose which series' timeline the period is on");
        }
        return shared.get(0);
    }

    private Mono<Checked> checkBound(BoundRequest request, Edge side, Long timeline) {
        if (request == null) {
            return Mono.empty();
        }
        return Mono.defer(() -> {
            String which = side == Edge.START ? "start" : "end";
            if (request.type() == null) {
                throw badRequest("Say what the period's " + which + " is: a day, an event or a chapter");
            }
            int offset = request.offset() == null ? 0 : request.offset();
            requireDay(offset, "offset");
            Edge edge = request.edge() == null ? side : request.edge();
            return switch (request.type()) {
                case DAY -> {
                    if (request.day() == null) {
                        throw badRequest("Give the day the period " + (side == Edge.START ? "starts" : "ends") + " on");
                    }
                    requireDay(request.day(), "day");
                    yield Mono.just(new Checked(new BoundValues(BoundType.DAY, request.day(), null, null, null, 0), request.day()));
                }
                case EVENT -> {
                    if (request.eventId() == null) {
                        throw badRequest("Choose the event the period's " + which + " follows");
                    }
                    yield periods.findEvent(request.eventId())
                            .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                                    "Event not found with id: " + request.eventId())))
                            .flatMap(event -> onTimeline(event, timeline).thenReturn(event))
                            .map(event -> new Checked(new BoundValues(BoundType.EVENT, null, event.id(), null, edge, offset),
                                    resolve(edge, offset, event.startDay(), event.endDay(), event.timelineSeriesId(), timeline)));
                }
                case CHAPTER -> {
                    if (request.chapterId() == null) {
                        throw badRequest("Choose the chapter the period's " + which + " follows");
                    }
                    yield periods.findChapter(request.chapterId())
                            .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND,
                                    "Chapter not found with id: " + request.chapterId())))
                            .map(chapter -> {
                                if (!chapter.seriesId().equals(timeline)) {
                                    throw badRequest("Chapter " + chapter.number() + ", \"" + chapter.title()
                                            + "\", is in another series: the period's timeline is a different one");
                                }
                                return new Checked(new BoundValues(BoundType.CHAPTER, null, null, chapter.id(), edge, offset),
                                        resolve(edge, offset, chapter.startDay(), chapter.endDay(), chapter.seriesId(), timeline));
                            });
                }
            };
        });
    }

    /** An event's days must be on the timeline; an undated event must at least be in that series. */
    private Mono<Void> onTimeline(RelationshipPeriodRepository.EventAnchor event, Long timeline) {
        if (event.timelineSeriesId() != null) {
            return event.timelineSeriesId().equals(timeline)
                    ? Mono.empty()
                    : Mono.error(badRequest("\"" + event.name() + "\"'s days are on another series' timeline"));
        }
        return seriesLinks.exists(event.id(), timeline)
                .flatMap(in -> in ? Mono.<Void>empty()
                        : Mono.error(badRequest("\"" + event.name() + "\" isn't in the series the period's timeline belongs to")));
    }

    private static void requireDay(int value, String what) {
        if (Math.abs(value) > StoryDayService.DAY_LIMIT) {
            throw badRequest("The " + what + " must be between -" + StoryDayService.DAY_LIMIT + " and " + StoryDayService.DAY_LIMIT);
        }
    }

    // --- Reading stored periods ---

    /** The periods of many relationships of one sort, resolved and keyed by their ids. */
    public Mono<Map<Long, Period>> periodsOf(Owner owner, Collection<Long> ownerIds) {
        return periods.findByOwners(owner, ownerIds)
                .map(found -> {
                    Map<Long, Period> result = new HashMap<>();
                    found.forEach((id, stored) -> result.put(id, toResponse(stored)));
                    return result;
                });
    }

    /** The series both elements are in, in id order: the timelines a period between them can be on. */
    public static List<Long> shared(Map<Long, List<Long>> seriesIds, Long a, Long b) {
        List<Long> shared = new ArrayList<>(seriesIds.getOrDefault(a, List.of()));
        shared.retainAll(seriesIds.getOrDefault(b, List.of()));
        return shared.stream().distinct().sorted().toList();
    }

    /** A stored period with its bounds resolved. */
    public Period toResponse(Stored stored) {
        Bound start = toBound(stored.start(), stored.timelineSeriesId());
        Bound end = toBound(stored.end(), stored.timelineSeriesId());
        boolean endsBeforeStart = start != null && end != null && start.resolvedDay() != null && end.resolvedDay() != null
                && end.resolvedDay() < start.resolvedDay();
        return new Period(stored.timelineSeriesId(), start, end, endsBeforeStart);
    }

    /** The day a stored bound resolves to on the timeline, or null. */
    public static Integer resolve(StoredBound bound, Long timeline) {
        if (bound == null) {
            return null;
        }
        if (bound.type() == BoundType.DAY) {
            return timeline == null ? null : bound.day();
        }
        return resolve(bound.edge(), bound.offset(), bound.anchorStart(), bound.anchorEnd(), bound.anchorSeriesId(), timeline);
    }

    /**
     * The day the start or end of an event or chapter, plus the offset, falls on. One with a single day
     * uses it for both ends. Null when it has no days, or they're on another timeline.
     */
    private static Integer resolve(Edge edge, int offset, Integer startDay, Integer endDay, Long anchorSeries, Long timeline) {
        if (timeline == null || (anchorSeries != null && !anchorSeries.equals(timeline))) {
            return null;
        }
        Integer day = edge == Edge.END ? (endDay != null ? endDay : startDay) : (startDay != null ? startDay : endDay);
        return day == null ? null : day + offset;
    }

    private static Bound toBound(StoredBound bound, Long timeline) {
        // An event or chapter bound whose event or chapter is gone reads as open.
        if (bound == null || followsNothing(bound)) {
            return null;
        }
        boolean anchored = bound.type() != BoundType.DAY;
        return new Bound(bound.type(), anchored ? null : bound.day(), bound.eventId(), bound.chapterId(),
                bound.name(), bound.chapterNumber(), bound.bookTitle(), anchored ? bound.edge() : null,
                anchored ? bound.offset() : null, resolve(bound, timeline));
    }

    private static boolean followsNothing(StoredBound bound) {
        return (bound.type() == BoundType.EVENT && bound.eventId() == null)
                || (bound.type() == BoundType.CHAPTER && bound.chapterId() == null);
    }

    // --- Keeping days when what bounds follow is deleted ---

    /** Before an event is deleted: its bounds keep the days they resolve to. */
    public Mono<Void> freezeEvent(Long eventId) {
        return freeze(periods.findFollowingEvent(eventId),
                bound -> bound.type() == BoundType.EVENT && Objects.equals(bound.eventId(), eventId));
    }

    /** Before a chapter is deleted: its bounds keep the days they resolve to. */
    public Mono<Void> freezeChapter(Long chapterId) {
        return freeze(periods.findFollowingChapters(null, chapterId),
                bound -> bound.type() == BoundType.CHAPTER && Objects.equals(bound.chapterId(), chapterId));
    }

    /** Before a book is deleted: the bounds of its chapters keep the days they resolve to. */
    public Mono<Void> freezeBook(Long bookId) {
        return periods.findChapterIds(bookId).collectList()
                .flatMap(chapterIds -> freeze(periods.findFollowingChapters(bookId, null),
                        bound -> bound.type() == BoundType.CHAPTER && chapterIds.contains(bound.chapterId())));
    }

    private Mono<Void> freeze(Flux<Stored> following, java.util.function.Predicate<StoredBound> follows) {
        return following
                .concatMap(stored -> Flux.just(Tuples.of("start", Optional.ofNullable(stored.start())),
                                Tuples.of("end", Optional.ofNullable(stored.end())))
                        .filter(side -> side.getT2().filter(follows).isPresent())
                        .concatMap(side -> freezeBound(stored, side.getT1(), side.getT2().get())))
                .then();
    }

    private Mono<Void> freezeBound(Stored stored, String side, StoredBound bound) {
        Integer day = resolve(bound, stored.timelineSeriesId());
        if (day != null) {
            return periods.replaceBound(stored.id(), side, new BoundValues(BoundType.DAY, day, null, null, null, 0));
        }
        String what = (bound.type() == BoundType.EVENT ? "the event \"" + bound.name() + "\""
                : "chapter " + bound.chapterNumber() + ", \"" + bound.name() + "\"");
        String note = "Its " + side + " followed " + what + ", which was deleted before it had a day.";
        // Only links between elements have notes; other relationships just lose the bound.
        return periods.replaceBound(stored.id(), side, null)
                .then(stored.owner() == Owner.ELEMENT_LINK ? links.appendNote(stored.ownerId(), note) : Mono.empty());
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
