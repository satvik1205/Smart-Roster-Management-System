package com.datastraw.roster.dto;

import com.datastraw.roster.domain.CalendarType;

import java.util.List;

public record RosterBrandViewDto(
        Long brandId,
        String brandName,
        CalendarType calendarType,
        int year,
        int month,
        boolean generated,
        boolean published,
        List<RosterEntryDto> entries,
        List<RosterCoverageDto> coverage,
        List<RosterConflictDto> conflicts,
        int conflictCount,
        int highConflictCount
) {
}
