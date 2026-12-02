package com.datastraw.roster;

import com.datastraw.roster.domain.Brand;
import com.datastraw.roster.repository.BrandRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BrandControllerIT extends BaseIntegrationTest {
    @Autowired
    private BrandRepository brandRepository;

    @Test
    void allRolesCanReadBrands() throws Exception {
        String admin = login("admin@datastraw.test", "Admin@123");
        String lead = login("lead1@datastraw.test", "Lead@123");
        String employee = login("emp1@datastraw.test", "Emp@123");

        for (String token : new String[]{admin, lead, employee}) {
            mockMvc.perform(get("/api/v1/brands").header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(8))
                    .andExpect(jsonPath("$[?(@.name == 'Cobalt')]").exists())
                    .andExpect(jsonPath("$[?(@.name == 'Quartz')]").exists());
        }
    }

    @Test
    void adminCanCrudBrands() throws Exception {
        String token = login("admin@datastraw.test", "Admin@123");

        String createResponse = mockMvc.perform(post("/api/v1/brands")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "Helios", "active", true))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Helios"))
                .andReturn().getResponse().getContentAsString();
        JsonNode created = objectMapper.readTree(createResponse);
        long id = created.get("id").asLong();

        mockMvc.perform(get("/api/v1/brands/" + id).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Helios"));

        mockMvc.perform(put("/api/v1/brands/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("name", "Helios Prime", "active", false))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Helios Prime"))
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(delete("/api/v1/brands/" + id).header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/brands/" + id).header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void employeeCannotWriteBrands() throws Exception {
        String token = login("emp1@datastraw.test", "Emp@123");
        Brand brand = brandRepository.findByNameIgnoreCase("Aurora").orElseThrow();

        mockMvc.perform(post("/api/v1/brands")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "Employee Brand"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/brands/" + brand.getId())
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "Hijacked"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/brands/" + brand.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void podLeadCannotWriteBrands() throws Exception {
        String token = login("lead1@datastraw.test", "Lead@123");

        mockMvc.perform(post("/api/v1/brands")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "Lead Brand"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void duplicateBrandReturns409() throws Exception {
        String token = login("admin@datastraw.test", "Admin@123");

        mockMvc.perform(post("/api/v1/brands")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "Aurora"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BRAND_EXISTS"));
    }
}
