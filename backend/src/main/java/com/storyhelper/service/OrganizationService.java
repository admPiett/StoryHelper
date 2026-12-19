package com.storyhelper.service;

import com.storyhelper.dto.MentionSourceType;
import com.storyhelper.dto.OrganizationDtos.OrganizationBook;
import com.storyhelper.dto.OrganizationDtos.OrganizationChapter;
import com.storyhelper.dto.OrganizationDtos.OrganizationDetailResponse;
import com.storyhelper.dto.OrganizationDtos.OrganizationRequest;
import com.storyhelper.dto.OrganizationDtos.OrganizationResponse;
import com.storyhelper.dto.OrganizationDtos.OrganizationSeries;
import com.storyhelper.dto.PaginatedResponse;
import com.storyhelper.model.Book;
import com.storyhelper.model.Chapter;
import com.storyhelper.model.ElementKind;
import com.storyhelper.model.Organization;
import com.storyhelper.repository.BookRepository;
import com.storyhelper.repository.ChapterRepository;
import com.storyhelper.repository.ElementSeriesRepository;
import com.storyhelper.repository.OrganizationRepository;
import com.storyhelper.repository.SeriesRepository;
import com.storyhelper.repository.StoryElementRepository;
import com.storyhelper.repository.StoryLink;
import com.storyhelper.repository.StoryLinkRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * Organizations: groups in the story such as an army, a government, a school or a religious order.
 * One can be in any number of series, books and chapters, which follow {@link ElementPlacementService}'s
 * rules: a chapter brings its book, and a book its series. Its name must be free in each of its series
 * and books, and among organizations in none. Its links to other elements are made with
 * {@link ElementLinkService}.
 */
@Service
@RequiredArgsConstructor
public class OrganizationService {

    private static final int NAME_MAX = 255;
    private static final ElementKind KIND = ElementKind.ORGANIZATION;

    private final OrganizationRepository organizations;
    private final StoryElementRepository elements;
    private final ElementSeriesRepository seriesLinks;
    private final StoryLinkRepository storyLinks;
    private final ElementPlacementService placement;
    private final SeriesRepository seriesRepository;
    private final BookRepository bookRepository;
    private final ChapterRepository chapterRepository;
    private final MentionService mentionService;

    /** A request, checked: trimmed fields, the type as a code, and the lists without repeats. */
    private record Checked(String name, String type, String description,
                           List<Long> seriesIds, List<Long> bookIds, List<Long> chapterIds) {
    }

    // --- Reading ---

