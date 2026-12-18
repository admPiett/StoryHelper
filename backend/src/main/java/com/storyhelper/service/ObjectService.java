package com.storyhelper.service;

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
import com.storyhelper.model.ElementKind;
import com.storyhelper.model.ElementLinkType;
import com.storyhelper.model.Series;
import com.storyhelper.model.StoryObject;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.ChapterRepository;
import com.storyhelper.repository.CharacterRepository;
import com.storyhelper.repository.ElementLinkRepository;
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

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * Objects: things in the story such as a ring, a sword or a horse. Each belongs to one series, and can
 * be tied to that series' characters (with a role and notes) and appear in its books and chapters.
 * Books and chapters follow {@link ElementPlacementService}'s rules: an object in a chapter is in the
 * chapter's book too.
 */
@Service
@RequiredArgsConstructor
public class ObjectService {

    private static final int NAME_MAX = 255;

    private final StoryObjectRepository objectRepository;
    private final StoryObjectQueryRepository queryRepository;
    private final StoryLinkRepository storyLinks;
    private final ElementLinkService elementLinks;
    private final ElementPlacementService placement;
    private final SeriesRepository seriesRepository;
    private final BookRepository bookRepository;
    private final ChapterRepository chapterRepository;
    private final CharacterRepository characterRepository;

