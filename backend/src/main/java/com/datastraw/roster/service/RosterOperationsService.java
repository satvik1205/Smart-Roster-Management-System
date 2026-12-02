package com.datastraw.roster.service;

import com.datastraw.roster.domain.ConflictType;
import com.datastraw.roster.domain.Employee;
import com.datastraw.roster.domain.RosterConflict;
import com.datastraw.roster.domain.RosterEntry;
import com.datastraw.roster.dto.BackupSuggestionDto;
import com.datastraw.roster.dto.RosterConflictDto;
import com.datastraw.roster.dto.RosterFixRequest;
import com.datastraw.roster.dto.RosterMonthDto;
import com.datastraw.roster.repository.EmployeeRepository;
import com.datastraw.roster.repository.RosterConflictRepository;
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
public class RosterOperationsService {
    private final RosterContextLoader contextLoader;
    private final RosterEntryRepository entryRepository;
    private final RosterConflictRepository conflictRepository;
    private final EmployeeRepository employeeRepository;
    private final RosterValidationService validationService;
    private final RosterQueryService queryService;
    private final BackupSuggestionService backupSuggestionService;
    private final AccessGuard accessGuard;
    private final Clock clock;

    @Transactional
    public List<RosterConflictDto> revalidate(int year, int month, AuthPrincipal current) {
        accessGuard.requireAdmin(current);
        YearMonth period = RosterPeriods.of(year, month);
        List<RosterEntry> entries = entryRepository.findAllByWorkDateBetween(
                period.atDay(1), period.atEndOfMonth());
        if (entries.isEmpty()) {
            throw ApiException.conflict("ROSTER_NOT_GENERATED",
                    "Generate the roster before revalidating it");
        }
        validationService.recompute(period);
        return queryService.conflicts(year, month, current);
    }

    @Transactional
    public RosterMonthDto fixConflict(int year, int month, Long conflictId,
                                      RosterFixRequest request, AuthPrincipal current) {
        accessGuard.requireAdmin(current);
        YearMonth period = RosterPeriods.of(year, month);
        RosterConflict conflict = conflictRepository.findById(conflictId)
                .orElseThrow(() -> ApiException.notFound("Roster conflict not found"));
        if (!YearMonth.from(conflict.getWorkDate()).equals(period)) {
            throw ApiException.notFound("Roster conflict not found");
        }
        if (conflict.getBrand() == null || conflict.getProcess() == null
                || !isCoverageType(conflict.getType())) {
            throw ApiException.badRequest("CONFLICT_NOT_FIXABLE",
                    "Only coverage conflicts can be resolved with a backup employee");
        }

        RosterContext context = contextLoader.load(period);
        List<RosterEntry> entries = entryRepository.findAllByWorkDateBetween(
                period.atDay(1), period.atEndOfMonth());
        List<BackupSuggestionDto> suggestions = backupSuggestionService
                .suggest(conflict, context, entries);
        boolean suggested = suggestions.stream()
                .anyMatch(suggestion -> suggestion.employeeId().equals(request.employeeId()));
        if (!suggested) {
            throw ApiException.badRequest("INVALID_BACKUP",
                    "The selected employee is not an available backup for this conflict");
        }
        if (entryRepository.existsByEmployeeIdAndWorkDate(
                request.employeeId(), conflict.getWorkDate())) {
            throw ApiException.conflict("ROSTER_DOUBLE_BOOKED",
                    "The selected employee is already booked on this date");
        }

        Employee employee = employeeRepository.findById(request.employeeId())
                .orElseThrow(() -> ApiException.notFound("Employee not found"));
        boolean published = !entries.isEmpty()
                && entries.stream().allMatch(RosterEntry::isPublished);
        Instant now = clock.instant();
        RosterEntry entry = new RosterEntry(employee, conflict.getBrand(), conflict.getProcess(),
                conflict.getWorkDate(), published, now);
        if (published) {
            entry.setPublishedAt(now);
        }
        entryRepository.save(entry);
        validationService.recompute(period);
        return queryService.month(year, month, current);
    }

    private boolean isCoverageType(ConflictType type) {
        return type == ConflictType.NO_AVAILABLE_EMPLOYEE
                || type == ConflictType.INSUFFICIENT_COVERAGE
                || type == ConflictType.COVERAGE_GAP;
    }
}
