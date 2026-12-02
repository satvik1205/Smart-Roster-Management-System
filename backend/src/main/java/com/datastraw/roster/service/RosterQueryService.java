package com.datastraw.roster.service;

import com.datastraw.roster.domain.Brand;
import com.datastraw.roster.domain.ConflictSeverity;
import com.datastraw.roster.domain.Employee;
import com.datastraw.roster.domain.LeaveRequest;
import com.datastraw.roster.domain.LeaveStatus;
import com.datastraw.roster.domain.Pod;
import com.datastraw.roster.domain.ProcessEntity;
import com.datastraw.roster.domain.Role;
import com.datastraw.roster.domain.RosterConflict;
import com.datastraw.roster.domain.RosterEntry;
import com.datastraw.roster.dto.EmployeeScheduleDayDto;
import com.datastraw.roster.dto.EmployeeScheduleDto;
import com.datastraw.roster.dto.RosterBrandViewDto;
import com.datastraw.roster.dto.RosterConflictDto;
import com.datastraw.roster.dto.RosterCoverageDto;
import com.datastraw.roster.dto.RosterEntryDto;
import com.datastraw.roster.dto.RosterMonthDto;
import com.datastraw.roster.dto.RosterPodMemberDto;
import com.datastraw.roster.dto.RosterPodViewDto;
import com.datastraw.roster.dto.RosterProcessViewDto;
import com.datastraw.roster.repository.BrandRepository;
import com.datastraw.roster.repository.EmployeeAvailabilityRepository;
import com.datastraw.roster.repository.EmployeeRepository;
import com.datastraw.roster.repository.LeaveRequestRepository;
import com.datastraw.roster.repository.PodRepository;
import com.datastraw.roster.repository.ProcessRepository;
import com.datastraw.roster.repository.RosterConflictRepository;
import com.datastraw.roster.repository.RosterEntryRepository;
import com.datastraw.roster.security.AccessGuard;
import com.datastraw.roster.security.AuthPrincipal;
import com.datastraw.roster.service.RosterContext.BrandProcessKey;
import com.datastraw.roster.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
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
public class RosterQueryService {
    private final RosterContextLoader contextLoader;
    private final RosterEntryRepository entryRepository;
    private final RosterConflictRepository conflictRepository;
    private final RosterValidationService validationService;
    private final BackupSuggestionService backupSuggestionService;
    private final AccessGuard accessGuard;
    private final PodRepository podRepository;
    private final BrandRepository brandRepository;
    private final ProcessRepository processRepository;
    private final EmployeeRepository employeeRepository;
    private final EmployeeAvailabilityRepository availabilityRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public RosterMonthDto month(int year, int month, AuthPrincipal current) {
        accessGuard.requireAuthenticated(current);
        YearMonth period = RosterPeriods.of(year, month);
        RosterContext context = contextLoader.load(period);
        List<RosterEntry> entries = entries(context);
        List<RosterConflict> conflicts = conflicts(context);

        boolean generated = !entries.isEmpty();
        boolean published = generated && entries.stream().allMatch(RosterEntry::isPublished);
        Instant generatedAt = entries.stream()
                .map(RosterEntry::getGeneratedAt)
                .max(Instant::compareTo)
                .orElse(null);
        Instant publishedAt = entries.stream()
                .filter(RosterEntry::isPublished)
                .map(RosterEntry::getPublishedAt)
                .filter(value -> value != null)
                .max(Instant::compareTo)
                .orElse(null);

        return new RosterMonthDto(
                year,
                month,
                generated,
                published,
                generatedAt,
                publishedAt,
                conflicts.size(),
                highConflictCount(conflicts),
                entryDtos(entries),
                coverage(context, entries, conflicts));
    }

    @Transactional(readOnly = true)
    public List<RosterConflictDto> conflicts(int year, int month, AuthPrincipal current) {
        accessGuard.requireAuthenticated(current);
        YearMonth period = RosterPeriods.of(year, month);
        RosterContext context = contextLoader.load(period);
        List<RosterEntry> entries = entries(context);
        return toDtos(validationService.sorted(conflicts(context)), context, entries);
    }

