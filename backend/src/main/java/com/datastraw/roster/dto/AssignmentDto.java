package com.datastraw.roster.dto;

import com.datastraw.roster.domain.Assignment;

public record AssignmentDto(
        Long id,
        Long employeeId,
        String employeeName,
        Long podId,
        String podName,
        Long brandId,
        String brandName,
        Long processId,
        String processName
) {
    public static AssignmentDto from(Assignment assignment) {
        return new AssignmentDto(
                assignment.getId(),
                assignment.getEmployee().getId(),
                assignment.getEmployee().getName(),
                assignment.getEmployee().getPod().getId(),
                assignment.getEmployee().getPod().getName(),
                assignment.getBrand().getId(),
                assignment.getBrand().getName(),
                assignment.getProcess().getId(),
                assignment.getProcess().getName().name());
    }
}
