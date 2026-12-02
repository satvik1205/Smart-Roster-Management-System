package com.datastraw.roster.web;

import com.datastraw.roster.dto.EmployeeAvailabilityDto;
import com.datastraw.roster.dto.EmployeeAvailabilityRequest;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.service.EmployeeAvailabilityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/employees/{employeeId}/availability")
@RequiredArgsConstructor
public class EmployeeAvailabilityController {
    private final EmployeeAvailabilityService availabilityService;

    @GetMapping
    public EmployeeAvailabilityDto get(@PathVariable Long employeeId,
                                       @AuthenticationPrincipal AuthPrincipal current) {
        return availabilityService.get(employeeId, current);
    }

    @PutMapping
    public EmployeeAvailabilityDto update(@PathVariable Long employeeId,
                                          @Valid @RequestBody EmployeeAvailabilityRequest request,
                                          @AuthenticationPrincipal AuthPrincipal current) {
        return availabilityService.update(employeeId, request, current);
    }
}