    @Transactional(readOnly = true)
    public RosterPodViewDto podView(int year, int month, Long podId, AuthPrincipal current) {
        accessGuard.requireAuthenticated(current);
        YearMonth period = RosterPeriods.of(year, month);
        Pod pod = podRepository.findById(podId)
                .orElseThrow(() -> ApiException.notFound("Pod not found"));
        Employee viewer = current.getRole() == Role.EMPLOYEE
                ? employeeRepository.findByUserId(current.getId()).orElse(null)
                : null;
        accessGuard.requirePodRead(current, pod, viewer);

        RosterContext context = contextLoader.load(period);
        List<RosterEntry> entries = entries(context);
        List<RosterEntry> podEntries = entries.stream()
                .filter(entry -> entry.getEmployee().getPod().getId().equals(pod.getId()))
                .toList();
        List<Employee> podEmployees = employeeRepository.findAllByPodIdOrderByNameAsc(pod.getId());
        Set<Long> memberIds = new HashSet<>();
        podEmployees.forEach(employee -> memberIds.add(employee.getId()));

        Set<BrandProcessKey> podSlots = new HashSet<>();
        for (RosterEntry entry : podEntries) {
            podSlots.add(new BrandProcessKey(entry.getBrand().getId(), entry.getProcess().getId()));
        }
        List<RosterConflict> podConflicts = conflicts(context).stream()
                .filter(conflict -> {
                    if (conflict.getEmployee() != null
                            && memberIds.contains(conflict.getEmployee().getId())) {
                        return true;
                    }
                    return conflict.getBrand() != null && conflict.getProcess() != null
                            && podSlots.contains(new BrandProcessKey(
                                    conflict.getBrand().getId(), conflict.getProcess().getId()));
                })
                .toList();

        List<RosterPodMemberDto> members = podEmployees.stream()
                .map(employee -> new RosterPodMemberDto(
                        employee.getId(),
                        employee.getName(),
                        employee.getUser().getEmail(),
                        employee.isActive()))
                .toList();
        List<RosterConflictDto> conflictDtos = toDtos(
                validationService.sorted(podConflicts), context, entries);

        return new RosterPodViewDto(
                pod.getId(),
                pod.getName(),
                pod.getPodLead().getId(),
                pod.getPodLead().getEmail(),
                year,
                month,
                !entries.isEmpty(),
                !entries.isEmpty() && entries.stream().allMatch(RosterEntry::isPublished),
                members,
                entryDtos(podEntries),
                conflictDtos,
                conflictDtos.size(),
                highConflictDtoCount(conflictDtos));
    }

    @Transactional(readOnly = true)
    public RosterBrandViewDto brandView(int year, int month, Long brandId,
                                        AuthPrincipal current) {
        accessGuard.requireAuthenticated(current);
        YearMonth period = RosterPeriods.of(year, month);
        Brand brand = brandRepository.findById(brandId)
                .orElseThrow(() -> ApiException.notFound("Brand not found"));
        RosterContext context = contextLoader.load(period);
        List<RosterEntry> entries = entries(context);
        List<RosterConflict> conflicts = conflicts(context);
        List<RosterEntry> brandEntries = entries.stream()
                .filter(entry -> entry.getBrand().getId().equals(brand.getId()))
                .toList();
        List<RosterConflict> brandConflicts = conflicts.stream()
                .filter(conflict -> conflict.getBrand() != null
                        && conflict.getBrand().getId().equals(brand.getId()))
                .toList();
        List<RosterCoverageDto> coverage = coverage(context, entries, conflicts).stream()
                .filter(row -> row.brandId().equals(brand.getId()))
                .toList();
        List<RosterConflictDto> conflictDtos = toDtos(
                validationService.sorted(brandConflicts), context, entries);

        return new RosterBrandViewDto(
                brand.getId(),
                brand.getName(),
                context.calendarType(brand),
                year,
                month,
                !entries.isEmpty(),
                !entries.isEmpty() && entries.stream().allMatch(RosterEntry::isPublished),
                entryDtos(brandEntries),
                coverage,
                conflictDtos,
                conflictDtos.size(),
                highConflictDtoCount(conflictDtos));
    }

