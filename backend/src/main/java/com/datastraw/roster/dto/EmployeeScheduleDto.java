package com.datastraw.roster.dto;

import java.time.LocalDate;
import java.util.List;

public record EmployeeScheduleDto(
        Long employeeId,
        String employeeName,
        Long podId,
        String podName,
        LocalDate startDate,
        LocalDate endDate,
        List<EmployeeScheduleDayDto> days
) {
}
