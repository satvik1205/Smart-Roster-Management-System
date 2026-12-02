package com.datastraw.roster.dto;

import com.datastraw.roster.domain.ProcessType;
import jakarta.validation.constraints.NotNull;

public record ProcessRequest(
        @NotNull(message = "Process name is required")
        ProcessType name
) {
}
