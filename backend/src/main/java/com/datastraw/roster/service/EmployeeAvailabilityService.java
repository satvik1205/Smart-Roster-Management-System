package com.datastraw.roster.service;

import com.datastraw.roster.domain.Employee;
import com.datastraw.roster.domain.EmployeeAvailability;
import com.datastraw.roster.dto.EmployeeAvailabilityDto;
import com.datastraw.roster.dto.EmployeeAvailabilityRequest;
import com.datastraw.roster.repository.EmployeeAvailabilityRepository;
import com.datastraw.roster.repository.EmployeeRepository;
import com.datastraw.roster.security.AccessGuard;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.List;

@Service
@RequiredArgsConstructor
public class EmployeeAvailabilityService {
    public static final int MAX_WEEKLY_OFF_DAYS = 2;

    private final EmployeeAvailabilityRepository availabilityRepository;
    private final EmployeeRepository employeeRepository;
    private final AccessGuard accessGuard;

    @Transactional(readOnly = true)
    public EmployeeAvailabilityDto get(Long employeeId, AuthPrincipal current) {
        Employee employee = findEmployee(employeeId);
        accessGuard.requireEmployeeRead(current, employee);
        return availabilityRepository.findByEmployeeId(employeeId)
                .map(availability -> toDto(availability, employeeId))
                .orElseGet(() -> new EmployeeAvailabilityDto(employeeId, List.of(), MAX_WEEKLY_OFF_DAYS));
    }

    @Transactional
    public EmployeeAvailabilityDto update(Long employeeId, EmployeeAvailabilityRequest request,
                                          AuthPrincipal current) {
        Employee employee = findEmployee(employeeId);
        accessGuard.requireEmployeeScheduleWrite(current, employee);

        List<DayOfWeek> weeklyOffDays = request.weeklyOffDays().stream()
                .distinct()
                .sorted()
                .toList();
        if (weeklyOffDays.size() > MAX_WEEKLY_OFF_DAYS) {
            throw ApiException.badRequest("TOO_MANY_WEEKLY_OFF_DAYS",
                    "An employee can have at most two weekly off days");
        }

        EmployeeAvailability availability = availabilityRepository.findByEmployeeId(employeeId)
                .orElseGet(() -> new EmployeeAvailability(employee));
        availability.setWeeklyOffDays(new java.util.LinkedHashSet<>(weeklyOffDays));
        EmployeeAvailability saved = availabilityRepository.save(availability);
        return toDto(saved, employeeId);
    }

    private EmployeeAvailabilityDto toDto(EmployeeAvailability availability, Long employeeId) {
        List<DayOfWeek> days = Arrays.stream(DayOfWeek.values())
                .filter(availability.getWeeklyOffDays()::contains)
                .toList();
        return new EmployeeAvailabilityDto(employeeId, days, MAX_WEEKLY_OFF_DAYS);
    }

    private Employee findEmployee(Long employeeId) {
        return employeeRepository.findById(employeeId)
                .orElseThrow(() -> ApiException.notFound("Employee not found"));
    }
}
