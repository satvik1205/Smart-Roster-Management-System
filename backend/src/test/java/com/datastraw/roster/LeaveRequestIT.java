package com.datastraw.roster;

import com.datastraw.roster.domain.Employee;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LeaveRequestIT extends BaseIntegrationTest {

    @Test
    void employeeCreatesReadsAndListsOwnLeave() throws Exception {
        String token = login("emp1@datastraw.test", "Emp@123");
        Employee self = employeeByEmail("emp1@datastraw.test");

        String response = mockMvc.perform(post("/api/v1/leave-requests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leaveBody(self.getId(), "LEAVE", "2027-01-05", "2027-01-06")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.employeeId").value(self.getId()))
                .andExpect(jsonPath("$.type").value("LEAVE"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        JsonNode created = objectMapper.readTree(response);

        mockMvc.perform(get("/api/v1/leave-requests/" + created.get("id").asLong())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(created.get("id").asLong()));

        mockMvc.perform(get("/api/v1/leave-requests?employeeId=" + self.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].employeeId", everyItem(is(self.getId().intValue()))));
    }

    @Test
    void overlappingLeaveReturns409() throws Exception {
        String token = login("emp1@datastraw.test", "Emp@123");
        Employee self = employeeByEmail("emp1@datastraw.test");

        mockMvc.perform(post("/api/v1/leave-requests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leaveBody(self.getId(), "LEAVE", "2027-02-01", "2027-02-03")))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/leave-requests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leaveBody(self.getId(), "COMP_OFF", "2027-02-03", "2027-02-04")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LEAVE_OVERLAP"));
    }

    @Test
    void adjacentLeaveIsAllowed() throws Exception {
        String token = login("emp1@datastraw.test", "Emp@123");
        Employee self = employeeByEmail("emp1@datastraw.test");

        mockMvc.perform(post("/api/v1/leave-requests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leaveBody(self.getId(), "LEAVE", "2027-03-01", "2027-03-02")))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/leave-requests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leaveBody(self.getId(), "LEAVE", "2027-03-03", "2027-03-04")))
                .andExpect(status().isCreated());
    }

    @Test
    void invalidDateRangeReturns400() throws Exception {
        String token = login("emp1@datastraw.test", "Emp@123");
        Employee self = employeeByEmail("emp1@datastraw.test");

        mockMvc.perform(post("/api/v1/leave-requests")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leaveBody(self.getId(), "LEAVE", "2027-04-05", "2027-04-01")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_DATE_RANGE"));
    }

    @Test
    void employeeCannotCreateOrReadAnotherEmployeesLeave() throws Exception {
        String employeeToken = login("emp1@datastraw.test", "Emp@123");
        String adminToken = login("admin@datastraw.test", "Admin@123");
        Employee other = employeeByEmail("emp2@datastraw.test");

        mockMvc.perform(post("/api/v1/leave-requests")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leaveBody(other.getId(), "LEAVE", "2027-05-01", "2027-05-01")))
                .andExpect(status().isForbidden());

        String response = mockMvc.perform(post("/api/v1/leave-requests")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leaveBody(other.getId(), "LEAVE", "2027-05-02", "2027-05-02")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long otherLeaveId = objectMapper.readTree(response).get("id").asLong();

        mockMvc.perform(get("/api/v1/leave-requests/" + otherLeaveId)
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(get("/api/v1/leave-requests?employeeId=" + other.getId())
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void podLeadSeesOnlyOwnPodLeave() throws Exception {
        String lead = login("lead1@datastraw.test", "Lead@123");
        Employee ownPod = employeeByEmail("emp1@datastraw.test");

        mockMvc.perform(post("/api/v1/leave-requests")
                        .header("Authorization", "Bearer " + lead)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leaveBody(ownPod.getId(), "COMP_OFF", "2027-06-01", "2027-06-01")))
                .andExpect(status().isCreated());

        Employee otherPod = employeeByEmail("emp2@datastraw.test");
        mockMvc.perform(post("/api/v1/leave-requests")
                        .header("Authorization", "Bearer " + lead)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leaveBody(otherPod.getId(), "LEAVE", "2027-06-02", "2027-06-02")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/leave-requests").header("Authorization", "Bearer " + lead))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].podName", everyItem(is("Alpha"))));
    }

    @Test
    void podLeadCanDecideOwnPodLeaveAndEmployeeCannot() throws Exception {
        String employee = login("emp1@datastraw.test", "Emp@123");
        String lead = login("lead1@datastraw.test", "Lead@123");
        Employee self = employeeByEmail("emp1@datastraw.test");

        String response = mockMvc.perform(post("/api/v1/leave-requests")
                        .header("Authorization", "Bearer " + employee)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leaveBody(self.getId(), "LEAVE", "2027-07-01", "2027-07-02")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long leaveId = objectMapper.readTree(response).get("id").asLong();

        mockMvc.perform(patch("/api/v1/leave-requests/" + leaveId + "/decision")
                        .header("Authorization", "Bearer " + employee)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "APPROVED"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/leave-requests/" + leaveId + "/decision")
                        .header("Authorization", "Bearer " + lead)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "status", "APPROVED", "decisionNote", "Cover arranged"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.decisionNote").value("Cover arranged"));

        mockMvc.perform(patch("/api/v1/leave-requests/" + leaveId + "/decision")
                        .header("Authorization", "Bearer " + lead)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "REJECTED"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LEAVE_ALREADY_DECIDED"));
    }

    @Test
    void adminCanDecideAnyLeaveAndSeededLeaveBlocksOverlap() throws Exception {
        String admin = login("admin@datastraw.test", "Admin@123");
        Employee seeded = employeeByEmail("emp29@datastraw.test");

        mockMvc.perform(post("/api/v1/leave-requests")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leaveBody(seeded.getId(), "LEAVE", "2026-12-15", "2026-12-15")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LEAVE_OVERLAP"));

        Employee employee = employeeByEmail("emp1@datastraw.test");
        String response = mockMvc.perform(post("/api/v1/leave-requests")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leaveBody(employee.getId(), "LEAVE", "2027-08-01", "2027-08-01")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long leaveId = objectMapper.readTree(response).get("id").asLong();

        mockMvc.perform(patch("/api/v1/leave-requests/" + leaveId + "/decision")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "REJECTED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));
    }

    @Test
    void missingLeaveReturns404() throws Exception {
        String token = login("admin@datastraw.test", "Admin@123");

        mockMvc.perform(get("/api/v1/leave-requests/99999")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    private String leaveBody(Long employeeId, String type, String startDate, String endDate)
            throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("employeeId", employeeId);
        body.put("type", type);
        body.put("startDate", startDate);
        body.put("endDate", endDate);
        body.put("reason", "Integration test request");
        return objectMapper.writeValueAsString(body);
    }
}
