package com.datastraw.roster.dto;

import java.time.DayOfWeek;
import java.util.List;

public record EmployeeAvailabilityDto(
        Long employeeId,
        List<DayOfWeek> weeklyOffDays,
        int maxWeeklyOffDays
) {
}
