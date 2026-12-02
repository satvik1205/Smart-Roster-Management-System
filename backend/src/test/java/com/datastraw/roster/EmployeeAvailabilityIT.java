package com.datastraw.roster;

import com.datastraw.roster.domain.Employee;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EmployeeAvailabilityIT extends BaseIntegrationTest {

    @Test
    void employeeCanReadAndUpdateOwnAvailability() throws Exception {
        String token = login("emp1@datastraw.test", "Emp@123");
        Employee self = employeeByEmail("emp1@datastraw.test");

        mockMvc.perform(get("/api/v1/employees/" + self.getId() + "/availability")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employeeId").value(self.getId()))
                .andExpect(jsonPath("$.weeklyOffDays", contains("MONDAY", "SUNDAY")))
                .andExpect(jsonPath("$.maxWeeklyOffDays").value(2));

        mockMvc.perform(put("/api/v1/employees/" + self.getId() + "/availability")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("weeklyOffDays", List.of("FRIDAY", "SATURDAY")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weeklyOffDays", contains("FRIDAY", "SATURDAY")));
    }

    @Test
    void employeeCannotReadOrWriteAnotherEmployeesAvailability() throws Exception {
        String token = login("emp1@datastraw.test", "Emp@123");
        Employee other = employeeByEmail("emp2@datastraw.test");

        mockMvc.perform(get("/api/v1/employees/" + other.getId() + "/availability")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(put("/api/v1/employees/" + other.getId() + "/availability")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("weeklyOffDays", List.of("MONDAY")))))
                .andExpect(status().isForbidden());
    }

    @Test
    void podLeadCanManageOwnPodOnly() throws Exception {
        String token = login("lead1@datastraw.test", "Lead@123");
        Employee ownPod = employeeByEmail("emp1@datastraw.test");
        Employee otherPod = employeeByEmail("emp2@datastraw.test");

        mockMvc.perform(put("/api/v1/employees/" + ownPod.getId() + "/availability")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("weeklyOffDays", List.of("MONDAY", "TUESDAY")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weeklyOffDays", contains("MONDAY", "TUESDAY")));

        mockMvc.perform(get("/api/v1/employees/" + otherPod.getId() + "/availability")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void moreThanTwoWeeklyOffDaysIsRejected() throws Exception {
        String token = login("emp1@datastraw.test", "Emp@123");
        Employee self = employeeByEmail("emp1@datastraw.test");

        mockMvc.perform(put("/api/v1/employees/" + self.getId() + "/availability")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("weeklyOffDays", List.of("MONDAY", "TUESDAY", "WEDNESDAY")))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.weeklyOffDays").exists());
    }

    @Test
    void duplicateWeeklyOffDaysAreCollapsed() throws Exception {
        String token = login("emp1@datastraw.test", "Emp@123");
        Employee self = employeeByEmail("emp1@datastraw.test");

        mockMvc.perform(put("/api/v1/employees/" + self.getId() + "/availability")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("weeklyOffDays", List.of("SATURDAY", "SATURDAY")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weeklyOffDays", hasSize(1)))
                .andExpect(jsonPath("$.weeklyOffDays[0]").value("SATURDAY"));
    }

    @Test
    void missingEmployeeReturns404() throws Exception {
        String token = login("admin@datastraw.test", "Admin@123");

        mockMvc.perform(get("/api/v1/employees/99999/availability")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}
