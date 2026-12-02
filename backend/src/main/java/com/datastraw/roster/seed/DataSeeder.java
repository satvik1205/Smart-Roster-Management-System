package com.datastraw.roster.seed;

import com.datastraw.roster.domain.*;
import com.datastraw.roster.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@Profile({"dev", "test"})
@RequiredArgsConstructor
@Slf4j
public class DataSeeder implements CommandLineRunner {
    private static final String[] EMPLOYEE_NAMES = {
            "Riya Nair", "Kabir Mehta", "Ananya Rao", "Dev Patel", "Meera Iyer",
            "Arjun Sinha", "Sara Khan", "Nikhil Verma", "Isha Kapoor", "Rohan Das",
            "Priya Menon", "Aditya Joshi", "Tara Shah", "Vikram Bose", "Neha Gupta",
            "Karan Malhotra", "Divya Pillai", "Sameer Kulkarni", "Aisha Sheikh", "Manav Reddy",
            "Pooja Desai", "Rahul Chatterjee", "Sneha Bhat", "Yash Chopra", "Lakshmi Narayan",
            "Omar Farooq", "Ritika Jain", "Sanjay Patil", "Maya Fernandes", "Harish Kumar"
    };

    private final AppUserRepository userRepository;
    private final PodRepository podRepository;
    private final EmployeeRepository employeeRepository;
    private final BrandRepository brandRepository;
    private final ProcessRepository processRepository;
    private final AssignmentRepository assignmentRepository;
    private final BrandOperatingRuleRepository operatingRuleRepository;
    private final EmployeeAvailabilityRepository availabilityRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final PublicHolidayRepository publicHolidayRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            log.info("Seed skipped: users already present");
            return;
        }

        AppUser admin = userRepository.save(new AppUser(
                "admin@datastraw.test", passwordEncoder.encode("Admin@123"), Role.ADMIN, true));

        List<AppUser> leads = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            leads.add(userRepository.save(new AppUser(
                    "lead" + i + "@datastraw.test",
                    passwordEncoder.encode("Lead@123"),
                    Role.POD_LEAD,
                    true)));
        }

        List<AppUser> employeeUsers = new ArrayList<>();
        for (int i = 1; i <= 30; i++) {
            employeeUsers.add(userRepository.save(new AppUser(
                    "emp" + i + "@datastraw.test",
                    passwordEncoder.encode("Emp@123"),
                    Role.EMPLOYEE,
                    true)));
        }

        String[] podNames = {"Alpha", "Beta", "Gamma", "Delta", "Epsilon"};
        List<Pod> pods = new ArrayList<>();
        for (int i = 0; i < podNames.length; i++) {
            pods.add(podRepository.save(new Pod(podNames[i], leads.get(i))));
        }

        List<Employee> employees = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            Employee employee = new Employee(employeeUsers.get(i), pods.get(i % 5),
                    EMPLOYEE_NAMES[i], true);
            employees.add(employeeRepository.save(employee));
        }

        Map<ProcessType, ProcessEntity> processes = new LinkedHashMap<>();
        for (ProcessType type : ProcessType.values()) {
            processes.put(type, processRepository.save(new ProcessEntity(type)));
        }

        List<Brand> brands = new ArrayList<>();
        for (String name : List.of("Aurora", "Nimbus", "Zenith", "Vertex", "Solstice", "Meridian",
                "Cobalt", "Quartz")) {
            brands.add(brandRepository.save(new Brand(name, true)));
        }
        Map<String, Brand> brandByName = new LinkedHashMap<>();
        brands.forEach(brand -> brandByName.put(brand.getName(), brand));

        addAssignment(employees.get(0), brandByName.get("Cobalt"), processes.get(ProcessType.CS));
        addAssignment(employees.get(0), brandByName.get("Cobalt"), processes.get(ProcessType.ACC));
        addAssignment(employees.get(1), brandByName.get("Cobalt"), processes.get(ProcessType.RETENTION));
        addAssignment(employees.get(1), brandByName.get("Cobalt"), processes.get(ProcessType.NDR));
        addAssignment(employees.get(1), brandByName.get("Cobalt"), processes.get(ProcessType.OPS));

        addAssignment(employees.get(2), brandByName.get("Quartz"), processes.get(ProcessType.CS));
        addAssignment(employees.get(3), brandByName.get("Quartz"), processes.get(ProcessType.ACC));
        addAssignment(employees.get(3), brandByName.get("Quartz"), processes.get(ProcessType.NDR));
        addAssignment(employees.get(4), brandByName.get("Quartz"), processes.get(ProcessType.CS));

        String[] singleResourceBrands = {"Aurora", "Nimbus", "Zenith", "Vertex", "Solstice", "Meridian"};
        for (int i = 0; i < singleResourceBrands.length; i++) {
            Employee employee = employees.get(5 + i);
            Brand brand = brandByName.get(singleResourceBrands[i]);
            for (ProcessEntity process : processes.values()) {
                addAssignment(employee, brand, process);
            }
        }

        for (int i = 0; i < employees.size(); i++) {
            EmployeeAvailability availability = new EmployeeAvailability(employees.get(i));
            DayOfWeek firstOff = DayOfWeek.of((i % 5) + 1);
            availability.getWeeklyOffDays().add(firstOff);
            availability.getWeeklyOffDays().add(DayOfWeek.SUNDAY);
            availabilityRepository.save(availability);
        }

        addOperatingRule(brandByName.get("Aurora"), CalendarType.DAYS_365, 1, Map.of());
        addOperatingRule(brandByName.get("Nimbus"), CalendarType.EXCEPT_HOLIDAYS, 1, Map.of());
        addOperatingRule(brandByName.get("Zenith"), CalendarType.SUN_HOLIDAY_OFF, 1, Map.of());
        addOperatingRule(brandByName.get("Vertex"), CalendarType.EXCEPT_HOLIDAYS, 1, Map.of());
        addOperatingRule(brandByName.get("Solstice"), CalendarType.DAYS_365, 1, Map.of());
        addOperatingRule(brandByName.get("Meridian"), CalendarType.SUN_HOLIDAY_OFF, 1, Map.of());
        addOperatingRule(brandByName.get("Cobalt"), CalendarType.EXCEPT_HOLIDAYS, 1,
                Map.of(ProcessType.CS, 2));
        addOperatingRule(brandByName.get("Quartz"), CalendarType.SUN_HOLIDAY_OFF, 1,
                Map.of(ProcessType.CS, 2));

        List.of(
                new PublicHoliday("New Year's Day", LocalDate.of(2026, 1, 1)),
                new PublicHoliday("Republic Day", LocalDate.of(2026, 1, 26)),
                new PublicHoliday("Independence Day", LocalDate.of(2026, 8, 15)),
                new PublicHoliday("Gandhi Jayanti", LocalDate.of(2026, 10, 2)),
                new PublicHoliday("Christmas Day", LocalDate.of(2026, 12, 25))
        ).forEach(publicHolidayRepository::save);

        LeaveRequest seedLeave = new LeaveRequest(employees.get(28), LeaveType.LEAVE,
                LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 16),
                "Family commitment", clock.instant());
        seedLeave.setStatus(LeaveStatus.APPROVED);
        seedLeave.setDecisionNote("Approved by pod lead");
        seedLeave.setDecidedAt(clock.instant());
        leaveRequestRepository.save(seedLeave);

        leaveRequestRepository.save(new LeaveRequest(employees.get(29), LeaveType.COMP_OFF,
                LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 10),
                "Comp-off for weekend coverage", clock.instant()));

        log.info("Seed complete: admin={}, podLeads={}, employees={}, pods={}, brands={}, processes={}, "
                        + "assignments={}, operatingRules={}, holidays={}, availability={}",
                admin.getEmail(), leads.size(), employees.size(), pods.size(), brands.size(),
                processes.size(), assignmentRepository.count(), operatingRuleRepository.count(),
                publicHolidayRepository.count(), availabilityRepository.count());
    }

    private void addOperatingRule(Brand brand, CalendarType calendarType, int defaultMinHeadcount,
                                  Map<ProcessType, Integer> overrides) {
        BrandOperatingRule rule = new BrandOperatingRule(brand, calendarType);
        List<BrandProcessRule> processRules = new ArrayList<>();
        for (ProcessEntity process : processRepository.findAll()) {
            processRules.add(new BrandProcessRule(process,
                    overrides.getOrDefault(process.getName(), defaultMinHeadcount)));
        }
        rule.replaceProcessRules(processRules);
        operatingRuleRepository.save(rule);
    }

    private void addAssignment(Employee employee, Brand brand, ProcessEntity process) {
        assignmentRepository.save(new Assignment(employee, brand, process));
    }
}
