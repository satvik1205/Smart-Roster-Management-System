package com.datastraw.roster.dto;

import com.datastraw.roster.domain.CalendarType;

import java.util.List;

public record BrandOperatingRuleDto(
        Long brandId,
        CalendarType calendarType,
        List<BrandProcessRuleDto> processRules
) {
}
