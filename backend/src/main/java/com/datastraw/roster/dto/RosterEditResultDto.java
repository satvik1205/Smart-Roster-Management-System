package com.datastraw.roster.dto;

import java.util.List;

public record RosterEditResultDto(
        RosterEntryDto entry,
        List<RosterConflictDto> conflicts,
        int conflictCount,
        int highConflictCount
) {
}
