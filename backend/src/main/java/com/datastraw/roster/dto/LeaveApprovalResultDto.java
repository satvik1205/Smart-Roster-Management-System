package com.datastraw.roster.dto;

import java.time.LocalDate;
import java.util.List;

public record LeaveApprovalResultDto(
        LeaveRequestDto leave,
        List<LocalDate> revalidatedDates,
        int conflictCount,
        int highConflictCount,
        List<RosterConflictDto> conflicts
) {
}
