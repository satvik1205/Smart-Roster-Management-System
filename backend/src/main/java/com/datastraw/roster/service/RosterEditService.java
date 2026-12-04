package com.datastraw.roster.service;

import com.datastraw.roster.domain.Brand;
import com.datastraw.roster.domain.ConflictSeverity;
import com.datastraw.roster.domain.Employee;
import com.datastraw.roster.domain.ProcessEntity;
import com.datastraw.roster.domain.RosterConflict;
import com.datastraw.roster.domain.RosterEditLog;
import com.datastraw.roster.domain.RosterEntry;
import com.datastraw.roster.dto.RosterConflictDto;
import com.datastraw.roster.dto.RosterEditResultDto;
import com.datastraw.roster.dto.RosterEntryDto;
import com.datastraw.roster.dto.RosterEntryUpdateRequest;
import com.datastraw.roster.repository.AssignmentRepository;
import com.datastraw.roster.repository.BrandRepository;
import com.datastraw.roster.repository.EmployeeRepository;
import com.datastraw.roster.repository.ProcessRepository;
import com.datastraw.roster.repository.RosterConflictRepository;
import com.datastraw.roster.repository.RosterEditLogRepository;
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

/**
 * Manual roster edits are an administrative action in every roster state,
 * including published months. Every accepted edit records the mandatory
 * override reason on the entry and in the immutable edit log.
 */
@Service
@RequiredArgsConstructor
public class RosterEditService {
    private final RosterEntryRepository entryRepository;
    private final EmployeeRepository employeeRepository;
    private final BrandRepository brandRepository;
    private final ProcessRepository processRepository;
    private final AssignmentRepository assignmentRepository;
    private final RosterConflictRepository conflictRepository;
    private final RosterEditLogRepository editLogRepository;
    private final RosterContextLoader contextLoader;
    private final RosterValidationService validationService;
    private final RosterQueryService queryService;
    private final AccessGuard accessGuard;
    private final Clock clock;

    @Transactional
    public RosterEditResultDto updateEntry(Long entryId, RosterEntryUpdateRequest request,
                                           AuthPrincipal current) {
        accessGuard.requireAdmin(current);
        RosterEntry entry = entryRepository.findById(entryId)
                .orElseThrow(() -> ApiException.notFound("Roster entry not found"));

        Employee previousEmployee = entry.getEmployee();
        Employee employee = employeeRepository.findById(request.employeeId())
                .orElseThrow(() -> ApiException.notFound("Employee not found"));
        if (!employee.isActive()) {
            throw ApiException.badRequest("EMPLOYEE_NOT_ELIGIBLE",
                    "The selected employee is inactive");
        }

        Brand brand = entry.getBrand();
        ProcessEntity process = entry.getProcess();
        boolean hasBrand = request.brandId() != null;
        boolean hasProcess = request.processId() != null;
        if (hasBrand != hasProcess) {
            throw ApiException.badRequest("INVALID_TARGET_SLOT",
                    "Brand and process must be supplied together when moving an entry");
        }
        if (hasBrand) {
            brand = brandRepository.findById(request.brandId())
                    .orElseThrow(() -> ApiException.notFound("Brand not found"));
            process = processRepository.findById(request.processId())
                    .orElseThrow(() -> ApiException.notFound("Process not found"));
            if (!brand.isActive()) {
                throw ApiException.badRequest("INVALID_TARGET_SLOT",
                        "The selected brand is inactive");
            }
        }

        if (!assignmentRepository.existsByEmployeeIdAndBrandIdAndProcessId(
                employee.getId(), brand.getId(), process.getId())) {
            throw ApiException.badRequest("EMPLOYEE_NOT_ELIGIBLE",
                    "The selected employee is not assigned to this brand and process");
        }
        String overrideReason = request.overrideReason() == null
                ? "" : request.overrideReason().trim();
        List<RosterEntry> conflictingEntries = entryRepository
                .findAllByEmployeeIdAndWorkDateAndIdNot(
                        employee.getId(), entry.getWorkDate(), entry.getId());
        if (!conflictingEntries.isEmpty() && overrideReason.isEmpty()) {
            throw ApiException.conflict("ROSTER_DOUBLE_BOOKED",
                    "The selected employee is already booked on this date");
        }
        if (overrideReason.isEmpty()) {
            throw ApiException.badRequest("VALIDATION_ERROR",
                    "An override reason is required for manual roster edits");
        }

        // An explicit override is authoritative: keep the edited slot and remove
        // the employee's other assignment on that date so they are booked once.
        entryRepository.deleteAll(conflictingEntries);

        YearMonth period = YearMonth.from(entry.getWorkDate());
        RosterContext context = contextLoader.load(period);
        Instant now = clock.instant();
        entry.setEmployee(employee);
        entry.setBrand(brand);
        entry.setProcess(process);
        entry.setOverrideReason(overrideReason);
        entry.setLastEditedAt(now);
        entry.setLastEditedBy(current.getEmail());
        entryRepository.save(entry);
        editLogRepository.save(new RosterEditLog(
                entry.getId(),
                entry.getWorkDate(),
                previousEmployee,
                employee,
                brand,
                process,
                overrideReason,
                current.getId(),
                current.getEmail(),
                now));

        validationService.recompute(period);
        List<RosterEntry> monthEntries = entryRepository.findAllByWorkDateBetween(
                period.atDay(1), period.atEndOfMonth());
        List<RosterConflict> persistedConflicts = conflictRepository.findAllByWorkDateBetween(
                period.atDay(1), period.atEndOfMonth());
        List<RosterConflictDto> conflicts = queryService.toDtos(
                validationService.sorted(persistedConflicts), context, monthEntries);

        return new RosterEditResultDto(
                RosterEntryDto.from(entry),
                conflicts,
                conflicts.size(),
                (int) conflicts.stream()
                        .filter(conflict -> conflict.severity() == ConflictSeverity.HIGH)
                        .count());
    }
}
