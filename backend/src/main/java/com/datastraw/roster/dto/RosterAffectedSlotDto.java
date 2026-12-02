package com.datastraw.roster.dto;

import java.time.LocalDate;
import java.util.List;

public record RosterAffectedSlotDto(
        Long brandId,
        String brandName,
        Long processId,
        String processName,
        LocalDate workDate,
        int required,
        int scheduledBefore,
        int scheduledAfter,
        boolean covered,
        List<Long> entryIds,
        List<BackupSuggestionDto> backups
) {
}
