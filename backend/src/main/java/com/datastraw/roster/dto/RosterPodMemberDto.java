package com.datastraw.roster.dto;

public record RosterPodMemberDto(
        Long employeeId,
        String employeeName,
        String email,
        boolean active
) {
}
