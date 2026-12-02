package com.datastraw.roster.service;

import com.datastraw.roster.domain.Assignment;
import com.datastraw.roster.domain.Brand;
import com.datastraw.roster.domain.BrandOperatingRule;
import com.datastraw.roster.domain.BrandProcessRule;
import com.datastraw.roster.domain.CalendarType;
import com.datastraw.roster.domain.Employee;
import com.datastraw.roster.domain.EmployeeAvailability;
import com.datastraw.roster.domain.LeaveRequest;
import com.datastraw.roster.domain.ProcessEntity;
import com.datastraw.roster.domain.PublicHoliday;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Month-scoped, read-only view of everything the roster engine needs.
 * Arrays are loaded eagerly inside a transaction so callers can reason about
 * coverage without tripping over lazy associations.
 */
public class RosterContext {

    public record BrandProcessKey(Long brandId, Long processId) {
    }

    private final YearMonth month;
    private final List<LocalDate> dates;
    private final List<Employee> employees;
    private final List<Brand> brands;
    private final List<ProcessEntity> processes;
    private final Map<Long, Employee> employeeById;
    private final Map<Long, Brand> brandById;
    private final Map<Long, ProcessEntity> processById;
    private final Map<Long, BrandOperatingRule> ruleByBrandId;
    private final Map<Long, Set<DayOfWeek>> weeklyOffByEmployeeId;
    private final Map<Long, Set<LocalDate>> leaveByEmployeeId;
    private final Set<LocalDate> holidays;
    private final Map<BrandProcessKey, List<Employee>> eligibleByBrandProcess;
    private final Map<BrandProcessKey, Integer> requiredByBrandProcess;

    public RosterContext(YearMonth month,
                         List<Employee> employees,
                         List<Brand> brands,
                         List<ProcessEntity> processes,
                         List<Assignment> assignments,
                         List<BrandOperatingRule> operatingRules,
                         List<EmployeeAvailability> availability,
                         List<LeaveRequest> approvedLeave,
                         List<PublicHoliday> publicHolidays) {
        this.month = month;
        this.dates = new ArrayList<>();
        for (LocalDate date = month.atDay(1); !date.isAfter(month.atEndOfMonth());
             date = date.plusDays(1)) {
            dates.add(date);
        }
        this.employees = employees.stream()
                .filter(Employee::isActive)
                .sorted((left, right) -> left.getId().compareTo(right.getId()))
                .toList();
        this.brands = brands.stream()
                .sorted((left, right) -> left.getId().compareTo(right.getId()))
                .toList();
        this.processes = processes.stream()
                .sorted((left, right) -> left.getId().compareTo(right.getId()))
                .toList();

        this.employeeById = new HashMap<>();
        this.employees.forEach(employee -> employeeById.put(employee.getId(), employee));
        this.brandById = new HashMap<>();
        this.brands.forEach(brand -> brandById.put(brand.getId(), brand));
        this.processById = new HashMap<>();
        this.processes.forEach(process -> processById.put(process.getId(), process));

        this.ruleByBrandId = new HashMap<>();
        for (BrandOperatingRule rule : operatingRules) {
            ruleByBrandId.put(rule.getBrand().getId(), rule);
        }

        this.weeklyOffByEmployeeId = new HashMap<>();
        for (EmployeeAvailability row : availability) {
            weeklyOffByEmployeeId.put(row.getEmployee().getId(),
                    Set.copyOf(row.getWeeklyOffDays()));
        }

        this.holidays = new HashSet<>();
        for (PublicHoliday holiday : publicHolidays) {
            holidays.add(holiday.getDate());
        }

        this.leaveByEmployeeId = new HashMap<>();
        for (LeaveRequest leave : approvedLeave) {
            LocalDate from = leave.getStartDate().isBefore(month.atDay(1))
                    ? month.atDay(1) : leave.getStartDate();
            LocalDate until = leave.getEndDate().isAfter(month.atEndOfMonth())
                    ? month.atEndOfMonth() : leave.getEndDate();
            for (LocalDate date = from; !date.isAfter(until); date = date.plusDays(1)) {
                leaveByEmployeeId.computeIfAbsent(leave.getEmployee().getId(), ignored -> new HashSet<>())
                        .add(date);
            }
        }

        Map<BrandProcessKey, List<Employee>> eligible = new HashMap<>();
        for (Assignment assignment : assignments) {
            Employee employee = assignment.getEmployee();
            if (!employee.isActive()) {
                continue;
            }
            BrandProcessKey key = new BrandProcessKey(
                    assignment.getBrand().getId(), assignment.getProcess().getId());
            eligible.computeIfAbsent(key, ignored -> new ArrayList<>()).add(employee);
        }
        eligible.replaceAll((key, list) -> list.stream()
                .sorted((left, right) -> left.getId().compareTo(right.getId()))
                .toList());
        this.eligibleByBrandProcess = eligible;

        this.requiredByBrandProcess = new HashMap<>();
        for (Brand brand : brands) {
            BrandOperatingRule rule = ruleByBrandId.get(brand.getId());
            Map<Long, Integer> configured = new HashMap<>();
            if (rule != null) {
                for (BrandProcessRule processRule : rule.getProcessRules()) {
                    configured.put(processRule.getProcess().getId(), processRule.getMinHeadcount());
                }
            }
            for (ProcessEntity process : processes) {
                requiredByBrandProcess.put(new BrandProcessKey(brand.getId(), process.getId()),
                        configured.getOrDefault(process.getId(), 0));
            }
        }
    }

