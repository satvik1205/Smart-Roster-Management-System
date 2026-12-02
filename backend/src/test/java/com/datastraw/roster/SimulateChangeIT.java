package com.datastraw.roster;

import com.datastraw.roster.domain.Brand;
import com.datastraw.roster.domain.CalendarType;
import com.datastraw.roster.domain.Employee;
import com.datastraw.roster.domain.ProcessType;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SimulateChangeIT extends Phase4TestSupport {
    private static final int YEAR = 2027;
    private static final int MONTH = 7;

    @Test
    void absenceSimulationReportsAffectedBrandAndBackups() throws Exception {
        Brand brand = newBrand("P4 Sim");
        Employee first = newEmployee("p4simA", "P4 Sim A");
        Employee second = newEmployee("p4simB", "P4 Sim B");
        assign(first, brand, ProcessType.CS);
        assign(second, brand, ProcessType.CS);
        configure(brand, CalendarType.DAYS_365, Map.of(ProcessType.CS, 1));

        JsonNode month = generate(YEAR, MONTH);
        String date = dateWhereOnly(month, "P4 Sim", first.getId(), second.getId());
        assertNotNull(date);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("employeeId", first.getId());
        body.put("startDate", date);
        body.put("endDate", date);
        String response = mockMvc.perform(post("/api/v1/rosters/" + YEAR + "/" + MONTH
                        + "/simulate-change")
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("ABSENCE"))
                .andExpect(jsonPath("$.employeeId").value(first.getId()))
                .andExpect(jsonPath("$.affectedEntries").value(1))
                .andReturn().getResponse().getContentAsString();

        JsonNode simulation = objectMapper.readTree(response);
        assertTrue(simulation.get("entriesAfter").asInt()
                < simulation.get("entriesBefore").asInt());
        List<JsonNode> slots = array(simulation.get("affectedSlots"));
        assertEquals(1, slots.size());
        JsonNode slot = slots.get(0);
        assertEquals("P4 Sim", slot.get("brandName").asText());
        assertEquals(date, slot.get("workDate").asText());
        assertEquals(0, slot.get("scheduledAfter").asInt());
        assertFalse(slot.get("covered").asBoolean());
        assertTrue(array(slot.get("backups")).stream()
                        .anyMatch(backup -> backup.get("employeeId").asLong() == second.getId()),
                "The available teammate should be suggested as a backup");

        assertTrue(array(simulation.get("introducedConflicts")).stream()
                        .anyMatch(conflict -> conflict.get("brandName").asText().equals("P4 Sim")
                                && conflict.get("workDate").asText().equals(date)
                                && conflict.get("severity").asText().equals("HIGH")),
                "Removing the only scheduled employee should introduce a high conflict");
    }

    @Test
    void reassignmentSimulationKeepsCoverageAndValidatesTheSwap() throws Exception {
        Brand brand = newBrand("P4 Sim Swap");
        Employee first = newEmployee("p4swapA", "P4 Swap A");
        Employee second = newEmployee("p4swapB", "P4 Swap B");
        assign(first, brand, ProcessType.CS);
        assign(second, brand, ProcessType.CS);
        configure(brand, CalendarType.DAYS_365, Map.of(ProcessType.CS, 1));

        JsonNode month = generate(YEAR, MONTH);
        String date = dateWhereOnly(month, "P4 Sim Swap", first.getId(), second.getId());
        assertNotNull(date);
        JsonNode sourceEntry = findEntry(month, "P4 Sim Swap", date, first.getId());
        assertNotNull(sourceEntry);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("entryId", sourceEntry.get("id").asLong());
        body.put("proposedEmployeeId", second.getId());
        String response = mockMvc.perform(post("/api/v1/rosters/" + YEAR + "/" + MONTH
                        + "/simulate-change")
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("REASSIGNMENT"))
                .andExpect(jsonPath("$.employeeId").value(second.getId()))
                .andExpect(jsonPath("$.affectedEntries").value(1))
                .andExpect(jsonPath("$.affectedSlots[0].scheduledAfter").value(1))
                .andExpect(jsonPath("$.affectedSlots[0].covered").value(true))
                .andReturn().getResponse().getContentAsString();

        JsonNode simulation = objectMapper.readTree(response);
        // Seeded company-wide conflicts exist, so assert the swap introduces no
        // coverage conflict for the affected brand on the affected date instead
        // of comparing global conflict counts.
        assertTrue(array(simulation.get("introducedConflicts")).stream()
                        .noneMatch(conflict -> isCoverageConflict(conflict)
                                && "P4 Sim Swap".equals(conflict.get("brandName").asText())
                                && date.equals(conflict.get("workDate").asText())),
                "A same-slot swap that keeps headcount should not introduce a coverage conflict");
    }

    private boolean isCoverageConflict(JsonNode conflict) {
        String type = conflict.get("type").asText();
        return type.equals("NO_AVAILABLE_EMPLOYEE")
                || type.equals("INSUFFICIENT_COVERAGE")
                || type.equals("COVERAGE_GAP");
    }

    private String dateWhereOnly(JsonNode month, String brandName, Long scheduledId,
                                 Long freeId) {
        for (LocalDate date = LocalDate.of(YEAR, MONTH, 1);
             date.getMonthValue() == MONTH; date = date.plusDays(1)) {
            String key = date.toString();
            if (findEntry(month, brandName, key, scheduledId) != null
                    && findEntry(month, brandName, key, freeId) == null) {
                return key;
            }
        }
        return null;
    }
}
