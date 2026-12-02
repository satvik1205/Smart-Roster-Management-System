package com.datastraw.roster.dto;

import java.time.LocalDate;
import java.util.List;

public record RosterChangeSimulationDto(
        String mode,
        Long employeeId,
        String employeeName,
        LocalDate startDate,
        LocalDate endDate,
        int entriesBefore,
        int entriesAfter,
        int affectedEntries,
        int conflictsBefore,
        int conflictsAfter,
        int highConflictsBefore,
        int highConflictsAfter,
        List<RosterAffectedSlotDto> affectedSlots,
        List<RosterConflictDto> introducedConflicts,
        List<RosterConflictDto> resolvedConflicts
) {
}
