package com.datastraw.roster.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BrandRequest(
        @NotBlank(message = "Brand name is required")
        @Size(max = 80, message = "Brand name must be at most 80 characters")
        String name,

        Boolean active
) {
}
