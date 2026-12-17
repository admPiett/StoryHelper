package com.storyhelper.service;

import com.storyhelper.dto.ChapterLinkRequest;
import com.storyhelper.dto.StoryLinkDtos.CharacterLink;
import com.storyhelper.dto.StoryLinkDtos.EventLink;
import com.storyhelper.dto.StoryLinkDtos.LocationLink;
import com.storyhelper.dto.StoryLinkDtos.ObjectLink;
import com.storyhelper.model.Character;
import com.storyhelper.model.Event;
import com.storyhelper.model.Location;
import com.storyhelper.model.StoryObject;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.EventRepository;
import com.storyhelper.repository.LocationRepository;
import com.storyhelper.repository.StoryLink;
import com.storyhelper.repository.StoryLinkRepository;
import com.storyhelper.repository.StoryObjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * What chapter and book pages share about their characters, events and locations: loading them with
 * their role and notes, checking a requested role and notes, and saving.
 */
@Service
@RequiredArgsConstructor
public class StoryLinkService {

    private static final int NOTES_MAX = 5000;

    /** A request's role, key flag and notes, checked. */
    public record Details(String role, boolean important, String notes) {
    }

    private final StoryLinkRepository linkRepository;
    private final CharacterRepository characterRepository;
    private final EventRepository eventRepository;
    private final LocationRepository locationRepository;
    private final StoryObjectRepository objectRepository;

    // --- Loading ---

    /** Linked characters, POV first, then by role and name. */
    public Mono<List<CharacterLink>> characters(StoryLink link, Long parentId) {
        return linked(link, parentId, characterRepository::findAllById, Character::getId)
                .map(rows -> rows.stream()
                        .map(r -> new CharacterLink(r.target().getId(), CharacterNames.displayName(r.target()),
                                r.row().role(), r.row().notes()))
                        .sorted(Comparator.comparing((CharacterLink c) -> rank(ChapterLinkRoles.CHARACTER, c.role()))
                                .thenComparing(CharacterLink::name, String.CASE_INSENSITIVE_ORDER))
                        .toList());
    }

    /** Linked events that aren't deleted, by start date. */
    public Mono<List<EventLink>> events(StoryLink link, Long parentId) {
        return linked(link, parentId, eventRepository::findAllById, Event::getId)
                .map(rows -> rows.stream()
                        .filter(r -> !Boolean.TRUE.equals(r.target().getIsDeleted()))
                        .map(r -> new EventLink(r.target().getId(), r.target().getName(), r.target().getType(),
                                r.target().getStartDay(), r.target().getEndDay(), r.target().getTimelineSeriesId(),
                                r.row().role(), r.row().important(), r.row().notes()))
                        .sorted(Comparator.comparing(EventLink::startDay, Comparator.nullsLast(Integer::compareTo))
                                .thenComparing(EventLink::name, String.CASE_INSENSITIVE_ORDER))
                        .toList());
    }

    /** Linked locations that aren't deleted, by role and name. */
    public Mono<List<LocationLink>> locations(StoryLink link, Long parentId) {
        return linked(link, parentId, locationRepository::findAllById, Location::getId)
                .map(rows -> rows.stream()
                        .filter(r -> !Boolean.TRUE.equals(r.target().getIsDeleted()))
                        .map(r -> new LocationLink(r.target().getId(), r.target().getName(), r.target().getType(),
                                r.row().role(), r.row().important(), r.row().notes()))
                        .sorted(Comparator.comparing((LocationLink l) -> rank(ChapterLinkRoles.LOCATION, l.role()))
                                .thenComparing(LocationLink::name, String.CASE_INSENSITIVE_ORDER))
                        .toList());
    }

    /** Linked objects, key ones first, then by role and name. */
    public Mono<List<ObjectLink>> objects(StoryLink link, Long parentId) {
        return linked(link, parentId, objectRepository::findAllById, StoryObject::getId)
                .map(rows -> rows.stream()
                        .map(r -> new ObjectLink(r.target().getId(), r.target().getName(), r.target().getCategory(),
                                r.row().role(), r.row().important(), r.row().notes()))
                        .sorted(Comparator.comparing((ObjectLink o) -> !o.important())
                                .thenComparing(o -> rank(ChapterLinkRoles.OBJECT, o.role()))
                                .thenComparing(ObjectLink::name, String.CASE_INSENSITIVE_ORDER))
                        .toList());
    }

