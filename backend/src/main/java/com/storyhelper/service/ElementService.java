package com.storyhelper.service;

import com.storyhelper.dto.ElementSummary;
import com.storyhelper.dto.PaginatedResponse;
import com.storyhelper.model.ElementKind;
import com.storyhelper.repository.ElementQueryRepository;
import com.storyhelper.repository.ElementSeriesRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** Elements of every kind, for pickers and suggestions. Each kind's own fields are read by its own service. */
@Service
@RequiredArgsConstructor
public class ElementService {

    private final ElementQueryRepository queryRepository;
    private final ElementSeriesRepository seriesRepository;

    /**
     * One page of the elements that match, by name. kinds are names such as "CHARACTER", in any case;
     * an unknown one is 400. Pages count from 0; a page holds 20 unless asked, at most 100.
     */
    public Mono<PaginatedResponse<ElementSummary>> list(List<String> kinds, Long seriesId, Long bookId, Long chapterId,
                                                       String search, Integer page, Integer size) {
        return Mono.defer(() -> {
            ElementQueryRepository.Filter filter = new ElementQueryRepository.Filter(parseKinds(kinds), seriesId, bookId,
                    chapterId, search);
            int safePage = page == null || page < 0 ? 0 : page;
            int safeSize = size == null || size < 1 ? 20 : Math.min(size, 100);
            return queryRepository.count(filter).flatMap(total -> queryRepository
                    .find(filter, (long) safePage * safeSize, safeSize).collectList()
                    .flatMap(rows -> seriesRepository.findSeriesIds(rows.stream().map(ElementQueryRepository.Row::id).toList())
                            .map(seriesIds -> {
                                List<ElementSummary> content = rows.stream()
                                        .map(row -> new ElementSummary(row.id(), row.kind(), row.name(), row.type(),
                                                seriesIds.getOrDefault(row.id(), List.of())))
                                        .toList();
                                int totalPages = (int) Math.ceil((double) total / safeSize);
                                return PaginatedResponse.<ElementSummary>builder()
                                        .content(content)
                                        .pageNumber(safePage)
                                        .pageSize(safeSize)
                                        .totalElements(total)
                                        .totalPages(totalPages)
                                        .hasNext(safePage + 1 < totalPages)
                                        .hasPrevious(safePage > 0 && total > 0)
                                        .build();
                            })));
        });
    }

    private static List<ElementKind> parseKinds(List<String> kinds) {
        if (kinds == null) {
            return List.of();
        }
        return kinds.stream()
                .filter(kind -> kind != null && !kind.isBlank())
                .map(kind -> {
                    try {
                        return ElementKind.valueOf(kind.trim().toUpperCase(Locale.ROOT));
                    } catch (IllegalArgumentException e) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Kind must be one of: "
                                + Arrays.stream(ElementKind.values()).map(Enum::name).collect(Collectors.joining(", ")));
                    }
                })
                .distinct()
                .toList();
    }
}
