package com.datastraw.roster.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record BrandProcessRuleRequest(
        @NotNull(message = "Process is required")
        @Positive(message = "Process is required")
        Long processId,

        @NotNull(message = "Minimum headcount is required")
        @Min(value = 0, message = "Minimum headcount cannot be negative")
        @Max(value = 999, message = "Minimum headcount cannot exceed 999")
        Integer minHeadcount
) {
}
