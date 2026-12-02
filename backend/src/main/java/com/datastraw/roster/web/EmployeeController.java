package com.datastraw.roster.web;

import com.datastraw.roster.dto.EmployeeCreateRequest;
import com.datastraw.roster.dto.EmployeeDto;
import com.datastraw.roster.dto.EmployeeScheduleDto;
import com.datastraw.roster.dto.EmployeeUpdateRequest;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.service.EmployeeService;
import com.datastraw.roster.service.RosterQueryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/employees")
@RequiredArgsConstructor
public class EmployeeController {
    private final EmployeeService employeeService;
    private final RosterQueryService rosterQueryService;

    @GetMapping
    public List<EmployeeDto> list(@AuthenticationPrincipal AuthPrincipal current) {
        return employeeService.list(current);
    }

    @GetMapping("/{id}")
    public EmployeeDto get(@PathVariable Long id, @AuthenticationPrincipal AuthPrincipal current) {
        return employeeService.get(id, current);
    }

    @GetMapping("/{id}/schedule")
    public EmployeeScheduleDto schedule(
            @PathVariable Long id,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @AuthenticationPrincipal AuthPrincipal current) {
        return rosterQueryService.employeeSchedule(id, start, current);
    }

    @PostMapping
    public ResponseEntity<EmployeeDto> create(@Valid @RequestBody EmployeeCreateRequest request,
                                              @AuthenticationPrincipal AuthPrincipal current) {
        return ResponseEntity.status(HttpStatus.CREATED).body(employeeService.create(request, current));
    }

    @PutMapping("/{id}")
    public EmployeeDto update(@PathVariable Long id,
                              @Valid @RequestBody EmployeeUpdateRequest request,
                              @AuthenticationPrincipal AuthPrincipal current) {
        return employeeService.update(id, request, current);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id,
                                       @AuthenticationPrincipal AuthPrincipal current) {
        employeeService.softDelete(id, current);
        return ResponseEntity.noContent().build();
    }
}
