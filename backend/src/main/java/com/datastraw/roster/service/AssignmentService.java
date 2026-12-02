package com.datastraw.roster.service;

import com.datastraw.roster.domain.Assignment;
import com.datastraw.roster.domain.Brand;
import com.datastraw.roster.domain.Employee;
import com.datastraw.roster.domain.ProcessEntity;
import com.datastraw.roster.domain.Role;
import com.datastraw.roster.dto.AssignmentDto;
import com.datastraw.roster.dto.AssignmentRequest;
import com.datastraw.roster.repository.AssignmentRepository;
import com.datastraw.roster.repository.BrandRepository;
import com.datastraw.roster.repository.EmployeeRepository;
import com.datastraw.roster.repository.ProcessRepository;
import com.datastraw.roster.security.AccessGuard;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AssignmentService {
    private final AssignmentRepository assignmentRepository;
    private final EmployeeRepository employeeRepository;
    private final BrandRepository brandRepository;
    private final ProcessRepository processRepository;
    private final AccessGuard accessGuard;

    @Transactional(readOnly = true)
    public List<AssignmentDto> list(AuthPrincipal current) {
        accessGuard.requireAuthenticated(current);
        List<Assignment> assignments;
        if (current.getRole() == Role.ADMIN) {
            assignments = assignmentRepository.findAll();
        } else if (current.getRole() == Role.POD_LEAD) {
            assignments = assignmentRepository.findAllByEmployeePodPodLeadId(current.getId());
        } else {
            assignments = employeeRepository.findByUserId(current.getId())
                    .map(employee -> assignmentRepository.findAllByEmployeeId(employee.getId()))
                    .orElseGet(List::of);
        }
        return assignments.stream()
                .map(AssignmentDto::from)
                .sorted(Comparator.comparing(AssignmentDto::brandName)
                        .thenComparing(AssignmentDto::processName)
                        .thenComparing(AssignmentDto::employeeName))
                .toList();
    }

    @Transactional(readOnly = true)
    public AssignmentDto get(Long id, AuthPrincipal current) {
        Assignment assignment = assignmentRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Assignment not found"));
        accessGuard.requireAssignmentRead(current, assignment);
        return AssignmentDto.from(assignment);
    }

    @Transactional
    public AssignmentDto create(AssignmentRequest request, AuthPrincipal current) {
        accessGuard.requireAssignmentWrite(current);
        Employee employee = employeeRepository.findById(request.employeeId())
                .orElseThrow(() -> ApiException.notFound("Employee not found"));
        Brand brand = brandRepository.findById(request.brandId())
                .orElseThrow(() -> ApiException.notFound("Brand not found"));
        ProcessEntity process = processRepository.findById(request.processId())
                .orElseThrow(() -> ApiException.notFound("Process not found"));

        if (assignmentRepository.existsByEmployeeIdAndBrandIdAndProcessId(
                employee.getId(), brand.getId(), process.getId())) {
            throw ApiException.conflict("ASSIGNMENT_EXISTS",
                    "This employee is already assigned to the brand and process");
        }

        Assignment assignment = assignmentRepository.save(new Assignment(employee, brand, process));
        return AssignmentDto.from(assignment);
    }

    @Transactional
    public void delete(Long id, AuthPrincipal current) {
        accessGuard.requireAssignmentWrite(current);
        Assignment assignment = assignmentRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Assignment not found"));
        assignmentRepository.delete(assignment);
    }
}
