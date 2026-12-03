package com.datastraw.roster.service;

import com.datastraw.roster.domain.LeaveStatus;
import com.datastraw.roster.repository.AssignmentRepository;
import com.datastraw.roster.repository.BrandOperatingRuleRepository;
import com.datastraw.roster.repository.BrandRepository;
import com.datastraw.roster.repository.EmployeeAvailabilityRepository;
import com.datastraw.roster.repository.EmployeeRepository;
import com.datastraw.roster.repository.LeaveRequestRepository;
import com.datastraw.roster.repository.ProcessRepository;
import com.datastraw.roster.repository.PublicHolidayRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;

@Component
@RequiredArgsConstructor
public class RosterContextLoader {
    private final EmployeeRepository employeeRepository;
    private final BrandRepository brandRepository;
    private final ProcessRepository processRepository;
    private final AssignmentRepository assignmentRepository;
    private final BrandOperatingRuleRepository operatingRuleRepository;
    private final EmployeeAvailabilityRepository availabilityRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final PublicHolidayRepository publicHolidayRepository;

    @Transactional(readOnly = true)
    public RosterContext load(YearMonth month) {
        return new RosterContext(
                month,
                employeeRepository.findAllWithDetails(),
                brandRepository.findAll(),
                processRepository.findAll(),
                assignmentRepository.findAll(),
                operatingRuleRepository.findAllWithDetails(),
                availabilityRepository.findAllWithDetails(),
                leaveRequestRepository.findAllOverlapping(LeaveStatus.APPROVED,
                        month.atDay(1), month.atEndOfMonth()),
                publicHolidayRepository.findAllByOrderByDateAsc());
    }
}
