package com.datastraw.roster.dto;

import com.datastraw.roster.domain.Employee;

public record EmployeeDto(
        Long id,
        Long userId,
        String email,
        Long podId,
        String podName,
        String name,
        boolean active
) {
    public static EmployeeDto from(Employee employee) {
        return new EmployeeDto(
                employee.getId(),
                employee.getUser().getId(),
                employee.getUser().getEmail(),
                employee.getPod().getId(),
                employee.getPod().getName(),
                employee.getName(),
                employee.isActive());
    }

    public static EmployeeDto from(EmployeeListProjection employee) {
        return new EmployeeDto(
                employee.getId(),
                employee.getUserId(),
                employee.getEmail(),
                employee.getPodId(),
                employee.getPodName(),
                employee.getName(),
                employee.getActive());
    }
}
