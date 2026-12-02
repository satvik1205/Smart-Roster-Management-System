package com.datastraw.roster.dto;

import java.util.List;

public record RosterProcessViewDto(
        Long processId,
        String processName,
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
