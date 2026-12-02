package com.datastraw.roster.dto;

import jakarta.validation.constraints.NotNull;

public record AssignmentRequest(
        @NotNull(message = "Employee is required")
        Long employeeId,

        @NotNull(message = "Brand is required")
        Long brandId,

        @NotNull(message = "Process is required")
        Long processId
) {
}
