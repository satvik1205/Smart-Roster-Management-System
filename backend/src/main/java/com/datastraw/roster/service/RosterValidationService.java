package com.datastraw.roster.service;

import com.datastraw.roster.domain.Brand;
import com.datastraw.roster.domain.ConflictSeverity;
import com.datastraw.roster.domain.ConflictType;
import com.datastraw.roster.domain.Employee;
import com.datastraw.roster.domain.ProcessEntity;
import com.datastraw.roster.domain.RosterConflict;
import com.datastraw.roster.domain.RosterEntry;
import com.datastraw.roster.repository.RosterConflictRepository;
import com.datastraw.roster.repository.RosterEntryRepository;
import com.datastraw.roster.service.RosterContext.BrandProcessKey;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class RosterValidationService {
    private final RosterContextLoader contextLoader;
    private final RosterEntryRepository entryRepository;
    private final RosterConflictRepository conflictRepository;
    private final Clock clock;

    @Transactional
    public List<RosterConflict> recompute(YearMonth month) {
        RosterContext context = contextLoader.load(month);
        conflictRepository.deleteAllByWorkDateBetween(context.startDate(), context.endDate());
        return persistComputed(context);
    }

    /**
     * Recomputes only the supplied dates inside the month. Used when a leave is
     * approved so unaffected conflict rows keep their identity and audit history.
     */
    @Transactional
    public List<RosterConflict> recomputeDates(YearMonth month, Collection<LocalDate> dates) {
        RosterContext context = contextLoader.load(month);
        List<LocalDate> scoped = dates.stream()
                .filter(date -> !date.isBefore(context.startDate()) && !date.isAfter(context.endDate()))
                .distinct()
                .sorted()
                .toList();
        if (scoped.isEmpty()) {
            return List.of();
        }
        conflictRepository.deleteAllByWorkDateIn(scoped);
        List<RosterEntry> entries = entryRepository.findAllByWorkDateBetween(
                context.startDate(), context.endDate());
        List<RosterConflict> computed = compute(context, entries, clock.instant()).stream()
                .filter(conflict -> scoped.contains(conflict.getWorkDate()))
                .toList();
        return sorted(conflictRepository.saveAll(computed));
    }

    private List<RosterConflict> persistComputed(RosterContext context) {
        List<RosterEntry> entries = entryRepository.findAllByWorkDateBetween(
                context.startDate(), context.endDate());
        List<RosterConflict> conflicts = compute(context, entries, clock.instant());
        return sorted(conflictRepository.saveAll(conflicts));
    }

    public List<RosterConflict> compute(RosterContext context, List<RosterEntry> entries,
                                        Instant createdAt) {
        List<RosterConflict> conflicts = new ArrayList<>();
        Map<BrandProcessKey, Map<LocalDate, List<RosterEntry>>> entriesBySlot = new HashMap<>();
        for (RosterEntry entry : entries) {
            BrandProcessKey key = new BrandProcessKey(
                    entry.getBrand().getId(), entry.getProcess().getId());
            entriesBySlot.computeIfAbsent(key, ignored -> new HashMap<>())
                    .computeIfAbsent(entry.getWorkDate(), ignored -> new ArrayList<>())
                    .add(entry);
        }

        for (Brand brand : context.brands()) {
            if (!brand.isActive()) {
                continue;
            }
            for (ProcessEntity process : context.processes()) {
                BrandProcessKey key = new BrandProcessKey(brand.getId(), process.getId());
                Map<LocalDate, List<RosterEntry>> byDate =
                        entriesBySlot.getOrDefault(key, Map.of());
                int required = context.required(key);
                for (LocalDate date : context.dates()) {
                    List<RosterEntry> scheduled = byDate.getOrDefault(date, List.of());
                    boolean open = context.brandOpen(brand, date);
                    if (!open) {
                        for (RosterEntry entry : scheduled) {
                            conflicts.add(new RosterConflict(
                                    ConflictType.RULE_VIOLATED,
                                    date,
                                    brand,
                                    process,
                                    entry.getEmployee(),
                                    "%s is closed on %s for the %s calendar; %s is still scheduled"
                                            .formatted(brand.getName(), date,
                                                    context.calendarType(brand),
                                                    entry.getEmployee().getName()),
                                    createdAt));
                        }
                        continue;
                    }
                    if (required <= 0 || scheduled.size() >= required) {
                        continue;
                    }

                    List<Employee> available = context.eligible(key).stream()
                            .filter(employee -> context.employeeAvailable(employee, date))
                            .toList();
                    if (available.size() < required) {
                        // PDF rule: a single-resource slot is "no available employee";
                        // a multi-resource slot is always "insufficient coverage",
                        // including when every assigned employee is unavailable.
                        boolean singleResource = required == 1;
                        ConflictType type = singleResource
                                ? ConflictType.NO_AVAILABLE_EMPLOYEE
                                : ConflictType.INSUFFICIENT_COVERAGE;
                        String message = singleResource
                                ? "%s / %s has no available employee on %s"
                                        .formatted(brand.getName(), process.getName().name(), date)
                                : "%s / %s needs %d, only %d available on %s"
                                        .formatted(brand.getName(), process.getName().name(),
                                                required, available.size(), date);
                        conflicts.add(new RosterConflict(
                                type,
                                date,
                                brand,
                                process,
                                null,
                                message,
                                createdAt));
                    } else {
                        conflicts.add(new RosterConflict(
                                ConflictType.COVERAGE_GAP,
                                date,
                                brand,
                                process,
                                null,
                                "%s / %s has %d of %d seats filled; %d backup%s available on %s"
                                        .formatted(brand.getName(), process.getName().name(),
                                                scheduled.size(), required,
                                                available.size() - scheduled.size(),
                                                available.size() - scheduled.size() == 1 ? "" : "s",
                                                date),
                                createdAt));
                    }
                }
            }
        }

        for (RosterEntry entry : entries) {
            Brand brand = entry.getBrand();
            ProcessEntity process = entry.getProcess();
            Employee employee = entry.getEmployee();
            LocalDate date = entry.getWorkDate();
            if (!brand.isActive()) {
                conflicts.add(new RosterConflict(
                        ConflictType.RULE_VIOLATED,
                        date,
                        brand,
                        process,
                        employee,
                        "%s is inactive; %s is still scheduled"
                                .formatted(brand.getName(), employee.getName()),
                        createdAt));
                continue;
            }
            if (!context.brandOpen(brand, date)) {
                continue;
            }
            if (!employee.isActive()) {
                conflicts.add(new RosterConflict(
                        ConflictType.RULE_VIOLATED,
                        date,
                        brand,
                        process,
                        employee,
                        "%s is inactive and cannot be scheduled"
                                .formatted(employee.getName()),
                        createdAt));
                continue;
            }
            BrandProcessKey key = new BrandProcessKey(brand.getId(), process.getId());
            if (!context.isEligible(key, employee.getId())) {
                conflicts.add(new RosterConflict(
                        ConflictType.RULE_VIOLATED,
                        date,
                        brand,
                        process,
                        employee,
                        "%s is no longer assigned to %s / %s"
                                .formatted(employee.getName(), brand.getName(),
                                        process.getName().name()),
                        createdAt));
                continue;
            }
            if (context.onApprovedLeave(employee.getId(), date)) {
                conflicts.add(new RosterConflict(
                        ConflictType.PREFERENCE_VIOLATED,
                        date,
                        brand,
                        process,
                        employee,
                        "%s is scheduled on approved leave (%s)"
                                .formatted(employee.getName(), date),
                        createdAt));
            } else if (context.onWeeklyOff(employee.getId(), date)) {
                conflicts.add(new RosterConflict(
                        ConflictType.PREFERENCE_VIOLATED,
                        date,
                        brand,
                        process,
                        employee,
                        "%s is scheduled on a weekly off day (%s)"
                                .formatted(employee.getName(), date),
                        createdAt));
            }
        }

        Map<EmployeeDate, List<RosterEntry>> byEmployeeDate = new HashMap<>();
        for (RosterEntry entry : entries) {
            EmployeeDate key = new EmployeeDate(entry.getEmployee().getId(), entry.getWorkDate());
            byEmployeeDate.computeIfAbsent(key, ignored -> new ArrayList<>()).add(entry);
        }
        for (Map.Entry<EmployeeDate, List<RosterEntry>> group : byEmployeeDate.entrySet()) {
            List<RosterEntry> overlapping = group.getValue();
            if (overlapping.size() < 2) {
                continue;
            }
            RosterEntry first = overlapping.get(0);
            String placements = overlapping.stream()
                    .map(entry -> entry.getBrand().getName() + " / "
                            + entry.getProcess().getName().name())
                    .distinct()
                    .sorted()
                    .reduce((left, right) -> left + ", " + right)
                    .orElse("");
            conflicts.add(new RosterConflict(
                    ConflictType.OVERLAP,
                    group.getKey().date(),
                    null,
                    null,
                    first.getEmployee(),
                    "%s is booked %d times on %s (%s)"
                            .formatted(first.getEmployee().getName(), overlapping.size(),
                                    group.getKey().date(), placements),
                    createdAt));
        }

        return sorted(conflicts);
    }

    public List<RosterConflict> sorted(List<RosterConflict> conflicts) {
        return conflicts.stream()
                .sorted(Comparator
                        .comparing((RosterConflict conflict) -> conflict.getSeverity()
                                == ConflictSeverity.HIGH ? 0 : 1)
                        .thenComparing(RosterConflict::getWorkDate)
                        .thenComparing(conflict -> conflict.getBrand() == null
                                ? "" : conflict.getBrand().getName())
                        .thenComparing(conflict -> conflict.getProcess() == null
                                ? "" : conflict.getProcess().getName().name())
                        .thenComparing(conflict -> conflict.getEmployee() == null
                                ? "" : conflict.getEmployee().getName())
                        .thenComparing(conflict -> conflict.getType().name()))
                .toList();
    }

    private record EmployeeDate(Long employeeId, LocalDate date) {
    }
}
