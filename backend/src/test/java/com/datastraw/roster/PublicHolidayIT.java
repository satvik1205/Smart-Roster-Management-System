package com.datastraw.roster;

import com.datastraw.roster.domain.PublicHoliday;
import com.datastraw.roster.repository.PublicHolidayRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.util.Map;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PublicHolidayIT extends BaseIntegrationTest {
    @Autowired
    private PublicHolidayRepository holidayRepository;

    @Test
    void allRolesCanReadHolidays() throws Exception {
        String admin = login("admin@datastraw.test", "Admin@123");
        String lead = login("lead1@datastraw.test", "Lead@123");
        String employee = login("emp1@datastraw.test", "Emp@123");

        for (String token : new String[]{admin, lead, employee}) {
            mockMvc.perform(get("/api/v1/public-holidays").header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(5))
                    .andExpect(jsonPath("$[?(@.name == 'Republic Day')]").exists());
        }
    }

    @Test
    void adminCanCrudHolidays() throws Exception {
        String token = login("admin@datastraw.test", "Admin@123");

        String response = mockMvc.perform(post("/api/v1/public-holidays")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("name", "Foundation Day", "date", "2027-02-01"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Foundation Day"))
                .andExpect(jsonPath("$.date").value("2027-02-01"))
                .andReturn().getResponse().getContentAsString();
        JsonNode created = objectMapper.readTree(response);
        long id = created.get("id").asLong();

        mockMvc.perform(get("/api/v1/public-holidays/" + id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Foundation Day"));

        mockMvc.perform(put("/api/v1/public-holidays/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("name", "Foundation Day (observed)", "date", "2027-02-02"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Foundation Day (observed)"))
                .andExpect(jsonPath("$.date").value("2027-02-02"));

        mockMvc.perform(delete("/api/v1/public-holidays/" + id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/public-holidays/" + id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void duplicateHolidayDateReturns409() throws Exception {
        String token = login("admin@datastraw.test", "Admin@123");

        mockMvc.perform(post("/api/v1/public-holidays")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("name", "Duplicate Christmas", "date", "2026-12-25"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PUBLIC_HOLIDAY_EXISTS"));
    }

    @Test
    void updatingHolidayOntoAnotherDateReturns409() throws Exception {
        String token = login("admin@datastraw.test", "Admin@123");
        PublicHoliday holiday = holidayRepository.findByDate(java.time.LocalDate.of(2026, 12, 25))
                .orElseThrow();

        mockMvc.perform(put("/api/v1/public-holidays/" + holiday.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("name", "Collision", "date", "2026-10-02"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PUBLIC_HOLIDAY_EXISTS"));
    }

    @Test
    void nonAdminCannotWriteHolidays() throws Exception {
        String lead = login("lead1@datastraw.test", "Lead@123");
        String employee = login("emp1@datastraw.test", "Emp@123");
        PublicHoliday holiday = holidayRepository.findAll().get(0);
        String body = objectMapper.writeValueAsString(
                Map.of("name", "Hijacked", "date", "2027-03-01"));

        for (String token : new String[]{lead, employee}) {
            mockMvc.perform(post("/api/v1/public-holidays")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());

            mockMvc.perform(put("/api/v1/public-holidays/" + holiday.getId())
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());

            mockMvc.perform(delete("/api/v1/public-holidays/" + holiday.getId())
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void holidayListIsOrderedByDate() throws Exception {
        String token = login("admin@datastraw.test", "Admin@123");

        mockMvc.perform(get("/api/v1/public-holidays").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].date", everyItem(is(org.hamcrest.Matchers.notNullValue()))))
                .andExpect(jsonPath("$[0].date").value("2026-01-01"))
                .andExpect(jsonPath("$[4].date").value("2026-12-25"));
    }
}