    @Transactional(readOnly = true)
    public RosterProcessViewDto processView(int year, int month, Long processId,
                                            AuthPrincipal current) {
        accessGuard.requireAuthenticated(current);
        YearMonth period = RosterPeriods.of(year, month);
        ProcessEntity process = processRepository.findById(processId)
                .orElseThrow(() -> ApiException.notFound("Process not found"));
        RosterContext context = contextLoader.load(period);
        List<RosterEntry> entries = entries(context);
        List<RosterConflict> conflicts = conflicts(context);
        List<RosterEntry> processEntries = entries.stream()
                .filter(entry -> entry.getProcess().getId().equals(process.getId()))
                .toList();
        List<RosterConflict> processConflicts = conflicts.stream()
                .filter(conflict -> conflict.getProcess() != null
                        && conflict.getProcess().getId().equals(process.getId()))
                .toList();
        List<RosterCoverageDto> coverage = coverage(context, entries, conflicts).stream()
                .filter(row -> row.processId().equals(process.getId()))
                .toList();
        List<RosterConflictDto> conflictDtos = toDtos(
                validationService.sorted(processConflicts), context, entries);

        return new RosterProcessViewDto(
                process.getId(),
                process.getName().name(),
                year,
                month,
                !entries.isEmpty(),
                !entries.isEmpty() && entries.stream().allMatch(RosterEntry::isPublished),
                entryDtos(processEntries),
                coverage,
                conflictDtos,
                conflictDtos.size(),
                highConflictDtoCount(conflictDtos));
    }

