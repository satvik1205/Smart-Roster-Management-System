package com.datastraw.roster;

import com.datastraw.roster.domain.Brand;
import com.datastraw.roster.domain.CalendarType;
import com.datastraw.roster.domain.Employee;
import com.datastraw.roster.domain.LeaveRequest;
import com.datastraw.roster.domain.ProcessType;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LeaveApprovalIT extends Phase4TestSupport {
    private static final int YEAR = 2027;
    private static final int MONTH = 8;

    @Test
    void approvalRevalidatesOnlyImpactedDates() throws Exception {
        Brand brand = newBrand("P4 Leave");
        Employee subject = newEmployee("p4leaveA", "P4 Leave A");
        Employee backup = newEmployee("p4leaveB", "P4 Leave B");
        assign(subject, brand, ProcessType.CS);
        assign(backup, brand, ProcessType.CS);
        configure(brand, CalendarType.DAYS_365, Map.of(ProcessType.CS, 1));

        JsonNode month = generate(YEAR, MONTH);
        String leaveDate = firstScheduledDate(month, "P4 Leave", subject.getId());
        assertNotNull(leaveDate);
        LeaveRequest leave = pendingLeave(subject, leaveDate, leaveDate);

        JsonNode before = conflicts(YEAR, MONTH);
        Set<Long> nonImpactedIds = new HashSet<>();
        for (JsonNode conflict : array(before)) {
            if (!conflict.get("workDate").asText().equals(leaveDate)) {
                nonImpactedIds.add(conflict.get("id").asLong());
            }
        }
        assertFalse(nonImpactedIds.isEmpty(),
                "Seeded roster should already have conflicts outside the leave date");

        String response = mockMvc.perform(post("/api/v1/leaves/" + leave.getId() + "/approve")
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("decisionNote", "Cover arranged"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leave.status").value("APPROVED"))
                .andExpect(jsonPath("$.leave.decisionNote").value("Cover arranged"))
                .andExpect(jsonPath("$.revalidatedDates[0]").value(leaveDate))
                .andReturn().getResponse().getContentAsString();

        JsonNode approval = objectMapper.readTree(response);
        assertTrue(array(approval.get("conflicts")).stream()
                        .anyMatch(conflict -> conflict.get("type").asText()
                                .equals("PREFERENCE_VIOLATED")
                                && conflict.get("workDate").asText().equals(leaveDate)
                                && conflict.get("employeeId").asLong() == subject.getId()),
                "The approved leave should surface a preference conflict on the impacted date");

        JsonNode after = conflicts(YEAR, MONTH);
        Set<Long> afterIds = new HashSet<>();
        for (JsonNode conflict : array(after)) {
            afterIds.add(conflict.get("id").asLong());
        }
        assertTrue(afterIds.containsAll(nonImpactedIds),
                "Conflicts outside the leave date must keep their identity");
    }

    @Test
    void employeeCannotApproveOwnLeave() throws Exception {
        Employee employee = employeeByEmail("emp1@datastraw.test");
        LeaveRequest leave = pendingLeave(employee, "2027-08-20", "2027-08-20");
        String token = login("emp1@datastraw.test", "Emp@123");

        mockMvc.perform(post("/api/v1/leaves/" + leave.getId() + "/approve")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("decisionNote", "Self approval"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    private String firstScheduledDate(JsonNode month, String brandName, Long employeeId) {
        for (LocalDate date = LocalDate.of(YEAR, MONTH, 1);
             date.getMonthValue() == MONTH; date = date.plusDays(1)) {
            if (findEntry(month, brandName, date.toString(), employeeId) != null) {
                return date.toString();
            }
        }
        return null;
    }
}
