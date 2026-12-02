package com.datastraw.roster.service;

import com.datastraw.roster.web.ApiException;

import java.time.YearMonth;

public final class RosterPeriods {
    private RosterPeriods() {
    }

    public static YearMonth of(int year, int month) {
        if (year < 2000 || year > 2100 || month < 1 || month > 12) {
            throw ApiException.badRequest("INVALID_ROSTER_PERIOD",
                    "Roster period must use a year between 2000 and 2100 and a month between 1 and 12");
        }
        return YearMonth.of(year, month);
    }
}
