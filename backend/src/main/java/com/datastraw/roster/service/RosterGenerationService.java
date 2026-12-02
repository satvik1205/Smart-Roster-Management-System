package com.datastraw.roster.service;

import com.datastraw.roster.domain.Brand;
import com.datastraw.roster.domain.Employee;
import com.datastraw.roster.domain.ProcessEntity;
import com.datastraw.roster.domain.RosterEntry;
import com.datastraw.roster.dto.RosterMonthDto;
import com.datastraw.roster.dto.RosterPeriodRequest;
import com.datastraw.roster.repository.RosterEntryRepository;
import com.datastraw.roster.security.AccessGuard;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.service.RosterContext.BrandProcessKey;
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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class RosterGenerationService {
    private final RosterContextLoader contextLoader;
    private final RosterEntryRepository entryRepository;
    private final RosterValidationService validationService;
    private final RosterQueryService queryService;
    private final AccessGuard accessGuard;
    private final Clock clock;

    @Transactional
    public RosterMonthDto generate(RosterPeriodRequest request, AuthPrincipal current) {
        accessGuard.requireAdmin(current);
        YearMonth month = RosterPeriods.of(request.year(), request.month());
        RosterContext context = contextLoader.load(month);
        entryRepository.deleteAllByWorkDateBetween(context.startDate(), context.endDate());

        Instant generatedAt = clock.instant();
        List<RosterEntry> generated = new ArrayList<>();
        Map<Long, Set<LocalDate>> bookings = new HashMap<>();
        Map<Long, Integer> assignmentCounts = new HashMap<>();

        for (LocalDate date : context.dates()) {
            for (Brand brand : context.brands()) {
                if (!brand.isActive() || !context.brandOpen(brand, date)) {
                    continue;
                }
                for (ProcessEntity process : context.processes()) {
                    BrandProcessKey key = new BrandProcessKey(brand.getId(), process.getId());
                    int required = context.required(key);
                    if (required <= 0) {
                        continue;
                    }
                    List<Employee> candidates = context.eligible(key).stream()
                            .filter(employee -> context.employeeAvailable(employee, date))
                            .filter(employee -> !bookings
                                    .getOrDefault(employee.getId(), Set.of())
                                    .contains(date))
                            .sorted(Comparator
                                    .comparingInt((Employee employee) ->
                                            assignmentCounts.getOrDefault(employee.getId(), 0))
                                    .thenComparing(Employee::getId))
                            .toList();

                    int seats = Math.min(required, candidates.size());
                    for (int index = 0; index < seats; index++) {
                        Employee employee = candidates.get(index);
                        generated.add(new RosterEntry(
                                employee, brand, process, date, false, generatedAt));
                        bookings.computeIfAbsent(employee.getId(), ignored -> new HashSet<>())
                                .add(date);
                        assignmentCounts.merge(employee.getId(), 1, Integer::sum);
                    }
                }
            }
        }

        entryRepository.saveAll(generated);
        validationService.recompute(month);
        return queryService.month(request.year(), request.month(), current);
    }
}
