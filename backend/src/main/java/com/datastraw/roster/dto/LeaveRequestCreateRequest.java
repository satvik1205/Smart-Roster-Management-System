package com.datastraw.roster.dto;

import com.datastraw.roster.domain.LeaveType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record LeaveRequestCreateRequest(
        @NotNull(message = "Employee is required")
        @Positive(message = "Employee is required")
        Long employeeId,

        @NotNull(message = "Leave type is required")
        LeaveType type,

        @NotNull(message = "Start date is required")
        LocalDate startDate,

        @NotNull(message = "End date is required")
        LocalDate endDate,

        @Size(max = 500, message = "Reason must be at most 500 characters")
        String reason
) {
}