    @Transactional(readOnly = true)
    public EmployeeScheduleDto employeeSchedule(Long employeeId, LocalDate start,
                                                AuthPrincipal current) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> ApiException.notFound("Employee not found"));
        accessGuard.requireEmployeeRead(current, employee);

        LocalDate from = start == null ? LocalDate.now(clock) : start;
        LocalDate until = from.plusDays(6);
        List<RosterEntry> entries = entryRepository
                .findAllByEmployeeIdAndWorkDateBetween(employeeId, from, until).stream()
                .sorted(Comparator
                        .comparing(RosterEntry::getWorkDate)
                        .thenComparing(entry -> entry.getBrand().getName())
                        .thenComparing(entry -> entry.getProcess().getName().name()))
                .toList();
        Set<DayOfWeek> weeklyOff = availabilityRepository.findByEmployeeId(employeeId)
                .map(row -> Set.copyOf(row.getWeeklyOffDays()))
                .orElseGet(Set::of);
        List<LeaveRequest> approvedLeave = leaveRequestRepository
                .findAllOverlappingForEmployee(employeeId, LeaveStatus.APPROVED, from, until);

        List<EmployeeScheduleDayDto> days = new ArrayList<>();
        for (LocalDate date = from; !date.isAfter(until); date = date.plusDays(1)) {
            LocalDate day = date;
            List<RosterEntry> dayEntries = entries.stream()
                    .filter(entry -> entry.getWorkDate().equals(day))
                    .toList();
            boolean onLeave = approvedLeave.stream()
                    .anyMatch(leave -> !day.isBefore(leave.getStartDate())
                            && !day.isAfter(leave.getEndDate()));
            days.add(new EmployeeScheduleDayDto(
                    day,
                    day.getDayOfWeek(),
                    weeklyOff.contains(day.getDayOfWeek()),
                    onLeave,
                    !dayEntries.isEmpty(),
                    dayEntries.stream().map(RosterEntryDto::from).toList()));
        }

        return new EmployeeScheduleDto(
                employee.getId(),
                employee.getName(),
                employee.getPod().getId(),
                employee.getPod().getName(),
                from,
                until,
                days);
    }

    public List<RosterConflictDto> toDtos(List<RosterConflict> conflicts, RosterContext context,
                                          List<RosterEntry> entries) {
        List<RosterConflictDto> result = new ArrayList<>();
        for (RosterConflict conflict : conflicts) {
            result.add(RosterConflictDto.from(conflict,
                    backupSuggestionService.suggest(conflict, context, entries)));
        }
        return result;
    }

    private List<RosterEntry> entries(RosterContext context) {
        return entryRepository.findAllByWorkDateBetween(
                context.startDate(), context.endDate());
    }

    private List<RosterConflict> conflicts(RosterContext context) {
        return conflictRepository.findAllByWorkDateBetween(
                context.startDate(), context.endDate());
    }

    private List<RosterEntryDto> entryDtos(List<RosterEntry> entries) {
        return entries.stream()
                .sorted(Comparator
                        .comparing(RosterEntry::getWorkDate)
                        .thenComparing(entry -> entry.getBrand().getName())
                        .thenComparing(entry -> entry.getProcess().getName().name())
                        .thenComparing(entry -> entry.getEmployee().getName()))
                .map(RosterEntryDto::from)
                .toList();
    }

    private int highConflictCount(List<RosterConflict> conflicts) {
        return (int) conflicts.stream()
                .filter(conflict -> conflict.getSeverity() == ConflictSeverity.HIGH)
                .count();
    }

    private int highConflictDtoCount(List<RosterConflictDto> conflicts) {
        return (int) conflicts.stream()
                .filter(conflict -> conflict.severity() == ConflictSeverity.HIGH)
                .count();
    }

    private List<RosterCoverageDto> coverage(RosterContext context, List<RosterEntry> entries,
                                             List<RosterConflict> conflicts) {
        Map<BrandProcessKey, Integer> scheduledBySlot = new HashMap<>();
        for (RosterEntry entry : entries) {
            BrandProcessKey key = new BrandProcessKey(
                    entry.getBrand().getId(), entry.getProcess().getId());
            scheduledBySlot.merge(key, 1, Integer::sum);
        }
        Map<BrandProcessKey, Integer> conflictsBySlot = new HashMap<>();
        Map<BrandProcessKey, Integer> highConflictsBySlot = new HashMap<>();
        for (RosterConflict conflict : conflicts) {
            if (conflict.getBrand() == null || conflict.getProcess() == null) {
                continue;
            }
            BrandProcessKey key = new BrandProcessKey(
                    conflict.getBrand().getId(), conflict.getProcess().getId());
            conflictsBySlot.merge(key, 1, Integer::sum);
            if (conflict.getSeverity() == ConflictSeverity.HIGH) {
                highConflictsBySlot.merge(key, 1, Integer::sum);
            }
        }

        Map<Long, Integer> openDaysByBrand = new HashMap<>();
        List<RosterCoverageDto> coverage = new ArrayList<>();
        for (Brand brand : context.brands()) {
            if (!brand.isActive()) {
                continue;
            }
            int openDays = openDaysByBrand.computeIfAbsent(brand.getId(),
                    ignored -> context.openDays(brand));
            for (ProcessEntity process : context.processes()) {
                BrandProcessKey key = new BrandProcessKey(brand.getId(), process.getId());
                int minHeadcount = context.required(key);
                int requiredSlots = minHeadcount * openDays;
                int scheduledSlots = scheduledBySlot.getOrDefault(key, 0);
                if (requiredSlots == 0 && scheduledSlots == 0) {
                    continue;
                }
                double coveragePercent = requiredSlots == 0
                        ? 100.0
                        : Math.round(Math.min(100.0,
                                scheduledSlots * 100.0 / requiredSlots) * 10.0) / 10.0;
                coverage.add(new RosterCoverageDto(
                        brand.getId(),
                        brand.getName(),
                        process.getId(),
                        process.getName().name(),
                        context.calendarType(brand),
                        minHeadcount,
                        openDays,
                        requiredSlots,
                        scheduledSlots,
                        coveragePercent,
                        conflictsBySlot.getOrDefault(key, 0),
                        highConflictsBySlot.getOrDefault(key, 0)));
            }
        }
        coverage.sort(Comparator
                .comparing(RosterCoverageDto::brandName)
                .thenComparing(RosterCoverageDto::processName));
        return coverage;
    }
}