    private record Linked<T>(StoryLinkRepository.Row row, T target) {
    }

    private <T> Mono<List<Linked<T>>> linked(StoryLink link, Long parentId,
                                             Function<List<Long>, Flux<T>> loader, Function<T, Long> idOf) {
        return linkRepository.findByParent(link, parentId).collectList()
                .flatMap(rows -> rows.isEmpty()
                        ? Mono.just(List.<Linked<T>>of())
                        : loader.apply(rows.stream().map(StoryLinkRepository.Row::targetId).toList())
                                .collectMap(idOf, Function.identity())
                                .map(targets -> rows.stream()
                                        .filter(row -> targets.containsKey(row.targetId()))
                                        .map(row -> new Linked<>(row, targets.get(row.targetId())))
                                        .toList()));
    }

    // --- Saving ---

    /**
     * Checks a request against the roles allowed for the link. Throws 400 (call inside Mono.defer).
     * A missing role gets the default; the key flag only applies to links that have one.
     */
    public static Details details(StoryLink link, ChapterLinkRequest request) {
        List<String> allowed = switch (link) {
            case CHAPTER_CHARACTER, BOOK_CHARACTER -> ChapterLinkRoles.CHARACTER;
            case CHAPTER_EVENT, BOOK_EVENT -> ChapterLinkRoles.EVENT;
            case CHAPTER_LOCATION, BOOK_LOCATION -> ChapterLinkRoles.LOCATION;
            case CHAPTER_OBJECT, BOOK_OBJECT -> ChapterLinkRoles.OBJECT;
            case OBJECT_CHARACTER -> StoryObject.CHARACTER_ROLES;
        };
        String fallback = switch (link) {
            case CHAPTER_CHARACTER, BOOK_CHARACTER -> ChapterLinkRoles.DEFAULT_CHARACTER_ROLE;
            case CHAPTER_EVENT, BOOK_EVENT -> ChapterLinkRoles.DEFAULT_EVENT_ROLE;
            case CHAPTER_LOCATION, BOOK_LOCATION -> ChapterLinkRoles.DEFAULT_LOCATION_ROLE;
            case CHAPTER_OBJECT, BOOK_OBJECT -> ChapterLinkRoles.DEFAULT_OBJECT_ROLE;
            case OBJECT_CHARACTER -> StoryObject.DEFAULT_CHARACTER_ROLE;
        };
        String label = switch (link) {
            case CHAPTER_CHARACTER, BOOK_CHARACTER -> "Character";
            case CHAPTER_EVENT, BOOK_EVENT -> "Event";
            case CHAPTER_LOCATION, BOOK_LOCATION -> "Location";
            case CHAPTER_OBJECT, BOOK_OBJECT -> "Object";
            case OBJECT_CHARACTER -> "Character";
        };

        String role = request == null || request.role() == null || request.role().isBlank() ? fallback : request.role();
        if (!allowed.contains(role)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, label + " role must be one of: " + String.join(", ", allowed));
        }
        String notes = request == null || request.notes() == null || request.notes().isBlank() ? null : request.notes().trim();
        if (notes != null && notes.length() > NOTES_MAX) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Notes must be at most " + NOTES_MAX + " characters");
        }
        boolean important = link.hasImportant() && request != null && Boolean.TRUE.equals(request.important());
        return new Details(role, important, notes);
    }

    public Mono<Void> save(StoryLink link, Long parentId, Long targetId, Details details) {
        return linkRepository.save(link, parentId, targetId, details.role(), details.important(), details.notes());
    }

    /** Unlinks, or fails with 404 if it wasn't linked. */
    public Mono<Void> remove(StoryLink link, Long parentId, Long targetId, String parentLabel) {
        return linkRepository.delete(link, parentId, targetId)
                .flatMap(deleted -> deleted == 0
                        ? Mono.<Void>error(new ResponseStatusException(HttpStatus.NOT_FOUND, "That isn't linked to this " + parentLabel))
                        : Mono.empty());
    }

    private static int rank(List<String> roles, String role) {
        int index = roles.indexOf(role);
        return index < 0 ? roles.size() : index;
    }
}
