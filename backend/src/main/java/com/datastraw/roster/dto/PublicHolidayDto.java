package com.datastraw.roster.dto;

import com.datastraw.roster.domain.PublicHoliday;

import java.time.LocalDate;

public record PublicHolidayDto(Long id, String name, LocalDate date) {
    public static PublicHolidayDto from(PublicHoliday holiday) {
        return new PublicHolidayDto(holiday.getId(), holiday.getName(), holiday.getDate());
    }
}
