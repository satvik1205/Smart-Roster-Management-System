package com.datastraw.roster;

import com.datastraw.roster.domain.Brand;
import com.datastraw.roster.domain.ProcessEntity;
import com.datastraw.roster.repository.BrandRepository;
import com.datastraw.roster.repository.ProcessRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BrandOperatingRuleIT extends BaseIntegrationTest {
    @Autowired
    private BrandRepository brandRepository;

    @Autowired
    private ProcessRepository processRepository;

    @Test
    void allRolesCanReadOperatingRules() throws Exception {
        Brand brand = brandRepository.findByNameIgnoreCase("Cobalt").orElseThrow();
        String admin = login("admin@datastraw.test", "Admin@123");
        String lead = login("lead1@datastraw.test", "Lead@123");
        String employee = login("emp1@datastraw.test", "Emp@123");

        for (String token : new String[]{admin, lead, employee}) {
            mockMvc.perform(get("/api/v1/brands/" + brand.getId() + "/operating-rules")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.brandId").value(brand.getId()))
                    .andExpect(jsonPath("$.calendarType").value("EXCEPT_HOLIDAYS"))
                    .andExpect(jsonPath("$.processRules", hasSize(5)))
                    .andExpect(jsonPath("$.processRules[?(@.processName == 'CS')].minHeadcount",
                            contains(2)));
        }
    }

    @Test
    void adminCanReplaceOperatingRules() throws Exception {
        String token = login("admin@datastraw.test", "Admin@123");
        Brand brand = brandRepository.findByNameIgnoreCase("Aurora").orElseThrow();
        List<ProcessEntity> processes = processRepository.findAll();

        String body = objectMapper.writeValueAsString(Map.of(
                "calendarType", "SUN_HOLIDAY_OFF",
                "processRules", rulePayload(processes, 2)));

        mockMvc.perform(put("/api/v1/brands/" + brand.getId() + "/operating-rules")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.calendarType").value("SUN_HOLIDAY_OFF"))
                .andExpect(jsonPath("$.processRules", hasSize(5)))
                .andExpect(jsonPath("$.processRules[*].minHeadcount", contains(2, 2, 2, 2, 2)));

        mockMvc.perform(get("/api/v1/brands/" + brand.getId() + "/operating-rules")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.calendarType").value("SUN_HOLIDAY_OFF"))
                .andExpect(jsonPath("$.processRules[*].minHeadcount", contains(2, 2, 2, 2, 2)));
    }

    @Test
    void rulesMustCoverEveryProcessExactlyOnce() throws Exception {
        String token = login("admin@datastraw.test", "Admin@123");
        Brand brand = brandRepository.findByNameIgnoreCase("Aurora").orElseThrow();
        ProcessEntity process = processRepository.findAll().get(0);

        String partial = objectMapper.writeValueAsString(Map.of(
                "calendarType", "DAYS_365",
                "processRules", List.of(Map.of("processId", process.getId(), "minHeadcount", 1))));

        mockMvc.perform(put("/api/v1/brands/" + brand.getId() + "/operating-rules")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(partial))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_OPERATING_RULES"));

        List<Map<String, Object>> duplicate = new ArrayList<>();
        duplicate.add(Map.of("processId", process.getId(), "minHeadcount", 1));
        duplicate.add(Map.of("processId", process.getId(), "minHeadcount", 2));
        duplicate.addAll(rulePayload(processRepository.findAll().stream()
                .filter(candidate -> !candidate.getId().equals(process.getId()))
                .toList(), 1));

        mockMvc.perform(put("/api/v1/brands/" + brand.getId() + "/operating-rules")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "calendarType", "DAYS_365",
                                "processRules", duplicate))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_OPERATING_RULES"));
    }

    @Test
    void nonAdminCannotWriteOperatingRules() throws Exception {
        Brand brand = brandRepository.findByNameIgnoreCase("Aurora").orElseThrow();
        String body = objectMapper.writeValueAsString(Map.of(
                "calendarType", "DAYS_365",
                "processRules", rulePayload(processRepository.findAll(), 1)));
        String lead = login("lead1@datastraw.test", "Lead@123");
        String employee = login("emp1@datastraw.test", "Emp@123");

        for (String token : new String[]{lead, employee}) {
            mockMvc.perform(put("/api/v1/brands/" + brand.getId() + "/operating-rules")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void missingBrandReturns404() throws Exception {
        String token = login("admin@datastraw.test", "Admin@123");

        mockMvc.perform(get("/api/v1/brands/99999/operating-rules")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void unconfiguredBrandReturnsCalendarDefault() throws Exception {
        String token = login("admin@datastraw.test", "Admin@123");
        Brand brand = brandRepository.save(new Brand("Unconfigured", true));

        mockMvc.perform(get("/api/v1/brands/" + brand.getId() + "/operating-rules")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.calendarType").value("DAYS_365"))
                .andExpect(jsonPath("$.processRules", hasSize(5)))
                .andExpect(jsonPath("$.processRules[*].minHeadcount", contains(0, 0, 0, 0, 0)));
    }

    private List<Map<String, Object>> rulePayload(List<ProcessEntity> processes, int minHeadcount) {
        List<Map<String, Object>> rules = new ArrayList<>();
        for (ProcessEntity process : processes) {
            Map<String, Object> rule = new LinkedHashMap<>();
            rule.put("processId", process.getId());
            rule.put("minHeadcount", minHeadcount);
            rules.add(rule);
        }
        return rules;
    }
}
