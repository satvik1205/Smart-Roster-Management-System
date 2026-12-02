package com.datastraw.roster.dto;

import com.datastraw.roster.domain.LeaveStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LeaveDecisionRequest(
        @NotNull(message = "Decision is required")
        LeaveStatus status,

        @Size(max = 500, message = "Decision note must be at most 500 characters")
        String decisionNote
) {
}
