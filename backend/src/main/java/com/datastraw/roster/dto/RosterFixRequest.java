package com.datastraw.roster.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record RosterFixRequest(
        @NotNull(message = "A backup employee must be selected")
        @Positive(message = "A backup employee must be selected")
        Long employeeId
) {
}
