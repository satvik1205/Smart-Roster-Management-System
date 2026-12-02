package com.datastraw.roster.dto;

import com.datastraw.roster.domain.RosterEntry;

import java.time.Instant;
import java.time.LocalDate;

public record RosterEntryDto(
        Long id,
        Long employeeId,
        String employeeName,
        Long podId,
        String podName,
        Long brandId,
        String brandName,
        Long processId,
        String processName,
        LocalDate workDate,
        boolean published,
        String overrideReason,
        Instant lastEditedAt,
        String lastEditedBy
) {
    public static RosterEntryDto from(RosterEntry entry) {
        return new RosterEntryDto(
                entry.getId(),
                entry.getEmployee().getId(),
                entry.getEmployee().getName(),
                entry.getEmployee().getPod().getId(),
                entry.getEmployee().getPod().getName(),
                entry.getBrand().getId(),
                entry.getBrand().getName(),
                entry.getProcess().getId(),
                entry.getProcess().getName().name(),
                entry.getWorkDate(),
                entry.isPublished(),
                entry.getOverrideReason(),
                entry.getLastEditedAt(),
                entry.getLastEditedBy());
    }
}
