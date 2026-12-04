package com.datastraw.roster.service;

import com.datastraw.roster.domain.Brand;
import com.datastraw.roster.domain.ConflictSeverity;
import com.datastraw.roster.domain.ConflictType;
import com.datastraw.roster.domain.Employee;
import com.datastraw.roster.domain.ProcessEntity;
import com.datastraw.roster.domain.RosterConflict;
import com.datastraw.roster.domain.RosterEntry;
import com.datastraw.roster.dto.BackupSuggestionDto;
import com.datastraw.roster.dto.RosterAffectedSlotDto;
import com.datastraw.roster.dto.RosterChangeSimulationDto;
import com.datastraw.roster.dto.RosterConflictDto;
import com.datastraw.roster.dto.RosterSimulateChangeRequest;
import com.datastraw.roster.repository.AssignmentRepository;
import com.datastraw.roster.repository.EmployeeRepository;
import com.datastraw.roster.repository.RosterEntryRepository;
import com.datastraw.roster.security.AccessGuard;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.service.RosterContext.BrandProcessKey;
import com.datastraw.roster.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Read-only impact analysis for manual roster changes. Nothing is persisted:
 * conflicts are recomputed in memory so the UI can preview the effect and offer
 * backups before an administrator commits the edit.
 */
@Service
@RequiredArgsConstructor
public class SimulateChangeService {
    private static final Set<ConflictType> COVERAGE_TYPES = Set.of(
            ConflictType.NO_AVAILABLE_EMPLOYEE,
            ConflictType.INSUFFICIENT_COVERAGE,
            ConflictType.COVERAGE_GAP);

    private final RosterContextLoader contextLoader;
    private final RosterEntryRepository entryRepository;
    private final EmployeeRepository employeeRepository;
    private final AssignmentRepository assignmentRepository;
    private final RosterValidationService validationService;
    private final BackupSuggestionService backupSuggestionService;
    private final AccessGuard accessGuard;
    private final Clock clock;