    /** A request, checked: trimmed fields and each character's role and notes. */
    private record Checked(Long seriesId, String name, String category, String description,
                           Map<Long, ElementLinkService.Details> characters, List<Long> bookIds, List<Long> chapterIds) {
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
                    .then(requireLinked(checked))
                    .then(placement.resolve(ElementKind.OBJECT, null, List.of(checked.seriesId()), checked.bookIds(), checked.chapterIds()))
                    .flatMap(target -> objectRepository.save(apply(new StoryObject(), checked))
                            .flatMap(saved -> placement.apply(ElementKind.OBJECT, saved.getId(), target)
                                    .then(elementLinks.replace(ElementLinkType.OBJECT_CHARACTER, saved.getId(), checked.characters()))
                                    .thenReturn(saved)))
                    .flatMap(this::toDetail);
        });
    }

    /** Moving the object to another series takes it out of the old series' books and chapters, as the form lists them. */
    @Transactional
    public Mono<ObjectDetailResponse> updateObject(Long id, ObjectRequest request) {
        return findOrNotFound(id).flatMap(existing -> Mono.defer(() -> {
            Checked checked = check(request);
            return requireSeries(checked.seriesId())
                    .then(requireFreeName(checked, id))
                    .then(requireLinked(checked))
                    .then(placement.resolve(ElementKind.OBJECT, id, List.of(checked.seriesId()), checked.bookIds(), checked.chapterIds()))
                    .flatMap(target -> objectRepository.save(apply(existing, checked))
                            .flatMap(saved -> placement.apply(ElementKind.OBJECT, id, target)
                                    .then(elementLinks.replace(ElementLinkType.OBJECT_CHARACTER, id, checked.characters()))
                                    .thenReturn(saved)))
                    .flatMap(this::toDetail);
        }));
    }

    /** Deletes the object; the database removes its links. */
    @Transactional
    public Mono<Void> deleteObject(Long id) {
        return findOrNotFound(id).flatMap(object -> objectRepository.deleteById(id));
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
        List<String> categories = ElementKind.OBJECT.types();
        String category = request.category() == null ? "" : request.category().trim().toUpperCase(Locale.ROOT);
        if (!categories.contains(category)) {
            throw badRequest("Category must be one of: " + String.join(", ", categories));
        }
        String description = request.description() == null || request.description().isBlank() ? null : request.description().trim();

        Map<Long, ElementLinkService.Details> characters = new LinkedHashMap<>();
        for (CharacterRole character : request.characters() == null ? List.<CharacterRole>of() : request.characters()) {
            if (character == null || character.characterId() == null) {
                continue;
            }
            if (characters.containsKey(character.characterId())) {
                throw badRequest("Each character can only be listed once; use the notes for more than one role");
            }
            characters.put(character.characterId(),
                    ElementLinkService.details(ElementLinkType.OBJECT_CHARACTER, character.role(), character.notes()));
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

    /**
     * Every character, book and chapter must exist (404 for the first missing one), and the characters
     * must be in the object's series (400). Books and chapters in another series are refused when the
     * placement is resolved.
     */
    private Mono<Void> requireLinked(Checked checked) {
        Mono<Void> characters = findAll(characterRepository.findAllById(checked.characters().keySet()), Character::getId,
                checked.characters().keySet(), "Character")
                .flatMap(found -> {
                    for (Character character : found.values()) {
                        if (!Objects.equals(character.getSeriesId(), checked.seriesId())) {
                            return Mono.<Void>error(badRequest("\"" + CharacterNames.displayName(character) + "\" belongs to a different series"));
                        }
                    }
                    return Mono.empty();
                });
        Mono<Void> chapters = findAll(chapterRepository.findAllById(checked.chapterIds()), Chapter::getId,
                checked.chapterIds(), "Chapter").then();
        Mono<Void> books = findAll(bookRepository.findAllById(checked.bookIds()), Book::getId,
                checked.bookIds(), "Book").then();
        return characters.then(chapters).then(books);
    }

    /** Everything asked for, by id, or 404 for the first missing one. */
    private static <T> Mono<Map<Long, T>> findAll(Flux<T> loaded, Function<T, Long> idOf, Collection<Long> wanted, String label) {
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

    private static StoryObject apply(StoryObject object, Checked checked) {
        object.setSeriesId(checked.seriesId());
        object.setName(checked.name());
        object.setCategory(checked.category());
        object.setDescription(checked.description());
        return object;
    }

    // --- Responses ---

    private Mono<List<ObjectResponse>> toResponses(List<StoryObject> objects) {
        if (objects.isEmpty()) {
            return Mono.just(List.of());
        }
        List<Long> ids = objects.stream().map(StoryObject::getId).toList();
        return Mono.zip(
                        elementLinks.countTargets(ElementLinkType.OBJECT_CHARACTER, ids),
                        storyLinks.countByElements(StoryLink.BOOK, ids),
                        storyLinks.countByElements(StoryLink.CHAPTER, ids),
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
        return elementLinks.withRole(ElementLinkType.OBJECT_CHARACTER, objectIds, "OWNER").collectList()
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
        List<String> roles = ElementLinkType.OBJECT_CHARACTER.roles();
        Mono<List<ObjectCharacter>> characters = elementLinks.targets(ElementLinkType.OBJECT_CHARACTER, id).collectList()
                .flatMap(rows -> characterRepository.findAllById(rows.stream().map(ElementLinkRepository.Row::id).toList())
                        .collectMap(Character::getId, Function.identity())
                        .map(found -> rows.stream()
                                .filter(row -> found.containsKey(row.id()))
                                .map(row -> new ObjectCharacter(row.id(), CharacterNames.displayName(found.get(row.id())),
                                        row.role(), row.notes()))
                                .sorted(Comparator.comparing((ObjectCharacter c) -> rank(roles, c.role()))
                                        .thenComparing(ObjectCharacter::name, String.CASE_INSENSITIVE_ORDER))
                                .toList()));
        Mono<List<StoryLinkRepository.Row>> bookRows = storyLinks.findByElement(StoryLink.BOOK, id).collectList();
        Mono<List<StoryLinkRepository.Row>> chapterRows = storyLinks.findByElement(StoryLink.CHAPTER, id).collectList();
        Mono<Map<Long, Chapter>> chapters = chapterRows.flatMap(rows ->
                chapterRepository.findAllById(rows.stream().map(StoryLinkRepository.Row::id).toList())
                        .collectMap(Chapter::getId, Function.identity()));

        return Mono.zip(
                        seriesRepository.findById(object.getSeriesId()).map(Series::getTitle).defaultIfEmpty(""),
                        characters, bookRows, chapterRows, chapters)
                .flatMap(t -> {
                    // The books listed, and the books of the chapters listed.
                    Set<Long> bookIds = new HashSet<>();
                    t.getT3().forEach(row -> bookIds.add(row.id()));
                    t.getT5().values().forEach(chapter -> bookIds.add(chapter.getBookId()));
                    return bookRepository.findAllById(bookIds).collectMap(Book::getId, Function.identity()).map(books -> {
                        List<ObjectBook> bookLinks = t.getT3().stream()
                                .filter(row -> books.containsKey(row.id()))
                                .map(row -> {
                                    Book book = books.get(row.id());
                                    return new ObjectBook(book.getId(), book.getTitle(), book.getOrderNumber(),
                                            row.role(), row.important(), row.notes());
                                })
                                .sorted(Comparator.comparing(ObjectBook::orderNumber, Comparator.nullsLast(Integer::compareTo)))
                                .toList();
                        List<ObjectChapter> chapterLinks = t.getT4().stream()
                                .filter(row -> t.getT5().containsKey(row.id()))
                                .map(row -> {
                                    Chapter chapter = t.getT5().get(row.id());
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
