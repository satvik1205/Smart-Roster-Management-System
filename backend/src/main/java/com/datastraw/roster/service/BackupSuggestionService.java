package com.datastraw.roster.service;

import com.datastraw.roster.domain.ConflictType;
import com.datastraw.roster.domain.Employee;
import com.datastraw.roster.domain.RosterConflict;
import com.datastraw.roster.domain.RosterEntry;
import com.datastraw.roster.dto.BackupSuggestionDto;
import com.datastraw.roster.service.RosterContext.BrandProcessKey;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class BackupSuggestionService {
    private static final int MAX_SUGGESTIONS = 3;
    private static final Set<ConflictType> COVERAGE_TYPES = Set.of(
            ConflictType.NO_AVAILABLE_EMPLOYEE,
            ConflictType.INSUFFICIENT_COVERAGE,
            ConflictType.COVERAGE_GAP);

    public List<BackupSuggestionDto> suggest(RosterConflict conflict, RosterContext context,
                                             List<RosterEntry> entries) {
        if (conflict.getBrand() == null || conflict.getProcess() == null
                || !COVERAGE_TYPES.contains(conflict.getType())) {
            return List.of();
        }
        LocalDate date = conflict.getWorkDate();
        BrandProcessKey key = new BrandProcessKey(
                conflict.getBrand().getId(), conflict.getProcess().getId());
        Set<Long> bookedOnDate = new HashSet<>();
        Map<Long, Integer> monthAssignments = new HashMap<>();
        for (RosterEntry entry : entries) {
            Long employeeId = entry.getEmployee().getId();
            monthAssignments.merge(employeeId, 1, Integer::sum);
            if (entry.getWorkDate().equals(date)) {
                bookedOnDate.add(employeeId);
            }
        }

        return context.eligible(key).stream()
                .filter(employee -> context.employeeAvailable(employee, date))
                .filter(employee -> !bookedOnDate.contains(employee.getId()))
                .sorted(Comparator
                        .comparingInt((Employee employee) ->
                                monthAssignments.getOrDefault(employee.getId(), 0))
                        .thenComparing(Employee::getId))
                .limit(MAX_SUGGESTIONS)
                .map(employee -> new BackupSuggestionDto(
                        employee.getId(),
                        employee.getName(),
                        employee.getPod().getId(),
                        employee.getPod().getName(),
                        monthAssignments.getOrDefault(employee.getId(), 0)))
                .toList();
    }
}
