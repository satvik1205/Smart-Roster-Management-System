package com.datastraw.roster.dto;

import java.time.Instant;

public record PublishResultDto(
        int year,
        int month,
        boolean published,
        int entriesPublished,
        int conflictCount,
        int highConflictCount,
        boolean overridden,
        Instant publishedAt
) {
}
