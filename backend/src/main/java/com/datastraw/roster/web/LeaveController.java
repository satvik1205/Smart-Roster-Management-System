package com.datastraw.roster.web;

import com.datastraw.roster.dto.ApproveLeaveRequest;
import com.datastraw.roster.dto.LeaveApprovalResultDto;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.service.LeaveApprovalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/leaves")
@RequiredArgsConstructor
public class LeaveController {
    private final LeaveApprovalService leaveApprovalService;

    @PostMapping("/{id}/approve")
    public LeaveApprovalResultDto approve(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) ApproveLeaveRequest request,
            @AuthenticationPrincipal AuthPrincipal current) {
        return leaveApprovalService.approve(id, request, current);
    }
}
