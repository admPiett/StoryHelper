package com.storyhelper.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.storyhelper.dto.PeriodDtos.Period;
import com.storyhelper.dto.PeriodDtos.PeriodRequest;
import com.storyhelper.model.ElementKind;

import java.util.List;

/** Links between story elements, as {@code /api/elements/{id}/links} reads and writes them. */
public final class ElementLinkDtos {

    private ElementLinkDtos() {
    }

    /** A new link from the element in the path to otherId. A missing role gets the pair's default. */
    public record NewLinkRequest(Long otherId, String role, String notes, PeriodRequest period) {
    }

    /** A link's role, notes and period, replacing what it had. A missing period means "always". */
    public record LinkRequest(String role, String notes, PeriodRequest period) {
    }

    /**
     * A link seen from one element: the link's id, the element at the other end, the role, notes and
     * period (absent when it's always true). sharedSeriesIds are the series both ends are in: the
     * timelines its period can be on.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record LinkedElement(Long linkId, Long id, ElementKind kind, String name, String type, String role, String notes,
                                Period period, List<Long> sharedSeriesIds) {
    }
}
