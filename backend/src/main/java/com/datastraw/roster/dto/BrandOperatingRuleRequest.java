package com.datastraw.roster.dto;

import com.datastraw.roster.domain.CalendarType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record BrandOperatingRuleRequest(
        @NotNull(message = "Calendar type is required")
        CalendarType calendarType,

        @NotNull(message = "Process rules are required")
        List<@NotNull(message = "Process rule cannot be empty") @Valid BrandProcessRuleRequest> processRules
) {
}
