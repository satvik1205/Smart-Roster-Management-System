package com.datastraw.roster.dto;

import com.datastraw.roster.domain.RosterEditLog;

import java.time.Instant;
import java.time.LocalDate;

public record RosterEditLogDto(
        Long id,
        Long entryId,
        LocalDate workDate,
        Long previousEmployeeId,
        String previousEmployeeName,
        Long newEmployeeId,
        String newEmployeeName,
        Long brandId,
        String brandName,
        Long processId,
        String processName,
        String overrideReason,
        Long editedByUserId,
        String editedByEmail,
        Instant editedAt
) {
    public static RosterEditLogDto from(RosterEditLog log) {
        return new RosterEditLogDto(
                log.getId(),
                log.getEntryId(),
                log.getWorkDate(),
                log.getPreviousEmployeeId(),
                log.getPreviousEmployeeName(),
                log.getNewEmployeeId(),
                log.getNewEmployeeName(),
                log.getBrandId(),
                log.getBrandName(),
                log.getProcessId(),
                log.getProcessName(),
                log.getOverrideReason(),
                log.getEditedByUserId(),
                log.getEditedByEmail(),
                log.getEditedAt());
    }
}
