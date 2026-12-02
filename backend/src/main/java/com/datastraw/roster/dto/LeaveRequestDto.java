package com.datastraw.roster.dto;

import com.datastraw.roster.domain.LeaveRequest;
import com.datastraw.roster.domain.LeaveStatus;
import com.datastraw.roster.domain.LeaveType;

import java.time.Instant;
import java.time.LocalDate;

public record LeaveRequestDto(
        Long id,
        Long employeeId,
        String employeeName,
        Long podId,
        String podName,
        LeaveType type,
        LocalDate startDate,
        LocalDate endDate,
        LeaveStatus status,
        String reason,
        String decisionNote,
        Instant createdAt,
        Instant decidedAt
) {
    public static LeaveRequestDto from(LeaveRequest leave) {
        return new LeaveRequestDto(
                leave.getId(),
                leave.getEmployee().getId(),
                leave.getEmployee().getName(),
                leave.getEmployee().getPod().getId(),
                leave.getEmployee().getPod().getName(),
                leave.getType(),
                leave.getStartDate(),
                leave.getEndDate(),
                leave.getStatus(),
                leave.getReason(),
                leave.getDecisionNote(),
                leave.getCreatedAt(),
                leave.getDecidedAt());
    }
}
