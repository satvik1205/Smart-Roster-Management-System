package com.datastraw.roster.dto;

import com.datastraw.roster.domain.CalendarType;

public record RosterCoverageDto(
        Long brandId,
        String brandName,
        Long processId,
        String processName,
        CalendarType calendarType,
        int minHeadcount,
        int openDays,
        int requiredSlots,
        int scheduledSlots,
        double coveragePercent,
        int conflictCount,
        int highConflictCount
) {
}
