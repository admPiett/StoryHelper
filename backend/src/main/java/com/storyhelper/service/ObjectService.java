package com.storyhelper.service;

import com.storyhelper.dto.ChapterLinkRequest;
import com.storyhelper.dto.ObjectDtos.CharacterRole;
import com.storyhelper.dto.ObjectDtos.ObjectBook;
import com.storyhelper.dto.ObjectDtos.ObjectChapter;
import com.storyhelper.dto.ObjectDtos.ObjectCharacter;
import com.storyhelper.dto.ObjectDtos.ObjectDetailResponse;
import com.storyhelper.dto.ObjectDtos.ObjectRequest;
import com.storyhelper.dto.ObjectDtos.ObjectResponse;
import com.storyhelper.dto.PaginatedResponse;
import com.storyhelper.model.Book;
import com.storyhelper.model.Chapter;
import com.storyhelper.model.Character;
import com.storyhelper.model.Series;
import com.storyhelper.model.StoryObject;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.ChapterRepository;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.repository.StoryLink;
import com.storyhelper.repository.StoryLinkRepository;
import com.storyhelper.repository.StoryObjectQueryRepository;
import com.storyhelper.repository.StoryObjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * Objects: things in the story such as a ring, a sword or a horse. Each belongs to one series, and can
 * be tied to that series' characters (with a role and notes) and appear in its books and chapters.
 * An object in a chapter is in the chapter's book too.
 */
@Service
@RequiredArgsConstructor
public class ObjectService {

    private static final int NAME_MAX = 255;

    private final StoryObjectRepository objectRepository;
    private final StoryObjectQueryRepository queryRepository;
    private final StoryLinkRepository linkRepository;
    private final SeriesRepository seriesRepository;
    private final BookRepository bookRepository;
    private final ChapterRepository chapterRepository;
    private final CharacterRepository characterRepository;

    /** A request, checked: trimmed fields and each character's role and notes. */
    private record Checked(Long seriesId, String name, String category, String description,
                           Map<Long, StoryLinkService.Details> characters, List<Long> bookIds, List<Long> chapterIds) {
    }

    /** The links to save; bookIds includes the books of the chapters. */
    private record Links(Map<Long, StoryLinkService.Details> characters, Set<Long> bookIds, Set<Long> chapterIds) {
    }

    // --- Reading ---

    public Mono<PaginatedResponse<ObjectResponse>> getObjects(Integer page, Integer size, StoryObjectQueryRepository.Filter filter) {
        int safePage = page == null || page < 0 ? 0 : page;
        int safeSize = size == null || size < 1 ? 20 : Math.min(size, 100);

        return queryRepository.findIds(filter).collectList().flatMap(ids -> {
            long total = ids.size();
            List<Long> pageIds = ids.stream().skip((long) safePage * safeSize).limit(safeSize).toList();
            return objectRepository.findAllById(pageIds).collectMap(StoryObject::getId, Function.identity())
                    .flatMap(byId -> toResponses(pageIds.stream().map(byId::get).filter(Objects::nonNull).toList()))
                    .map(content -> {
                        int totalPages = (int) Math.ceil((double) total / safeSize);
                        return PaginatedResponse.<ObjectResponse>builder()
                                .content(content)
                                .pageNumber(safePage)
                                .pageSize(safeSize)
                                .totalElements(total)
                                .totalPages(totalPages)
                                .hasNext(safePage + 1 < totalPages)
                                .hasPrevious(safePage > 0 && total > 0)
                                .build();
                    });
        });
    }

    public Mono<ObjectDetailResponse> getObject(Long id) {
        return findOrNotFound(id).flatMap(this::toDetail);
    }

    // --- Writing ---

    @Transactional
    public Mono<ObjectDetailResponse> createObject(ObjectRequest request) {
        return Mono.defer(() -> {
            Checked checked = check(request);
            return requireSeries(checked.seriesId())
                    .then(requireFreeName(checked, null))
                    .then(resolveLinks(checked))
                    .flatMap(links -> {
                        LocalDateTime now = LocalDateTime.now();
                        StoryObject object = StoryObject.builder().createdAt(now).build();
                        return objectRepository.save(apply(object, checked, now))
                                .flatMap(saved -> saveLinks(saved.getId(), links).thenReturn(saved));
                    })
                    .flatMap(this::toDetail);
        });
    }

