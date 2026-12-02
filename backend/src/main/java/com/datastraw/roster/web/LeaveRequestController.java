package com.datastraw.roster.web;

import com.datastraw.roster.dto.LeaveDecisionRequest;
import com.datastraw.roster.dto.LeaveRequestCreateRequest;
import com.datastraw.roster.dto.LeaveRequestDto;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.service.LeaveRequestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/leave-requests")
@RequiredArgsConstructor
public class LeaveRequestController {
    private final LeaveRequestService leaveRequestService;

    @GetMapping
    public List<LeaveRequestDto> list(@RequestParam(required = false) Long employeeId,
                                      @AuthenticationPrincipal AuthPrincipal current) {
        return leaveRequestService.list(employeeId, current);
    }

    @GetMapping("/{id}")
    public LeaveRequestDto get(@PathVariable Long id,
                               @AuthenticationPrincipal AuthPrincipal current) {
        return leaveRequestService.get(id, current);
    }

    @PostMapping
    public ResponseEntity<LeaveRequestDto> create(
            @Valid @RequestBody LeaveRequestCreateRequest request,
            @AuthenticationPrincipal AuthPrincipal current) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(leaveRequestService.create(request, current));
    }

    @PatchMapping("/{id}/decision")
    public LeaveRequestDto decide(@PathVariable Long id,
                                  @Valid @RequestBody LeaveDecisionRequest request,
                                  @AuthenticationPrincipal AuthPrincipal current) {
        return leaveRequestService.decide(id, request, current);
    }
}
