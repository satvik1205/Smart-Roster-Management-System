package com.datastraw.roster.service;

import com.datastraw.roster.domain.ConflictSeverity;
import com.datastraw.roster.domain.RosterConflict;
import com.datastraw.roster.domain.RosterEntry;
import com.datastraw.roster.dto.PublishResultDto;
import com.datastraw.roster.dto.RosterPublishRequest;
import com.datastraw.roster.repository.RosterEntryRepository;
import com.datastraw.roster.security.AccessGuard;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RosterPublishService {
    private final RosterValidationService validationService;
    private final RosterEntryRepository entryRepository;
    private final AccessGuard accessGuard;
    private final Clock clock;

    @Transactional
    public PublishResultDto publish(int year, int month, RosterPublishRequest request,
                                    AuthPrincipal current) {
        accessGuard.requireAdmin(current);
        YearMonth period = RosterPeriods.of(year, month);
        List<RosterEntry> entries = entryRepository.findAllByWorkDateBetween(
                period.atDay(1), period.atEndOfMonth());
        if (entries.isEmpty()) {
            throw ApiException.conflict("ROSTER_NOT_GENERATED",
                    "Generate the roster before publishing it");
        }

        List<RosterConflict> conflicts = validationService.recompute(period);
        int highConflicts = (int) conflicts.stream()
                .filter(conflict -> conflict.getSeverity() == ConflictSeverity.HIGH)
                .count();
        if (highConflicts > 0 && !request.override()) {
            throw ApiException.conflict("PUBLISH_BLOCKED",
                    "The roster has " + highConflicts
                            + " high-severity conflicts. Resolve them or publish with an explicit override.");
        }

        Instant publishedAt = clock.instant();
        for (RosterEntry entry : entries) {
            entry.setPublished(true);
            entry.setPublishedAt(publishedAt);
        }
        entryRepository.saveAll(entries);
        return new PublishResultDto(
                year,
                month,
                true,
                entries.size(),
                conflicts.size(),
                highConflicts,
                request.override() && highConflicts > 0,
                publishedAt);
    }
}
