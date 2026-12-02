package com.datastraw.roster.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record PublicHolidayRequest(
        @NotBlank(message = "Holiday name is required")
        @Size(max = 120, message = "Holiday name must be at most 120 characters")
        String name,

        @NotNull(message = "Holiday date is required")
        LocalDate date
) {
}
