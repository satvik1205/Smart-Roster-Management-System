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
import com.datastraw.roster.repository.RosterConflictRepository;
import com.datastraw.roster.repository.RosterEditLogRepository;
import com.datastraw.roster.repository.RosterEntryRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Shared fixtures for the Phase 4 integration tests. All helpers are
 * transactional through {@link BaseIntegrationTest}, so created rows roll back.
 */
abstract class Phase4TestSupport extends BaseIntegrationTest {
    @Autowired
    protected BrandRepository brandRepository;

    @Autowired
    protected ProcessRepository processRepository;

    @Autowired
    protected AssignmentRepository assignmentRepository;

    @Autowired
    protected BrandOperatingRuleRepository operatingRuleRepository;

    @Autowired
    protected LeaveRequestRepository leaveRequestRepository;

    @Autowired
    protected RosterEntryRepository rosterEntryRepository;

    @Autowired
    protected RosterConflictRepository rosterConflictRepository;

    @Autowired
    protected RosterEditLogRepository rosterEditLogRepository;

    @Autowired
    protected PodRepository podRepository;

    @Autowired
    protected PasswordEncoder passwordEncoder;

    protected String adminToken() throws Exception {
        return login("admin@datastraw.test", "Admin@123");
    }

    protected JsonNode generate(int year, int month) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/rosters/generate")
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("year", year, "month", month))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    protected JsonNode revalidate(int year, int month) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/rosters/" + year + "/" + month
                        + "/revalidate")
                        .header("Authorization", "Bearer " + adminToken()))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    protected JsonNode conflicts(int year, int month) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/rosters/" + year + "/" + month
                        + "/conflicts")
                        .header("Authorization", "Bearer " + adminToken()))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    protected Brand newBrand(String name) {
        return brandRepository.save(new Brand(name, true));
    }

    protected Employee newEmployee(String key, String name) {
        return newEmployeeInPod(key, name, "Alpha");
    }

    protected Employee newEmployeeInPod(String key, String name, String podName) {
        Pod pod = podRepository.findByName(podName).orElseThrow();
        AppUser user = userRepository.save(new AppUser(
                key + "@datastraw.test",
                passwordEncoder.encode("Emp@123"),
                Role.EMPLOYEE,
                true));
        return employeeRepository.save(new Employee(user, pod, name, true));
    }

    protected ProcessEntity process(ProcessType type) {
        return processRepository.findByName(type).orElseThrow();
    }

    protected void assign(Employee employee, Brand brand, ProcessType processType) {
        assignmentRepository.save(new Assignment(employee, brand, process(processType)));
    }

    protected void configure(Brand brand, CalendarType calendarType,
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

    protected LeaveRequest pendingLeave(Employee employee, String start, String end) {
        return leaveRequestRepository.save(new LeaveRequest(employee, LeaveType.LEAVE,
                LocalDate.parse(start), LocalDate.parse(end), "Phase 4 pending leave",
                Instant.now()));
    }

    protected LeaveRequest approveLeave(Employee employee, String start, String end) {
        LeaveRequest leave = pendingLeave(employee, start, end);
        leave.setStatus(LeaveStatus.APPROVED);
        leave.setDecidedAt(Instant.now());
        return leaveRequestRepository.save(leave);
    }

    protected RosterEntry rosterEntry(long id) {
        return rosterEntryRepository.findById(id).orElseThrow();
    }

    protected List<JsonNode> array(JsonNode node) {
        List<JsonNode> result = new ArrayList<>();
        if (node != null) {
            node.forEach(result::add);
        }
        return result;
    }

    protected List<JsonNode> entriesForBrand(JsonNode month, String brandName) {
        return array(month.get("entries")).stream()
                .filter(entry -> entry.get("brandName").asText().equals(brandName))
                .toList();
    }

    protected List<JsonNode> conflictsForBrandDate(JsonNode conflicts, String brandName,
                                                   String date) {
        return array(conflicts).stream()
                .filter(conflict -> conflict.get("brandName") != null
                        && conflict.get("brandName").asText().equals(brandName)
                        && conflict.get("workDate").asText().equals(date))
                .toList();
    }

    protected JsonNode findEntry(JsonNode month, String brandName, String date, Long employeeId) {
        return entriesForBrand(month, brandName).stream()
                .filter(entry -> entry.get("workDate").asText().equals(date)
                        && (employeeId == null
                        || entry.get("employeeId").asLong() == employeeId))
                .findFirst()
                .orElse(null);
    }

    protected Map<String, Object> editBody(long employeeId, String reason) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("employeeId", employeeId);
        body.put("overrideReason", reason);
        return body;
    }

    protected Map<String, Object> editBody(long employeeId, Long brandId, Long processId,
                                           String reason) {
        Map<String, Object> body = editBody(employeeId, reason);
        if (brandId != null) {
            body.put("brandId", brandId);
        }
        if (processId != null) {
            body.put("processId", processId);
        }
        return body;
    }
}
