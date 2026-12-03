package com.datastraw.roster;

import com.datastraw.roster.domain.AppUser;
import com.datastraw.roster.domain.Assignment;
import com.datastraw.roster.domain.Brand;
import com.datastraw.roster.domain.BrandOperatingRule;
import com.datastraw.roster.domain.BrandProcessRule;
import com.datastraw.roster.domain.CalendarType;
import com.datastraw.roster.domain.Employee;
import com.datastraw.roster.domain.LeaveRequest;
import com.datastraw.roster.domain.LeaveStatus;
import com.datastraw.roster.domain.LeaveType;
import com.datastraw.roster.domain.Pod;
import com.datastraw.roster.domain.ProcessEntity;
import com.datastraw.roster.domain.ProcessType;
import com.datastraw.roster.domain.Role;
import com.datastraw.roster.domain.RosterEntry;
import com.datastraw.roster.repository.AssignmentRepository;
import com.datastraw.roster.repository.BrandOperatingRuleRepository;
import com.datastraw.roster.repository.BrandRepository;
import com.datastraw.roster.repository.LeaveRequestRepository;
import com.datastraw.roster.repository.PodRepository;
import com.datastraw.roster.repository.ProcessRepository;
import com.datastraw.roster.repository.RosterEntryRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.hamcrest.Matchers.greaterThan;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RosterIT extends BaseIntegrationTest {
    private static final int YEAR = 2027;
    private static final int MONTH = 3;

    @Autowired
    private BrandRepository brandRepository;

    @Autowired
    private ProcessRepository processRepository;

    @Autowired
    private AssignmentRepository assignmentRepository;

    @Autowired
    private BrandOperatingRuleRepository operatingRuleRepository;

    @Autowired
    private LeaveRequestRepository leaveRequestRepository;

    @Autowired
    private RosterEntryRepository rosterEntryRepository;

    @Autowired
    private PodRepository podRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void singleResourceOnLeaveProducesNoAvailableEmployeeHighConflict() throws Exception {
        Brand brand = newBrand("Phase3 Solo");
        Employee employee = newEmployee("p3solo", "Phase 3 Solo");
        assign(employee, brand, ProcessType.CS);
        configure(brand, CalendarType.DAYS_365, Map.of(ProcessType.CS, 1));
        approveLeave(employee, "2027-03-02", "2027-03-02");

        JsonNode month = generate();

        assertTrue(entriesFor(month, "Phase3 Solo").stream()
                .noneMatch(entry -> entry.get("workDate").asText().equals("2027-03-02")));
        List<JsonNode> conflicts = conflictsFor(conflicts(), "Phase3 Solo", "2027-03-02");
        assertEquals(1, conflicts.size());
        assertEquals("NO_AVAILABLE_EMPLOYEE", conflicts.get(0).get("type").asText());
        assertEquals("HIGH", conflicts.get(0).get("severity").asText());
    }

    @Test
    void oneLeaveWithEnoughBackupsProducesNoConflict() throws Exception {
        Brand brand = newBrand("Phase3 Multi A");
        Employee first = newEmployee("p3ma1", "Phase 3 Multi A One");
        Employee second = newEmployee("p3ma2", "Phase 3 Multi A Two");
        Employee third = newEmployee("p3ma3", "Phase 3 Multi A Three");
        assign(first, brand, ProcessType.CS);
        assign(second, brand, ProcessType.CS);
        assign(third, brand, ProcessType.CS);
        configure(brand, CalendarType.DAYS_365, Map.of(ProcessType.CS, 2));
        approveLeave(first, "2027-03-04", "2027-03-04");

        JsonNode month = generate();

        List<JsonNode> dateEntries = entriesFor(month, "Phase3 Multi A").stream()
                .filter(entry -> entry.get("workDate").asText().equals("2027-03-04"))
                .toList();
        assertEquals(2, dateEntries.size());
        assertTrue(conflictsFor(conflicts(), "Phase3 Multi A", "2027-03-04").isEmpty());
    }

    @Test
    void twoLeavesBelowMinimumProduceInsufficientCoverageHighConflict() throws Exception {
        Brand brand = newBrand("Phase3 Multi B");
        Employee first = newEmployee("p3mb1", "Phase 3 Multi B One");
        Employee second = newEmployee("p3mb2", "Phase 3 Multi B Two");
        Employee third = newEmployee("p3mb3", "Phase 3 Multi B Three");
        assign(first, brand, ProcessType.CS);
        assign(second, brand, ProcessType.CS);
        assign(third, brand, ProcessType.CS);
        configure(brand, CalendarType.DAYS_365, Map.of(ProcessType.CS, 2));
        approveLeave(first, "2027-03-05", "2027-03-05");
        approveLeave(second, "2027-03-05", "2027-03-05");

        JsonNode month = generate();

        List<JsonNode> dateEntries = entriesFor(month, "Phase3 Multi B").stream()
                .filter(entry -> entry.get("workDate").asText().equals("2027-03-05"))
                .toList();
        assertEquals(1, dateEntries.size());
        List<JsonNode> conflicts = conflictsFor(conflicts(), "Phase3 Multi B", "2027-03-05");
        assertEquals(1, conflicts.size());
        assertEquals("INSUFFICIENT_COVERAGE", conflicts.get(0).get("type").asText());
        assertEquals("HIGH", conflicts.get(0).get("severity").asText());
    }

    @Test
    void zeroAvailableOnMultiResourceProducesInsufficientCoverage() throws Exception {
        Brand brand = newBrand("Phase3 Multi C");
        Employee first = newEmployee("p3mc1", "Phase 3 Multi C One");
        Employee second = newEmployee("p3mc2", "Phase 3 Multi C Two");
        assign(first, brand, ProcessType.CS);
        assign(second, brand, ProcessType.CS);
        configure(brand, CalendarType.DAYS_365, Map.of(ProcessType.CS, 2));
        approveLeave(first, "2027-03-06", "2027-03-06");
        approveLeave(second, "2027-03-06", "2027-03-06");

        generate();

        List<JsonNode> conflicts = conflictsFor(conflicts(), "Phase3 Multi C", "2027-03-06");
        assertEquals(1, conflicts.size());
        assertEquals("INSUFFICIENT_COVERAGE", conflicts.get(0).get("type").asText());
        assertEquals("HIGH", conflicts.get(0).get("severity").asText());
    }

    @Test
    void days365BrandSchedulesSundays() throws Exception {
        Brand brand = newBrand("Phase3 Sundays");
        Employee employee = newEmployee("p3sunday", "Phase 3 Sunday");
        assign(employee, brand, ProcessType.CS);
        configure(brand, CalendarType.DAYS_365, Map.of(ProcessType.CS, 1));

        JsonNode month = generate();

        List<JsonNode> entries = entriesFor(month, "Phase3 Sundays");
        assertEquals(31, entries.size());
        assertTrue(entries.stream()
                .anyMatch(entry -> entry.get("workDate").asText().equals("2027-03-07")));
    }

    @Test
    void sunHolidayOffBrandNeverSchedulesSundays() throws Exception {
        Brand brand = newBrand("Phase3 No Sundays");
        Employee employee = newEmployee("p3nosunday", "Phase 3 No Sunday");
        assign(employee, brand, ProcessType.CS);
        configure(brand, CalendarType.SUN_HOLIDAY_OFF, Map.of(ProcessType.CS, 1));

        JsonNode month = generate();

        List<JsonNode> entries = entriesFor(month, "Phase3 No Sundays");
        assertEquals(27, entries.size());
        assertTrue(entries.stream().noneMatch(entry -> {
            LocalDate date = LocalDate.parse(entry.get("workDate").asText());
            return date.getDayOfWeek().getValue() == 7;
        }));
    }

    @Test
    void generationNeverDoubleBooksAnEmployee() throws Exception {
        JsonNode month = generate();
        Set<String> bookings = new HashSet<>();
        int count = 0;
        for (JsonNode entry : array(month.get("entries"))) {
            String key = entry.get("employeeId").asText() + "|" + entry.get("workDate").asText();
            assertTrue(bookings.add(key), "Employee double-booked on " + key);
            count++;
        }
        assertTrue(count > 0);
    }

    @Test
    void generationBalancesAssignmentsAcrossAvailableEmployees() throws Exception {
        Brand brand = newBrand("Phase3 Fair");
        Employee first = newEmployee("p3fair1", "Phase 3 Fair One");
        Employee second = newEmployee("p3fair2", "Phase 3 Fair Two");
        Employee third = newEmployee("p3fair3", "Phase 3 Fair Three");
        assign(first, brand, ProcessType.CS);
        assign(second, brand, ProcessType.CS);
        assign(third, brand, ProcessType.CS);
        configure(brand, CalendarType.DAYS_365, Map.of(ProcessType.CS, 1));

        JsonNode month = generate();

        Map<Long, Integer> counts = new HashMap<>();
        int total = 0;
        for (JsonNode entry : entriesFor(month, "Phase3 Fair")) {
            counts.merge(entry.get("employeeId").asLong(), 1, Integer::sum);
            total++;
        }
        assertEquals(31, total);
        int min = counts.values().stream().mapToInt(Integer::intValue).min().orElseThrow();
        int max = counts.values().stream().mapToInt(Integer::intValue).max().orElseThrow();
        assertTrue(max - min <= 1, "Assignments are not balanced: " + counts);
    }

    @Test
    void publishBlocksHighConflictsUnlessAdminOverrides() throws Exception {
        String admin = login("admin@datastraw.test", "Admin@123");

        mockMvc.perform(post("/api/v1/rosters/2027/4/publish")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("override", false))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ROSTER_NOT_GENERATED"));

        generate();

        mockMvc.perform(post("/api/v1/rosters/2027/3/publish")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("override", false))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PUBLISH_BLOCKED"));

        mockMvc.perform(post("/api/v1/rosters/2027/3/publish")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("override", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published").value(true))
                .andExpect(jsonPath("$.overridden").value(true))
                .andExpect(jsonPath("$.highConflictCount", greaterThan(0)));

        mockMvc.perform(get("/api/v1/rosters/2027/3")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published").value(true));
    }

    @Test
    void revalidateDetectsOverlapAndPreferenceViolations() throws Exception {
        Brand brand = newBrand("Phase3 Revalidate");
        Employee employee = newEmployee("p3revalidate", "Phase 3 Revalidate");
        assign(employee, brand, ProcessType.CS);
        configure(brand, CalendarType.DAYS_365, Map.of(ProcessType.CS, 1));
        generate();

        Brand other = newBrand("Phase3 Revalidate Other");
        assign(employee, other, ProcessType.ACC);
        rosterEntryRepository.save(new RosterEntry(employee, other, process(ProcessType.ACC),
                LocalDate.of(2027, 3, 2), false, Instant.now()));

        JsonNode conflicts = revalidate();
        assertTrue(hasConflict(conflicts, "OVERLAP", LocalDate.of(2027, 3, 2), "HIGH", employee.getId()));

        approveLeave(employee, "2027-03-03", "2027-03-03");
        conflicts = revalidate();
        assertTrue(hasConflict(conflicts, "PREFERENCE_VIOLATED", LocalDate.of(2027, 3, 3), "LOW",
                employee.getId()));
    }

    @Test
    void inlineFixAssignsSuggestedBackupAndClearsCoverageGap() throws Exception {
        Brand brand = newBrand("Phase3 Fix");
        Employee first = newEmployee("p3fix1", "Phase 3 Fix One");
        Employee second = newEmployee("p3fix2", "Phase 3 Fix Two");
        assign(first, brand, ProcessType.CS);
        assign(second, brand, ProcessType.CS);
        configure(brand, CalendarType.DAYS_365, Map.of(ProcessType.CS, 2));
        generate();

        List<RosterEntry> entries = rosterEntryRepository.findAllByWorkDateBetween(
                        LocalDate.of(2027, 3, 6), LocalDate.of(2027, 3, 6)).stream()
                .filter(entry -> entry.getBrand().getId().equals(brand.getId()))
                .toList();
        assertEquals(2, entries.size());
        rosterEntryRepository.delete(entries.get(0));

        JsonNode conflicts = revalidate();
        JsonNode gap = null;
        for (JsonNode conflict : array(conflicts)) {
            if (conflict.get("brandId").asLong() == brand.getId()
                    && conflict.get("workDate").asText().equals("2027-03-06")
                    && conflict.get("type").asText().equals("COVERAGE_GAP")) {
                gap = conflict;
            }
        }
        assertTrue(gap != null, "Expected a coverage gap after deleting one entry");
        assertEquals("HIGH", gap.get("severity").asText());
        assertEquals(1, gap.get("backups").size());

        long employeeId = gap.get("backups").get(0).get("employeeId").asLong();
        mockMvc.perform(post("/api/v1/rosters/2027/3/conflicts/"
                        + gap.get("id").asLong() + "/fix")
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("employeeId", employeeId))))
                .andExpect(status().isOk());

        JsonNode after = conflicts();
        assertTrue(conflictsFor(after, "Phase3 Fix", "2027-03-06").stream()
                .noneMatch(conflict -> conflict.get("type").asText().equals("COVERAGE_GAP")));
    }

    @Test
    void rosterWritesAreAdminOnlyAndReadsAreOpenToAuthenticatedUsers() throws Exception {
        String employee = login("emp1@datastraw.test", "Emp@123");
        String body = objectMapper.writeValueAsString(Map.of("year", YEAR, "month", MONTH));

        mockMvc.perform(post("/api/v1/rosters/generate")
                        .header("Authorization", "Bearer " + employee)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/rosters/2027/3/revalidate")
                        .header("Authorization", "Bearer " + employee))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/rosters/2027/3/publish")
                        .header("Authorization", "Bearer " + employee)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("override", true))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/rosters/2027/3/conflicts/1/fix")
                        .header("Authorization", "Bearer " + employee)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("employeeId", 1))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/rosters/2027/3")
                        .header("Authorization", "Bearer " + employee))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/rosters/2027/3/conflicts")
                        .header("Authorization", "Bearer " + employee))
                .andExpect(status().isOk());
    }

    @Test
    void invalidPeriodReturnsBadRequest() throws Exception {
        String admin = adminToken();

        mockMvc.perform(get("/api/v1/rosters/2027/13")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_ROSTER_PERIOD"));

        mockMvc.perform(post("/api/v1/rosters/generate")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("year", 1999, "month", 3))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    private String adminToken() throws Exception {
        return login("admin@datastraw.test", "Admin@123");
    }

    private JsonNode generate() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/rosters/generate")
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("year", YEAR, "month", MONTH))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private JsonNode revalidate() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/rosters/2027/3/revalidate")
                        .header("Authorization", "Bearer " + adminToken()))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private JsonNode conflicts() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/rosters/2027/3/conflicts")
                        .header("Authorization", "Bearer " + adminToken()))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private Brand newBrand(String name) {
        return brandRepository.save(new Brand(name, true));
    }

    private Employee newEmployee(String key, String name) {
        Pod pod = podRepository.findByName("Alpha").orElseThrow();
        AppUser user = userRepository.save(new AppUser(
                key + "@datastraw.test",
                passwordEncoder.encode("Emp@123"),
                Role.EMPLOYEE,
                true));
        return employeeRepository.save(new Employee(user, pod, name, true));
    }

    private ProcessEntity process(ProcessType type) {
        return processRepository.findByName(type).orElseThrow();
    }

    private void assign(Employee employee, Brand brand, ProcessType processType) {
        assignmentRepository.save(new Assignment(employee, brand, process(processType)));
    }

    private void configure(Brand brand, CalendarType calendarType,
                           Map<ProcessType, Integer> minimums) {
        BrandOperatingRule rule = new BrandOperatingRule(brand, calendarType);
        List<BrandProcessRule> processRules = new ArrayList<>();
        for (ProcessEntity process : processRepository.findAll()) {
            processRules.add(new BrandProcessRule(
                    process, minimums.getOrDefault(process.getName(), 0)));
        }
        rule.replaceProcessRules(processRules);
        operatingRuleRepository.save(rule);
    }

    private void approveLeave(Employee employee, String start, String end) {
        LeaveRequest leave = new LeaveRequest(employee, LeaveType.LEAVE,
                LocalDate.parse(start), LocalDate.parse(end), "Phase 3 test leave",
                Instant.now());
        leave.setStatus(LeaveStatus.APPROVED);
        leave.setDecidedAt(Instant.now());
        leaveRequestRepository.save(leave);
    }

    private List<JsonNode> entriesFor(JsonNode month, String brandName) {
        List<JsonNode> result = new ArrayList<>();
        for (JsonNode entry : array(month.get("entries"))) {
            if (entry.get("brandName").asText().equals(brandName)) {
                result.add(entry);
            }
        }
        return result;
    }

    private List<JsonNode> conflictsFor(JsonNode conflicts, String brandName, String date) {
        List<JsonNode> result = new ArrayList<>();
        for (JsonNode conflict : array(conflicts)) {
            JsonNode brand = conflict.get("brandName");
            if (brand != null && brand.asText().equals(brandName)
                    && conflict.get("workDate").asText().equals(date)) {
                result.add(conflict);
            }
        }
        return result;
    }

    private boolean hasConflict(JsonNode conflicts, String type, LocalDate date, String severity,
                                Long employeeId) {
        for (JsonNode conflict : array(conflicts)) {
            JsonNode employee = conflict.get("employeeId");
            if (conflict.get("type").asText().equals(type)
                    && conflict.get("workDate").asText().equals(date.toString())
                    && conflict.get("severity").asText().equals(severity)
                    && employee != null && employee.asLong() == employeeId) {
                return true;
            }
        }
        return false;
    }

    private List<JsonNode> array(JsonNode node) {
        List<JsonNode> result = new ArrayList<>();
        if (node != null) {
            node.forEach(result::add);
        }
        return result;
    }
}