    @Transactional
    public Mono<ObjectDetailResponse> updateObject(Long id, ObjectRequest request) {
        return findOrNotFound(id).flatMap(existing -> Mono.defer(() -> {
            Checked checked = check(request);
            return requireSeries(checked.seriesId())
                    .then(requireFreeName(checked, id))
                    .then(resolveLinks(checked))
                    .flatMap(links -> objectRepository.save(apply(existing, checked, LocalDateTime.now()))
                            .flatMap(saved -> saveLinks(saved.getId(), links).thenReturn(saved)))
                    .flatMap(this::toDetail);
        }));
    }

    /** Deletes the object and all its links. */
    @Transactional
    public Mono<Void> deleteObject(Long id) {
        return findOrNotFound(id).flatMap(objectRepository::delete);
    }

    // --- Validation ---

    /** Throws 400 for a bad request (call inside Mono.defer). */
    private static Checked check(ObjectRequest request) {
        if (request == null) {
            throw badRequest("Name is required");
        }
        if (request.seriesId() == null) {
            throw badRequest("Choose the series the object belongs to");
        }
        String name = request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw badRequest("Name is required");
        }
        if (name.length() > NAME_MAX) {
            throw badRequest("Name must be at most " + NAME_MAX + " characters");
        }
        String category = request.category() == null ? "" : request.category().trim().toUpperCase(Locale.ROOT);
        if (!StoryObject.CATEGORIES.contains(category)) {
            throw badRequest("Category must be one of: " + String.join(", ", StoryObject.CATEGORIES));
        }
        String description = request.description() == null || request.description().isBlank() ? null : request.description().trim();