    public Mono<PaginatedResponse<OrganizationResponse>> getOrganizations(Integer page, Integer size, OrganizationRepository.Filter filter) {
        int safePage = page == null || page < 0 ? 0 : page;
        int safeSize = size == null || size < 1 ? 20 : Math.min(size, 100);

        return organizations.findIds(filter).collectList().flatMap(ids -> {
            long total = ids.size();
            List<Long> pageIds = ids.stream().skip((long) safePage * safeSize).limit(safeSize).toList();
            return organizations.findAllById(pageIds).collectMap(Organization::id, Function.identity())
                    .flatMap(byId -> toResponses(pageIds.stream().map(byId::get).filter(Objects::nonNull).toList()))
                    .map(content -> {
                        int totalPages = (int) Math.ceil((double) total / safeSize);
                        return PaginatedResponse.<OrganizationResponse>builder()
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

    public Mono<OrganizationDetailResponse> getOrganization(Long id) {
        return findOrNotFound(id).flatMap(this::toDetail);
    }

    // --- Writing ---

    @Transactional
    public Mono<OrganizationDetailResponse> createOrganization(OrganizationRequest request) {
        return Mono.defer(() -> {
            Checked checked = check(request);
            return requireLinked(checked)
                    .then(placement.resolve(KIND, null, checked.seriesIds(), checked.bookIds(), checked.chapterIds()))
                    .flatMap(target -> requireFreeName(checked.name(), target, null)
                            .then(organizations.insert(checked.name(), checked.type(), checked.description()))
                            .flatMap(id -> placement.apply(KIND, id, target)
                                    .then(saveMentions(id, checked.description()))
                                    .thenReturn(id)))
                    .flatMap(this::getOrganization);
        });
    }

    @Transactional
    public Mono<OrganizationDetailResponse> updateOrganization(Long id, OrganizationRequest request) {
        return findOrNotFound(id).flatMap(existing -> Mono.defer(() -> {
            Checked checked = check(request);
            return requireLinked(checked)
                    .then(placement.resolve(KIND, id, checked.seriesIds(), checked.bookIds(), checked.chapterIds()))
                    .flatMap(target -> requireFreeName(checked.name(), target, id)
                            .then(organizations.update(id, checked.name(), checked.type(), checked.description()))
                            .then(placement.apply(KIND, id, target))
                            .then(saveMentions(id, checked.description())))
                    .then(Mono.defer(() -> getOrganization(id)));
        }));
    }

    /** Deletes the organization; the database removes its places, links and their periods. */
    @Transactional
    public Mono<Void> deleteOrganization(Long id) {
        return findOrNotFound(id).flatMap(organization -> organizations.deleteById(id));
    }

    // --- Validation ---

    /** Throws 400 for a bad request (call inside Mono.defer). */
    private static Checked check(OrganizationRequest request) {
        if (request == null) {
            throw badRequest("Name is required");
        }
        String name = request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw badRequest("Name is required");
        }
        if (name.length() > NAME_MAX) {
            throw badRequest("Name must be at most " + NAME_MAX + " characters");
        }
        String type = request.type() == null ? "" : request.type().trim().toUpperCase(Locale.ROOT);
        if (!KIND.types().contains(type)) {
            throw badRequest("Type must be one of: " + String.join(", ", KIND.types()));
        }
        String description = request.description() == null || request.description().isBlank() ? null : request.description().trim();
        return new Checked(name, type, description, clean(request.seriesIds()), clean(request.bookIds()), clean(request.chapterIds()));
    }

    private static List<Long> clean(List<Long> ids) {
        return ids == null ? List.of() : ids.stream().filter(Objects::nonNull).distinct().toList();
    }

    /** Every series, book and chapter must exist (404 for the first missing one); deleted series count as missing. */
    private Mono<Void> requireLinked(Checked checked) {
        Mono<Void> series = Flux.fromIterable(checked.seriesIds())
                .concatMap(seriesId -> seriesRepository.findById(seriesId)
                        .filter(found -> !Boolean.TRUE.equals(found.getIsDeleted()))
                        .switchIfEmpty(Mono.error(notFound("Series", seriesId))))
                .then();
        Mono<Void> books = requireAll(bookRepository.findAllById(checked.bookIds()), Book::getId, checked.bookIds(), "Book");
        Mono<Void> chapters = requireAll(chapterRepository.findAllById(checked.chapterIds()), Chapter::getId,
                checked.chapterIds(), "Chapter");
        return series.then(books).then(chapters);
    }

    private static <T> Mono<Void> requireAll(Flux<T> loaded, Function<T, Long> idOf, Collection<Long> wanted, String label) {
        if (wanted.isEmpty()) {
            return Mono.empty();
        }
        return loaded.map(idOf).collectList().flatMap(found -> {
            for (Long id : wanted) {
                if (!found.contains(id)) {
                    return Mono.error(notFound(label, id));
                }
            }
            return Mono.empty();
        });
    }

    /** The name must be free in each series and book it'll be in, or among organizations in none (400). */
    private Mono<Void> requireFreeName(String name, ElementPlacementService.Placement target, Long excludeId) {
        Flux<String> clashes = Flux.concat(
                Flux.fromIterable(target.seriesIds()).concatMap(seriesId ->
                        elements.countByNameInSeries(KIND, name, seriesId, excludeId).filter(n -> n > 0).map(n -> "series")),
                Flux.fromIterable(target.bookIds()).concatMap(bookId ->
                        elements.countByNameInBook(KIND, name, bookId, excludeId).filter(n -> n > 0).map(n -> "book")),
                target.seriesIds().isEmpty() && target.bookIds().isEmpty()
                        ? elements.countByNameUnplaced(KIND, name, excludeId).filter(n -> n > 0).map(n -> "unplaced").flux()
                        : Flux.empty());
        return clashes.next().flatMap(scope -> Mono.<Void>error(badRequest(scope.equals("unplaced")
                ? "Another organization in no series is already called \"" + name + "\""
                : "Another organization in this " + scope + " is already called \"" + name + "\"")));
    }

    /** The description's {{mentions}}, which must each name an element. */
    private Mono<Void> saveMentions(Long id, String description) {
        return mentionService.replaceSourceMentions(MentionSourceType.ORGANIZATION, id, description).then();
    }

    // --- Responses ---

    private Mono<List<OrganizationResponse>> toResponses(List<Organization> list) {
        if (list.isEmpty()) {
            return Mono.just(List.of());
        }
        List<Long> ids = list.stream().map(Organization::id).toList();
        return Mono.zip(
                        seriesLinks.findSeriesIds(ids),
                        storyLinks.countByElements(StoryLink.BOOK, ids),
                        storyLinks.countByElements(StoryLink.CHAPTER, ids))
                .map(t -> list.stream().map(organization -> new OrganizationResponse(organization.id(), organization.name(),
                                organization.type(), organization.description(),
                                t.getT1().getOrDefault(organization.id(), List.of()).stream().sorted().toList(),
                                t.getT2().getOrDefault(organization.id(), 0),
                                t.getT3().getOrDefault(organization.id(), 0),
                                organization.createdAt(), organization.updatedAt()))
                        .toList());
    }

    private Mono<OrganizationDetailResponse> toDetail(Organization organization) {
        Long id = organization.id();
        Mono<List<OrganizationSeries>> series = seriesLinks.findSeriesIds(id)
                .concatMap(seriesRepository::findById)
                .filter(found -> !Boolean.TRUE.equals(found.getIsDeleted()))
                .map(found -> new OrganizationSeries(found.getId(), found.getTitle()))
                .sort(Comparator.comparing(OrganizationSeries::title, String.CASE_INSENSITIVE_ORDER))
                .collectList();
        Mono<List<StoryLinkRepository.Row>> bookRows = storyLinks.findByElement(StoryLink.BOOK, id).collectList();
        Mono<List<StoryLinkRepository.Row>> chapterRows = storyLinks.findByElement(StoryLink.CHAPTER, id).collectList();
        Mono<Map<Long, Chapter>> chapters = chapterRows.flatMap(rows ->
                chapterRepository.findAllById(rows.stream().map(StoryLinkRepository.Row::id).toList())
                        .collectMap(Chapter::getId, Function.identity()));

        return Mono.zip(series, bookRows, chapterRows, chapters).flatMap(t -> {
            // The books listed, and the books of the chapters listed.
            Set<Long> bookIds = new HashSet<>();
            t.getT2().forEach(row -> bookIds.add(row.id()));
            t.getT4().values().forEach(chapter -> bookIds.add(chapter.getBookId()));
            return bookRepository.findAllById(bookIds).collectMap(Book::getId, Function.identity()).map(books -> {
                List<OrganizationBook> bookLinks = t.getT2().stream()
                        .filter(row -> books.containsKey(row.id()))
                        .map(row -> {
                            Book book = books.get(row.id());
                            return new OrganizationBook(book.getId(), book.getTitle(), book.getOrderNumber(), book.getSeriesId(),
                                    row.role(), row.important(), row.notes());
                        })
                        .sorted(Comparator.comparing(OrganizationBook::seriesId, Comparator.nullsLast(Long::compareTo))
                                .thenComparing(OrganizationBook::orderNumber, Comparator.nullsLast(Integer::compareTo)))
                        .toList();
                List<OrganizationChapter> chapterLinks = t.getT3().stream()
                        .filter(row -> t.getT4().containsKey(row.id()))
                        .map(row -> {
                            Chapter chapter = t.getT4().get(row.id());
                            Book book = books.get(chapter.getBookId());
                            return new OrganizationChapter(chapter.getId(), chapter.getTitle(), chapter.getOrderNumber(),
                                    chapter.getBookId(), book == null ? null : book.getTitle(),
                                    book == null ? null : book.getOrderNumber(), row.role(), row.important(), row.notes());
                        })
                        .sorted(Comparator.comparing(OrganizationChapter::bookOrderNumber, Comparator.nullsLast(Integer::compareTo))
                                .thenComparing(OrganizationChapter::orderNumber, Comparator.nullsLast(Integer::compareTo)))
                        .toList();
                return new OrganizationDetailResponse(id, organization.name(), organization.type(), organization.description(),
                        t.getT1(), bookLinks, chapterLinks, organization.createdAt(), organization.updatedAt());
            });
        });
    }

    // --- Helpers ---

    private Mono<Organization> findOrNotFound(Long id) {
        return organizations.findById(id).switchIfEmpty(Mono.error(notFound("Organization", id)));
    }

    private static ResponseStatusException notFound(String label, Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, label + " not found with id: " + id);
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
