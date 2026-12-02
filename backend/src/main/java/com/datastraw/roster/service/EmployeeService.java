package com.datastraw.roster.service;

import com.datastraw.roster.domain.AppUser;
import com.datastraw.roster.domain.Employee;
import com.datastraw.roster.domain.Pod;
import com.datastraw.roster.domain.Role;
import com.datastraw.roster.dto.EmployeeCreateRequest;
import com.datastraw.roster.dto.EmployeeDto;
import com.datastraw.roster.dto.EmployeeUpdateRequest;
import com.datastraw.roster.repository.AppUserRepository;
import com.datastraw.roster.repository.EmployeeRepository;
import com.datastraw.roster.repository.PodRepository;
import com.datastraw.roster.security.AccessGuard;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class EmployeeService {
    private final EmployeeRepository employeeRepository;
    private final AppUserRepository userRepository;
    private final PodRepository podRepository;
    private final PasswordEncoder passwordEncoder;
    private final AccessGuard accessGuard;

    @Transactional(readOnly = true)
    public List<EmployeeDto> list(AuthPrincipal current) {
        accessGuard.requireAuthenticated(current);
        List<Employee> employees;
        if (current.getRole() == Role.ADMIN) {
            employees = employeeRepository.findAllByOrderByNameAsc();
        } else if (current.getRole() == Role.POD_LEAD) {
            employees = employeeRepository.findAllByPodPodLeadIdOrderByNameAsc(current.getId());
        } else {
            employees = employeeRepository.findByUserId(current.getId())
                    .map(List::of)
                    .orElseGet(List::of);
        }
        return employees.stream().map(EmployeeDto::from).toList();
    }

    @Transactional(readOnly = true)
    public EmployeeDto get(Long id, AuthPrincipal current) {
        Employee employee = find(id);
        accessGuard.requireEmployeeRead(current, employee);
        return EmployeeDto.from(employee);
    }

    @Transactional
    public EmployeeDto create(EmployeeCreateRequest request, AuthPrincipal current) {
        accessGuard.requireEmployeeWrite(current);
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("EMAIL_IN_USE", "An account with this email already exists");
        }
        Pod pod = podRepository.findById(request.podId())
                .orElseThrow(() -> ApiException.notFound("Pod not found"));

        boolean active = request.active() == null || request.active();
        AppUser user = new AppUser(email, passwordEncoder.encode(request.password()), Role.EMPLOYEE, active);
        userRepository.save(user);

        Employee employee = new Employee(user, pod, request.name().trim(), active);
        employeeRepository.save(employee);
        return EmployeeDto.from(employee);
    }

    @Transactional
    public EmployeeDto update(Long id, EmployeeUpdateRequest request, AuthPrincipal current) {
        accessGuard.requireEmployeeWrite(current);
        Employee employee = find(id);
        Pod pod = podRepository.findById(request.podId())
                .orElseThrow(() -> ApiException.notFound("Pod not found"));

        employee.setName(request.name().trim());
        employee.setPod(pod);
        if (request.active() != null) {
            employee.setActive(request.active());
            employee.getUser().setActive(request.active());
        }
        return EmployeeDto.from(employee);
    }

    @Transactional
    public void softDelete(Long id, AuthPrincipal current) {
        accessGuard.requireEmployeeWrite(current);
        Employee employee = find(id);
        employee.setActive(false);
        employee.getUser().setActive(false);
    }

    private Employee find(Long id) {
        return employeeRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Employee not found"));
    }
}
