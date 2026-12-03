package com.datastraw.roster.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.DayOfWeek;
import java.util.List;

public record EmployeeAvailabilityRequest(
        @NotNull(message = "Weekly off days are required")
        @Size(max = 2, message = "An employee can have at most two weekly off days")
        List<@NotNull(message = "Weekly off day cannot be empty") DayOfWeek> weeklyOffDays
) {
}
