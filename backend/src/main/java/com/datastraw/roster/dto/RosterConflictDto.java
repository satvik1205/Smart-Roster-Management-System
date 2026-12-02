package com.datastraw.roster.dto;

import com.datastraw.roster.domain.ConflictSeverity;
import com.datastraw.roster.domain.ConflictType;
import com.datastraw.roster.domain.RosterConflict;

import java.time.LocalDate;
import java.util.List;

public record RosterConflictDto(
        Long id,
        ConflictType type,
        ConflictSeverity severity,
        LocalDate workDate,
        Long brandId,
        String brandName,
        Long processId,
        String processName,
        Long employeeId,
        String employeeName,
        String message,
        List<BackupSuggestionDto> backups
) {
    public static RosterConflictDto from(RosterConflict conflict,
                                         List<BackupSuggestionDto> backups) {
        return new RosterConflictDto(
                conflict.getId(),
                conflict.getType(),
                conflict.getSeverity(),
                conflict.getWorkDate(),
                conflict.getBrand() == null ? null : conflict.getBrand().getId(),
                conflict.getBrand() == null ? null : conflict.getBrand().getName(),
                conflict.getProcess() == null ? null : conflict.getProcess().getId(),
                conflict.getProcess() == null ? null : conflict.getProcess().getName().name(),
                conflict.getEmployee() == null ? null : conflict.getEmployee().getId(),
                conflict.getEmployee() == null ? null : conflict.getEmployee().getName(),
                conflict.getMessage(),
                backups);
    }
}
