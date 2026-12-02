package com.datastraw.roster.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record RosterPeriodRequest(
        @Min(value = 2000, message = "Year must be between 2000 and 2100")
        @Max(value = 2100, message = "Year must be between 2000 and 2100")
        int year,
        @Min(value = 1, message = "Month must be between 1 and 12")
        @Max(value = 12, message = "Month must be between 1 and 12")
        int month
) {
}
