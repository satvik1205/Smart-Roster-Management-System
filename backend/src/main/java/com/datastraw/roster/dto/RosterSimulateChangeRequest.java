package com.datastraw.roster.dto;

import java.time.LocalDate;

/**
 * Two simulation modes share one payload:
 * <ul>
 *   <li>absence: {@code employeeId}, {@code startDate}, {@code endDate}</li>
 *   <li>reassignment: {@code entryId}, {@code proposedEmployeeId}</li>
 * </ul>
 * Manual validation in {@code SimulateChangeService} rejects mixed or partial
 * payloads with {@code INVALID_SIMULATION}.
 */
public record RosterSimulateChangeRequest(
        Long entryId,
        Long proposedEmployeeId,
        Long employeeId,
        LocalDate startDate,
        LocalDate endDate
) {
}
