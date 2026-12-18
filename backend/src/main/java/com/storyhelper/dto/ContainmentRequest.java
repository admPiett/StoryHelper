package com.storyhelper.dto;

import com.storyhelper.dto.PeriodDtos.PeriodRequest;

/** A containment's period, which replaces what was there; none means the location is always inside. */
public record ContainmentRequest(PeriodRequest period) {
}
