package com.datastraw.roster.dto;

import java.util.List;

public record RosterPodViewDto(
        Long podId,
        String podName,
        Long podLeadId,
        String podLeadEmail,
        int year,
        int month,
        boolean generated,
        boolean published,
        List<RosterPodMemberDto> members,
        List<RosterEntryDto> entries,
        List<RosterConflictDto> conflicts,
        int conflictCount,
        int highConflictCount
) {
}
