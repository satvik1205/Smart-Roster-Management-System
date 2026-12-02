package com.datastraw.roster;

import com.datastraw.roster.domain.Brand;
import com.datastraw.roster.domain.CalendarType;
import com.datastraw.roster.domain.Employee;
import com.datastraw.roster.domain.ProcessType;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PublishedEditIT extends Phase4TestSupport {
    private static final int YEAR = 2027;
    private static final int MONTH = 6;

    @Test
    void publishedRosterEditsAreAdminOnly() throws Exception {
        Brand brand = newBrand("P4 Published");
        Employee employee = newEmployee("p4published", "P4 Published");
        assign(employee, brand, ProcessType.CS);
        configure(brand, CalendarType.DAYS_365, Map.of(ProcessType.CS, 1));

        JsonNode month = generate(YEAR, MONTH);
        JsonNode entry = findEntry(month, "P4 Published", "2027-06-07", employee.getId());
        assertNotNull(entry);
        long entryId = entry.get("id").asLong();

        mockMvc.perform(post("/api/v1/rosters/" + YEAR + "/" + MONTH + "/publish")
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("override", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.published").value(true));

        String employeeToken = login("emp1@datastraw.test", "Emp@123");
        mockMvc.perform(patch("/api/v1/rosters/entries/" + entryId)
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                editBody(employee.getId(), "Employee attempted edit"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        String leadToken = login("lead1@datastraw.test", "Lead@123");
        mockMvc.perform(patch("/api/v1/rosters/entries/" + entryId)
                        .header("Authorization", "Bearer " + leadToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                editBody(employee.getId(), "Pod lead attempted edit"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(patch("/api/v1/rosters/entries/" + entryId)
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                editBody(employee.getId(), "Published roster override"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entry.published").value(true))
                .andExpect(jsonPath("$.entry.overrideReason").value("Published roster override"));
    }
}
