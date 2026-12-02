package com.datastraw.roster.dto;

import java.time.Instant;
import java.util.List;

public record RosterMonthDto(
        int year,
        int month,
        boolean generated,
        boolean published,
        Instant generatedAt,
        Instant publishedAt,
        int conflictCount,
        int highConflictCount,
        List<RosterEntryDto> entries,
        List<RosterCoverageDto> coverage
) {
}
