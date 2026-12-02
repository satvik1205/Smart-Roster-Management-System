package com.datastraw.roster.service;

import com.datastraw.roster.domain.Employee;
import com.datastraw.roster.domain.LeaveRequest;
import com.datastraw.roster.domain.LeaveStatus;
import com.datastraw.roster.domain.Role;
import com.datastraw.roster.dto.LeaveDecisionRequest;
import com.datastraw.roster.dto.LeaveRequestCreateRequest;
import com.datastraw.roster.dto.LeaveRequestDto;
import com.datastraw.roster.repository.EmployeeRepository;
import com.datastraw.roster.repository.LeaveRequestRepository;
import com.datastraw.roster.security.AccessGuard;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LeaveRequestService {
    private final LeaveRequestRepository leaveRepository;
    private final EmployeeRepository employeeRepository;
    private final AccessGuard accessGuard;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<LeaveRequestDto> list(Long employeeId, AuthPrincipal current) {
        accessGuard.requireAuthenticated(current);
        List<LeaveRequest> requests;
        if (employeeId != null) {
            Employee employee = findEmployee(employeeId);
            accessGuard.requireEmployeeRead(current, employee);
            requests = leaveRepository.findAllByEmployeeIdOrderByStartDateDesc(employeeId);
        } else if (current.getRole() == Role.ADMIN) {
            requests = leaveRepository.findAllByOrderByStartDateDesc();
        } else if (current.getRole() == Role.POD_LEAD) {
            requests = leaveRepository.findAllByEmployeePodPodLeadIdOrderByStartDateDesc(current.getId());
        } else {
            requests = employeeRepository.findByUserId(current.getId())
                    .map(employee -> leaveRepository.findAllByEmployeeIdOrderByStartDateDesc(employee.getId()))
                    .orElseGet(List::of);
        }
        return requests.stream().map(LeaveRequestDto::from).toList();
    }

    @Transactional(readOnly = true)
    public LeaveRequestDto get(Long id, AuthPrincipal current) {
        LeaveRequest leave = find(id);
        accessGuard.requireEmployeeRead(current, leave.getEmployee());
        return LeaveRequestDto.from(leave);
    }

    @Transactional
    public LeaveRequestDto create(LeaveRequestCreateRequest request, AuthPrincipal current) {
        Employee employee = findEmployee(request.employeeId());
        accessGuard.requireEmployeeScheduleWrite(current, employee);
        if (request.startDate().isAfter(request.endDate())) {
            throw ApiException.badRequest("INVALID_DATE_RANGE",
                    "Leave start date must be on or before the end date");
        }
        List<LeaveStatus> blockingStatuses = List.of(LeaveStatus.PENDING, LeaveStatus.APPROVED);
        if (leaveRepository.existsOverlapping(employee.getId(), request.startDate(), request.endDate(),
                blockingStatuses)) {
            throw ApiException.conflict("LEAVE_OVERLAP",
                    "This employee already has leave in the selected date range");
        }

        String reason = request.reason() == null || request.reason().isBlank()
                ? null
                : request.reason().trim();
        LeaveRequest leave = leaveRepository.save(new LeaveRequest(
                employee, request.type(), request.startDate(), request.endDate(), reason, clock.instant()));
        return LeaveRequestDto.from(leave);
    }

    @Transactional
    public LeaveRequestDto decide(Long id, LeaveDecisionRequest request, AuthPrincipal current) {
        LeaveRequest leave = find(id);
        accessGuard.requireLeaveDecision(current, leave.getEmployee());
        if (request.status() != LeaveStatus.APPROVED && request.status() != LeaveStatus.REJECTED) {
            throw ApiException.badRequest("INVALID_LEAVE_DECISION",
                    "A leave decision must approve or reject the request");
        }
        if (leave.getStatus() != LeaveStatus.PENDING) {
            throw ApiException.conflict("LEAVE_ALREADY_DECIDED",
                    "This leave request has already been decided");
        }
        leave.setStatus(request.status());
        leave.setDecisionNote(request.decisionNote() == null || request.decisionNote().isBlank()
                ? null
                : request.decisionNote().trim());
        leave.setDecidedAt(clock.instant());
        return LeaveRequestDto.from(leave);
    }

    private LeaveRequest find(Long id) {
        return leaveRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Leave request not found"));
    }

    private Employee findEmployee(Long employeeId) {
        return employeeRepository.findById(employeeId)
                .orElseThrow(() -> ApiException.notFound("Employee not found"));
    }
}
