package com.datastraw.roster.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record PodRequest(
        @NotBlank(message = "Pod name is required")
        @Size(max = 80, message = "Pod name must be at most 80 characters")
        String name,

        @NotNull(message = "Pod lead is required")
        @Positive(message = "Pod lead is required")
        Long podLeadId
) {
}
