package com.datastraw.roster.dto;

import jakarta.validation.constraints.NotNull;

public record RosterFixRequest(
        @NotNull(message = "A backup employee must be selected")
        Long employeeId
) {
}
