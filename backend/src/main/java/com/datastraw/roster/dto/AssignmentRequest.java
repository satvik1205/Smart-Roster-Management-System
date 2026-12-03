package com.datastraw.roster.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AssignmentRequest(
        @NotNull(message = "Employee is required")
        @Positive(message = "Employee is required")
        Long employeeId,

        @NotNull(message = "Brand is required")
        @Positive(message = "Brand is required")
        Long brandId,

        @NotNull(message = "Process is required")
        @Positive(message = "Process is required")
        Long processId
) {
}