    @Transactional(readOnly = true)
    public RosterChangeSimulationDto simulate(int year, int month,
                                               RosterSimulateChangeRequest request,
                                               AuthPrincipal current) {
        accessGuard.requireAdmin(current);
        YearMonth period = RosterPeriods.of(year, month);
        RosterContext context = contextLoader.load(period);
        List<RosterEntry> entries = entryRepository.findAllByWorkDateBetween(
                period.atDay(1), period.atEndOfMonth());
        if (entries.isEmpty()) {
            throw ApiException.conflict("ROSTER_NOT_GENERATED",
                    "Generate the roster before simulating a change");
        }

        Instant now = clock.instant();
        List<RosterEntry> simulated = new ArrayList<>(entries);
        Set<SlotKey> affectedKeys = new LinkedHashSet<>();
        Map<SlotKey, List<Long>> impactedEntryIds = new HashMap<>();

        String mode;
        Long employeeId;
        String employeeName;
        LocalDate startDate;
        LocalDate endDate;
        int affectedEntries;
        boolean reassignment = request.entryId() != null
                || request.proposedEmployeeId() != null;

        if (reassignment) {
            if (request.entryId() == null || request.proposedEmployeeId() == null
                    || request.employeeId() != null || request.startDate() != null
                    || request.endDate() != null) {
                throw ApiException.badRequest("INVALID_SIMULATION",
                        "Reassignment requires entryId and proposedEmployeeId only");
            }
            RosterEntry entry = entries.stream()
                    .filter(candidate -> candidate.getId().equals(request.entryId()))
                    .findFirst()
                    .orElseThrow(() -> ApiException.notFound("Roster entry not found"));
            Employee proposed = employeeRepository.findById(request.proposedEmployeeId())
                    .orElseThrow(() -> ApiException.notFound("Employee not found"));
            if (!proposed.isActive()) {
                throw ApiException.badRequest("EMPLOYEE_NOT_ELIGIBLE",
                        "The proposed employee is inactive");
            }
            if (!assignmentRepository.existsByEmployeeIdAndBrandIdAndProcessId(
                    proposed.getId(), entry.getBrand().getId(), entry.getProcess().getId())) {
                throw ApiException.badRequest("EMPLOYEE_NOT_ELIGIBLE",
                        "The proposed employee is not assigned to this brand and process");
            }
            List<RosterEntry> displaced = simulated.stream()
                    .filter(candidate -> candidate.getEmployee().getId().equals(proposed.getId()))
                    .filter(candidate -> candidate.getWorkDate().equals(entry.getWorkDate()))
                    .filter(candidate -> !candidate.getId().equals(entry.getId()))
                    .toList();

            simulated.removeAll(displaced);
            simulated.remove(entry);
            simulated.add(new RosterEntry(proposed, entry.getBrand(), entry.getProcess(),
                    entry.getWorkDate(), entry.isPublished(), entry.getGeneratedAt()));
            mode = "REASSIGNMENT";
            employeeId = proposed.getId();
            employeeName = proposed.getName();
            startDate = entry.getWorkDate();
            endDate = entry.getWorkDate();
            affectedEntries = 1 + displaced.size();
            SlotKey key = slotKey(entry);
            affectedKeys.add(key);
            impactedEntryIds.computeIfAbsent(key, ignored -> new ArrayList<>())
                    .add(entry.getId());
            for (RosterEntry removed : displaced) {
                SlotKey removedKey = slotKey(removed);
                affectedKeys.add(removedKey);
                impactedEntryIds.computeIfAbsent(removedKey, ignored -> new ArrayList<>())
                        .add(removed.getId());
            }
        } else {
            if (request.employeeId() == null || request.startDate() == null
                    || request.endDate() == null) {
                throw ApiException.badRequest("INVALID_SIMULATION",
                        "Absence requires employeeId, startDate and endDate");
            }
            if (request.startDate().isAfter(request.endDate())) {
                throw ApiException.badRequest("INVALID_DATE_RANGE",
                        "Simulation start date must be on or before the end date");
            }
            Employee absent = employeeRepository.findById(request.employeeId())
                    .orElseThrow(() -> ApiException.notFound("Employee not found"));
            LocalDate from = request.startDate().isBefore(context.startDate())
                    ? context.startDate() : request.startDate();
            LocalDate until = request.endDate().isAfter(context.endDate())
                    ? context.endDate() : request.endDate();
            mode = "ABSENCE";
            employeeId = absent.getId();
            employeeName = absent.getName();
            startDate = from;
            endDate = until;

            List<RosterEntry> removed = simulated.stream()
                    .filter(entry -> entry.getEmployee().getId().equals(absent.getId()))
                    .filter(entry -> !entry.getWorkDate().isBefore(from)
                            && !entry.getWorkDate().isAfter(until))
                    .toList();
            simulated.removeAll(removed);
            affectedEntries = removed.size();
            for (RosterEntry entry : removed) {
                SlotKey key = slotKey(entry);
                affectedKeys.add(key);
                impactedEntryIds.computeIfAbsent(key, ignored -> new ArrayList<>())
                        .add(entry.getId());
            }
        }

        List<RosterConflict> before = validationService.compute(context, entries, now);
        List<RosterConflict> after = validationService.compute(context, simulated, now);
        Set<String> beforeKeys = before.stream().map(this::conflictKey)
                .collect(java.util.stream.Collectors.toSet());
        Set<String> afterKeys = after.stream().map(this::conflictKey)
                .collect(java.util.stream.Collectors.toSet());
        List<RosterConflict> introduced = after.stream()
                .filter(conflict -> !beforeKeys.contains(conflictKey(conflict)))
                .toList();
        List<RosterConflict> resolved = before.stream()
                .filter(conflict -> !afterKeys.contains(conflictKey(conflict)))
                .toList();

        List<RosterAffectedSlotDto> affectedSlots = new ArrayList<>();
        for (SlotKey key : affectedKeys) {
            Brand brand = context.brand(key.brandId());
            ProcessEntity process = context.process(key.processId());
            if (brand == null || process == null) {
                continue;
            }
            int required = context.required(
                    new BrandProcessKey(key.brandId(), key.processId()));
            int scheduledBefore = count(entries, key);
            int scheduledAfter = count(simulated, key);
            List<BackupSuggestionDto> backups = after.stream()
                    .filter(conflict -> COVERAGE_TYPES.contains(conflict.getType()))
                    .filter(conflict -> conflict.getWorkDate().equals(key.date())
                            && conflict.getBrand() != null && conflict.getProcess() != null
                            && conflict.getBrand().getId().equals(key.brandId())
                            && conflict.getProcess().getId().equals(key.processId()))
                    .findFirst()
                    .map(conflict -> backupSuggestionService.suggest(
                            conflict, context, simulated))
                    .orElse(List.of());
            affectedSlots.add(new RosterAffectedSlotDto(
                    brand.getId(),
                    brand.getName(),
                    process.getId(),
                    process.getName().name(),
                    key.date(),
                    required,
                    scheduledBefore,
                    scheduledAfter,
                    scheduledAfter >= required,
                    List.copyOf(impactedEntryIds.getOrDefault(key, List.of())),
                    backups));
        }
        affectedSlots.sort(Comparator
                .comparing(RosterAffectedSlotDto::workDate)
                .thenComparing(RosterAffectedSlotDto::brandName)
                .thenComparing(RosterAffectedSlotDto::processName));

        return new RosterChangeSimulationDto(
                mode,
                employeeId,
                employeeName,
                startDate,
                endDate,
                entries.size(),
                simulated.size(),
                affectedEntries,
                before.size(),
                after.size(),
                highCount(before),
                highCount(after),
                affectedSlots,
                toDtos(validationService.sorted(introduced), context, simulated),
                toDtos(validationService.sorted(resolved), context, entries));
    }

    private List<RosterConflictDto> toDtos(List<RosterConflict> conflicts,
                                           RosterContext context,
                                           List<RosterEntry> entries) {
        return conflicts.stream()
                .map(conflict -> RosterConflictDto.from(conflict,
                        backupSuggestionService.suggest(conflict, context, entries)))
                .toList();
    }

    private int count(List<RosterEntry> entries, SlotKey key) {
        return (int) entries.stream()
                .filter(entry -> entry.getWorkDate().equals(key.date())
                        && entry.getBrand().getId().equals(key.brandId())
                        && entry.getProcess().getId().equals(key.processId()))
                .count();
    }

    private int highCount(List<RosterConflict> conflicts) {
        return (int) conflicts.stream()
                .filter(conflict -> conflict.getSeverity() == ConflictSeverity.HIGH)
                .count();
    }

    private String conflictKey(RosterConflict conflict) {
        return conflict.getType().name()
                + "|" + conflict.getWorkDate()
                + "|" + id(conflict.getBrand())
                + "|" + id(conflict.getProcess())
                + "|" + id(conflict.getEmployee());
    }

    private Long id(Brand brand) {
        return brand == null ? null : brand.getId();
    }

    private Long id(ProcessEntity process) {
        return process == null ? null : process.getId();
    }

    private Long id(Employee employee) {
        return employee == null ? null : employee.getId();
    }

    private SlotKey slotKey(RosterEntry entry) {
        return new SlotKey(entry.getWorkDate(), entry.getBrand().getId(),
                entry.getProcess().getId());
    }

    private record SlotKey(LocalDate date, Long brandId, Long processId) {
    }
}
