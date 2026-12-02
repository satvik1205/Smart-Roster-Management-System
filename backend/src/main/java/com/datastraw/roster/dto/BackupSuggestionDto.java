package com.datastraw.roster.dto;

public record BackupSuggestionDto(
        Long employeeId,
        String employeeName,
        Long podId,
        String podName,
        int monthAssignments
) {
}
