package com.datastraw.roster.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Manual roster edit. The employee is mandatory; brand and process are optional
 * and must be supplied together when moving an entry to another slot.
 */
public record RosterEntryUpdateRequest(
        @NotNull(message = "An employee must be selected")
        @Positive(message = "An employee must be selected")
        Long employeeId,

        @Positive(message = "Brand is invalid")
        Long brandId,

        @Positive(message = "Process is invalid")
        Long processId,

        @NotBlank(message = "An override reason is required")
        @Size(max = 500, message = "Override reason must be at most 500 characters")
        String overrideReason
) {
}