        Map<Long, StoryLinkService.Details> characters = new LinkedHashMap<>();
        for (CharacterRole character : request.characters() == null ? List.<CharacterRole>of() : request.characters()) {
            if (character == null || character.characterId() == null) {
                continue;
            }
            if (characters.containsKey(character.characterId())) {
                throw badRequest("Each character can only be listed once; use the notes for more than one role");
            }
            characters.put(character.characterId(), StoryLinkService.details(StoryLink.OBJECT_CHARACTER,
                    new ChapterLinkRequest(character.role(), null, character.notes())));
        }
        return new Checked(request.seriesId(), name, category, description, characters,
                clean(request.bookIds()), clean(request.chapterIds()));
    }

    private static List<Long> clean(List<Long> ids) {
        return ids == null ? List.of() : ids.stream().filter(Objects::nonNull).distinct().toList();
    }

    private Mono<Series> requireSeries(Long seriesId) {
        return seriesRepository.findById(seriesId)
                .filter(series -> !Boolean.TRUE.equals(series.getIsDeleted()))
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Series not found with id: " + seriesId)));
    }

    private Mono<Void> requireFreeName(Checked checked, Long excludeId) {
        return objectRepository.countByNameInSeries(checked.name(), checked.seriesId(), excludeId)
                .flatMap(clashes -> clashes > 0
                        ? Mono.<Void>error(badRequest("Another object in this series is already called \"" + checked.name() + "\""))
                        : Mono.empty());
    }

    /** Checks every character, book and chapter exists and is in the object's series, and adds the chapters' books. */
    private Mono<Links> resolveLinks(Checked checked) {
        Long seriesId = checked.seriesId();
        Mono<Void> characters = findAll(characterRepository.findAllById(checked.characters().keySet()), Character::getId,
                checked.characters().keySet(), "Character")
                .flatMap(found -> {
                    for (Character character : found.values()) {
                        if (!Objects.equals(character.getSeriesId(), seriesId)) {
                            return Mono.<Void>error(badRequest("\"" + CharacterNames.displayName(character) + "\" belongs to a different series"));
                        }
                    }
                    return Mono.empty();
                });
        Mono<Set<Long>> bookIds = findAll(chapterRepository.findAllById(checked.chapterIds()), Chapter::getId,
                checked.chapterIds(), "Chapter")
                .flatMap(chapters -> {
                    Set<Long> ids = new LinkedHashSet<>(checked.bookIds());
                    chapters.values().forEach(chapter -> ids.add(chapter.getBookId()));
                    return findAll(bookRepository.findAllById(ids), Book::getId, ids, "Book")
                            .flatMap(books -> {
                                for (Book book : books.values()) {
                                    if (!Objects.equals(book.getSeriesId(), seriesId)) {
                                        return Mono.<Set<Long>>error(badRequest("\"" + book.getTitle() + "\" belongs to a different series"));
                                    }
                                }
                                return Mono.just(ids);
                            });
                });
        return characters.then(bookIds)
                .map(books -> new Links(checked.characters(), books, new LinkedHashSet<>(checked.chapterIds())));
    }

    /** Everything asked for, by id, or 404 for the first missing one. */
    private static <T> Mono<Map<Long, T>> findAll(Flux<T> loaded, Function<T, Long> idOf, java.util.Collection<Long> wanted, String label) {
        if (wanted.isEmpty()) {
            return Mono.just(Map.of());
        }
        return loaded.collectMap(idOf, Function.identity()).flatMap(found -> {
            for (Long id : wanted) {
                if (!found.containsKey(id)) {
                    return Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, label + " not found with id: " + id));
                }
            }
            return Mono.just(found);
        });
    }

    // --- Saving ---

    private static StoryObject apply(StoryObject object, Checked checked, LocalDateTime now) {
        object.setSeriesId(checked.seriesId());
        object.setName(checked.name());
        object.setCategory(checked.category());
        object.setDescription(checked.description());
        object.setUpdatedAt(now);
        return object;
    }

    /**
     * Characters are replaced with their requested roles and notes. Books and chapters already linked
     * keep their role, key flag and notes; new ones get the defaults; ones no longer listed are unlinked.
     */
    private Mono<Void> saveLinks(Long objectId, Links links) {
        Mono<Void> characters = linkRepository.findByParent(StoryLink.OBJECT_CHARACTER, objectId)
                .map(StoryLinkRepository.Row::targetId)
                .filter(id -> !links.characters().containsKey(id))
                .concatMap(id -> linkRepository.delete(StoryLink.OBJECT_CHARACTER, objectId, id))
                .then(Flux.fromIterable(links.characters().entrySet())
                        .concatMap(entry -> linkRepository.save(StoryLink.OBJECT_CHARACTER, objectId, entry.getKey(),
                                entry.getValue().role(), false, entry.getValue().notes()))
                        .then());
        return characters
                .then(syncParents(StoryLink.BOOK_OBJECT, objectId, links.bookIds()))
                .then(syncParents(StoryLink.CHAPTER_OBJECT, objectId, links.chapterIds()));
    }

    private Mono<Void> syncParents(StoryLink link, Long objectId, Set<Long> wanted) {
        return linkRepository.findByTarget(link, objectId).map(StoryLinkRepository.Row::targetId).collectList()
                .flatMap(current -> Flux.fromIterable(current)
                        .filter(id -> !wanted.contains(id))
                        .concatMap(id -> linkRepository.delete(link, id, objectId))
                        .thenMany(Flux.fromIterable(wanted)
                                .filter(id -> !current.contains(id))
                                .concatMap(id -> linkRepository.save(link, id, objectId, ChapterLinkRoles.DEFAULT_OBJECT_ROLE, false, null)))
                        .then());
    }

    // --- Responses ---

    private Mono<List<ObjectResponse>> toResponses(List<StoryObject> objects) {
        if (objects.isEmpty()) {
            return Mono.just(List.of());
        }
        List<Long> ids = objects.stream().map(StoryObject::getId).toList();
        return Mono.zip(
                        linkRepository.countByParents(StoryLink.OBJECT_CHARACTER, ids),
                        linkRepository.countByTargets(StoryLink.BOOK_OBJECT, ids),
                        linkRepository.countByTargets(StoryLink.CHAPTER_OBJECT, ids),
                        owners(ids))
                .map(t -> objects.stream().map(object -> new ObjectResponse(object.getId(), object.getSeriesId(),
                                object.getName(), object.getCategory(), object.getDescription(),
                                t.getT4().getOrDefault(object.getId(), List.of()),
                                t.getT1().getOrDefault(object.getId(), 0),
                                t.getT2().getOrDefault(object.getId(), 0),
                                t.getT3().getOrDefault(object.getId(), 0),
                                object.getCreatedAt(), object.getUpdatedAt()))
                        .toList());
    }

    /** Each object's owners' names, alphabetically. */
    private Mono<Map<Long, List<String>>> owners(List<Long> objectIds) {
        return linkRepository.findByParentsAndRole(StoryLink.OBJECT_CHARACTER, objectIds, "OWNER").collectList()
                .flatMap(pairs -> pairs.isEmpty()
                        ? Mono.just(Map.<Long, List<String>>of())
                        : characterRepository.findAllById(pairs.stream().map(Map.Entry::getValue).distinct().toList())
                                .collectMap(Character::getId, CharacterNames::displayName)
                                .map(names -> {
                                    Map<Long, List<String>> byObject = new HashMap<>();
                                    for (Map.Entry<Long, Long> pair : pairs) {
                                        String name = names.get(pair.getValue());
                                        if (name != null) {
                                            byObject.computeIfAbsent(pair.getKey(), k -> new ArrayList<>()).add(name);
                                        }
                                    }
                                    byObject.values().forEach(list -> list.sort(String.CASE_INSENSITIVE_ORDER));
                                    return byObject;
                                }));
    }

    private Mono<ObjectDetailResponse> toDetail(StoryObject object) {
        Long id = object.getId();
        Mono<List<ObjectCharacter>> characters = linkRepository.findByParent(StoryLink.OBJECT_CHARACTER, id).collectList()
                .flatMap(rows -> characterRepository.findAllById(rows.stream().map(StoryLinkRepository.Row::targetId).toList())
                        .collectMap(Character::getId, Function.identity())
                        .map(found -> rows.stream()
                                .filter(row -> found.containsKey(row.targetId()))
                                .map(row -> new ObjectCharacter(row.targetId(), CharacterNames.displayName(found.get(row.targetId())),
                                        row.role(), row.notes()))
                                .sorted(Comparator.comparing((ObjectCharacter c) -> rank(StoryObject.CHARACTER_ROLES, c.role()))
                                        .thenComparing(ObjectCharacter::name, String.CASE_INSENSITIVE_ORDER))
                                .toList()));
        Mono<List<StoryLinkRepository.Row>> bookRows = linkRepository.findByTarget(StoryLink.BOOK_OBJECT, id).collectList();
        Mono<List<StoryLinkRepository.Row>> chapterRows = linkRepository.findByTarget(StoryLink.CHAPTER_OBJECT, id).collectList();
        Mono<Map<Long, Chapter>> chapters = chapterRows.flatMap(rows ->
                chapterRepository.findAllById(rows.stream().map(StoryLinkRepository.Row::targetId).toList())
                        .collectMap(Chapter::getId, Function.identity()));

        return Mono.zip(
                        seriesRepository.findById(object.getSeriesId()).map(Series::getTitle).defaultIfEmpty(""),
                        characters, bookRows, chapterRows, chapters)
                .flatMap(t -> {
                    // The books listed, and the books of the chapters listed.
                    Set<Long> bookIds = new HashSet<>();
                    t.getT3().forEach(row -> bookIds.add(row.targetId()));
                    t.getT5().values().forEach(chapter -> bookIds.add(chapter.getBookId()));
                    return bookRepository.findAllById(bookIds).collectMap(Book::getId, Function.identity()).map(books -> {
                        List<ObjectBook> bookLinks = t.getT3().stream()
                                .filter(row -> books.containsKey(row.targetId()))
                                .map(row -> {
                                    Book book = books.get(row.targetId());
                                    return new ObjectBook(book.getId(), book.getTitle(), book.getOrderNumber(),
                                            row.role(), row.important(), row.notes());
                                })
                                .sorted(Comparator.comparing(ObjectBook::orderNumber, Comparator.nullsLast(Integer::compareTo)))
                                .toList();
                        List<ObjectChapter> chapterLinks = t.getT4().stream()
                                .filter(row -> t.getT5().containsKey(row.targetId()))
                                .map(row -> {
                                    Chapter chapter = t.getT5().get(row.targetId());
                                    Book book = books.get(chapter.getBookId());
                                    return new ObjectChapter(chapter.getId(), chapter.getTitle(), chapter.getOrderNumber(),
                                            chapter.getBookId(), book == null ? null : book.getTitle(),
                                            book == null ? null : book.getOrderNumber(),
                                            row.role(), row.important(), row.notes());
                                })
                                .sorted(Comparator.comparing(ObjectChapter::bookOrderNumber, Comparator.nullsLast(Integer::compareTo))
                                        .thenComparing(ObjectChapter::orderNumber, Comparator.nullsLast(Integer::compareTo)))
                                .toList();
                        return new ObjectDetailResponse(id, object.getSeriesId(), t.getT1(), object.getName(),
                                object.getCategory(), object.getDescription(), t.getT2(), bookLinks, chapterLinks,
                                object.getCreatedAt(), object.getUpdatedAt());
                    });
                });
    }

    // --- Helpers ---

    private Mono<StoryObject> findOrNotFound(Long id) {
        return objectRepository.findById(id)
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Object not found with id: " + id)));
    }

    private static int rank(List<String> roles, String role) {
        int index = roles.indexOf(role);
        return index < 0 ? roles.size() : index;
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