    public YearMonth month() {
        return month;
    }

    public LocalDate startDate() {
        return month.atDay(1);
    }

    public LocalDate endDate() {
        return month.atEndOfMonth();
    }

    public List<LocalDate> dates() {
        return Collections.unmodifiableList(dates);
    }

    public List<Employee> employees() {
        return employees;
    }

    public List<Brand> brands() {
        return brands;
    }

    public List<ProcessEntity> processes() {
        return processes;
    }

    public Employee employee(Long employeeId) {
        return employeeById.get(employeeId);
    }

    public Brand brand(Long brandId) {
        return brandById.get(brandId);
    }

    public ProcessEntity process(Long processId) {
        return processById.get(processId);
    }

    public List<Employee> eligible(BrandProcessKey key) {
        return eligibleByBrandProcess.getOrDefault(key, List.of());
    }

    public boolean isEligible(BrandProcessKey key, Long employeeId) {
        return eligible(key).stream().anyMatch(employee -> employee.getId().equals(employeeId));
    }

    public int required(BrandProcessKey key) {
        return requiredByBrandProcess.getOrDefault(key, 0);
    }

    public CalendarType calendarType(Brand brand) {
        BrandOperatingRule rule = ruleByBrandId.get(brand.getId());
        return rule == null ? CalendarType.DAYS_365 : rule.getCalendarType();
    }

    public boolean brandOpen(Brand brand, LocalDate date) {
        return switch (calendarType(brand)) {
            case DAYS_365 -> true;
            case EXCEPT_HOLIDAYS -> !holidays.contains(date);
            case SUN_HOLIDAY_OFF -> date.getDayOfWeek() != DayOfWeek.SUNDAY
                    && !holidays.contains(date);
        };
    }

    public int openDays(Brand brand) {
        int open = 0;
        for (LocalDate date : dates) {
            if (brandOpen(brand, date)) {
                open++;
            }
        }
        return open;
    }

    public boolean employeeAvailable(Employee employee, LocalDate date) {
        if (weeklyOffByEmployeeId.getOrDefault(employee.getId(), Set.of())
                .contains(date.getDayOfWeek())) {
            return false;
        }
        return !leaveByEmployeeId.getOrDefault(employee.getId(), Set.of()).contains(date);
    }

    public boolean onApprovedLeave(Long employeeId, LocalDate date) {
        return leaveByEmployeeId.getOrDefault(employeeId, Set.of()).contains(date);
    }

    public boolean onWeeklyOff(Long employeeId, LocalDate date) {
        return weeklyOffByEmployeeId.getOrDefault(employeeId, Set.of())
                .contains(date.getDayOfWeek());
    }
}
