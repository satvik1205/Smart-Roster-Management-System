package com.datastraw.roster.dto;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

public record EmployeeScheduleDayDto(
        LocalDate date,
        DayOfWeek dayOfWeek,
        boolean weeklyOff,
        boolean onApprovedLeave,
        boolean scheduled,
        List<RosterEntryDto> entries
) {
}
