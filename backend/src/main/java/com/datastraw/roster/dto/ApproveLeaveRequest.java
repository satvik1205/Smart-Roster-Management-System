package com.datastraw.roster.dto;

import jakarta.validation.constraints.Size;

public record ApproveLeaveRequest(
        @Size(max = 500, message = "Decision note must be at most 500 characters")
        String decisionNote
) {
}
