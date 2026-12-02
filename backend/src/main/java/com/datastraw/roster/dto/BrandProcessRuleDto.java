package com.datastraw.roster.dto;

public record BrandProcessRuleDto(
        Long processId,
        String processName,
        int minHeadcount
) {
}
