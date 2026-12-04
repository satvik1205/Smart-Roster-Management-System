package com.datastraw.roster;

import com.datastraw.roster.domain.Brand;
import com.datastraw.roster.domain.CalendarType;
import com.datastraw.roster.domain.Employee;
import com.datastraw.roster.domain.ProcessType;
import com.datastraw.roster.domain.RosterEditLog;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.greaterThan;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ManualEditIT extends Phase4TestSupport {
    private static final int YEAR = 2027;
    private static final int MONTH = 5;

    @Test
    void manualEditRevalidatesAndReturnsConflicts() throws Exception {
        Brand source = newBrand("P4 Edit Source");
        Brand target = newBrand("P4 Edit Target");
        Employee mover = newEmployee("p4mover", "P4 Mover");
        Employee targetA = newEmployee("p4targeta", "P4 Target A");
        Employee targetB = newEmployee("p4targetb", "P4 Target B");
        Employee targetC = newEmployee("p4targetc", "P4 Target C");
        assign(mover, source, ProcessType.CS);
        assign(mover, target, ProcessType.CS);
        assign(targetA, target, ProcessType.CS);
        assign(targetB, target, ProcessType.CS);
        assign(targetC, target, ProcessType.CS);
        configure(source, CalendarType.DAYS_365, Map.of(ProcessType.CS, 1));
        configure(target, CalendarType.DAYS_365, Map.of(ProcessType.CS, 2));

        JsonNode month = generate(YEAR, MONTH);
        JsonNode sourceEntry = null;
        String editDate = null;
        for (LocalDate date = LocalDate.of(YEAR, MONTH, 1);
             date.getMonthValue() == MONTH && sourceEntry == null;
             date = date.plusDays(1)) {
            String key = date.toString();
            JsonNode candidate = findEntry(month, "P4 Edit Source", key, mover.getId());
            boolean targetCBooked = findEntry(month, "P4 Edit Target", key, targetC.getId()) != null;
            if (candidate != null && !targetCBooked) {
                sourceEntry = candidate;
                editDate = key;
            }
        }
        assertNotNull(sourceEntry, "Expected a date where the mover is on source and target C is free");
        assertNotNull(editDate);

        String admin = adminToken();
        var body = editBody(targetC.getId(), target.getId(), process(ProcessType.CS).getId(),
                "Load balancing");
        String response = mockMvc.perform(patch("/api/v1/rosters/entries/"
                        + sourceEntry.get("id").asLong())
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entry.brandName").value("P4 Edit Target"))
                .andExpect(jsonPath("$.entry.employeeId").value(targetC.getId()))
                .andExpect(jsonPath("$.entry.overrideReason").value("Load balancing"))
                .andExpect(jsonPath("$.entry.lastEditedBy").value("admin@datastraw.test"))
                .andExpect(jsonPath("$.conflictCount").value(greaterThan(0)))
                .andExpect(jsonPath("$.highConflictCount").value(greaterThan(0)))
                .andReturn().getResponse().getContentAsString();

        JsonNode edited = objectMapper.readTree(response);
        List<JsonNode> sourceConflicts = conflictsForBrandDate(
                edited.get("conflicts"), "P4 Edit Source", editDate);
        assertTrue(sourceConflicts.stream().anyMatch(conflict ->
                        conflict.get("severity").asText().equals("HIGH")),
                "The source brand should now have a high-severity coverage conflict");

        JsonNode persisted = conflicts(YEAR, MONTH);
        assertTrue(conflictsForBrandDate(persisted, "P4 Edit Source", editDate).stream()
                        .anyMatch(conflict -> conflict.get("severity").asText().equals("HIGH")),
                "Revalidation should persist the new coverage conflict");

        List<RosterEditLog> logs = rosterEditLogRepository
                .findAllByEntryIdOrderByEditedAtDesc(sourceEntry.get("id").asLong());
        assertEquals(1, logs.size());
        RosterEditLog log = logs.get(0);
        assertEquals("Load balancing", log.getOverrideReason());
        assertEquals(mover.getId(), log.getPreviousEmployeeId());
        assertEquals(targetC.getId(), log.getNewEmployeeId());
        assertEquals("admin@datastraw.test", log.getEditedByEmail());
    }

    @Test
    void adminCanOverrideDoubleBookingWithReason() throws Exception {
        Brand source = newBrand("P4 Override Source");
        Brand other = newBrand("P4 Override Other");
        Employee sourceEmployee = newEmployee("p4overrideA", "P4 Override A");
        Employee target = newEmployee("p4overrideB", "P4 Override B");
        Employee otherEmployee = newEmployee("p4overrideC", "P4 Override C");
        assign(sourceEmployee, source, ProcessType.CS);
        assign(target, source, ProcessType.CS);
        assign(target, other, ProcessType.CS);
        assign(otherEmployee, other, ProcessType.CS);
        configure(source, CalendarType.DAYS_365, Map.of(ProcessType.CS, 1));
        configure(other, CalendarType.DAYS_365, Map.of(ProcessType.CS, 1));

        JsonNode month = generate(YEAR, MONTH);
        JsonNode sourceEntry = null;
        JsonNode displacedEntry = null;
        String editDate = null;
        for (LocalDate date = LocalDate.of(YEAR, MONTH, 1);
             date.getMonthValue() == MONTH; date = date.plusDays(1)) {
            String key = date.toString();
            JsonNode candidate = findEntry(month, "P4 Override Source", key, sourceEmployee.getId());
            JsonNode bookedElsewhere = findEntry(month, "P4 Override Other", key, target.getId());
            if (candidate != null && bookedElsewhere != null) {
                sourceEntry = candidate;
                displacedEntry = bookedElsewhere;
                editDate = key;
                break;
            }
        }
        assertNotNull(sourceEntry,
                "Expected a date where the source employee is scheduled and the target is booked elsewhere");
        assertNotNull(displacedEntry,
                "Expected the target employee to have an existing assignment on that date");
        assertNotNull(editDate);

        long sourceEntryId = sourceEntry.get("id").asLong();
        long displacedEntryId = displacedEntry.get("id").asLong();
        String reason = "Admin override: consolidate to one slot";

        var body = editBody(target.getId(), reason);
        mockMvc.perform(patch("/api/v1/rosters/entries/" + sourceEntryId)
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entry.employeeId").value(target.getId()))
                .andExpect(jsonPath("$.entry.overrideReason").value(reason));

        assertTrue(rosterEntryRepository.existsById(sourceEntryId));
        assertFalse(rosterEntryRepository.existsById(displacedEntryId),
                "The employee's previous assignment on that date should be removed");

        var targetEntries = rosterEntryRepository.findAllByEmployeeIdAndWorkDateBetween(
                target.getId(), LocalDate.parse(editDate), LocalDate.parse(editDate));
        assertEquals(1, targetEntries.size(),
                "The overriding employee should be booked exactly once on that date");
        assertEquals(sourceEntryId, targetEntries.get(0).getId());

        List<RosterEditLog> logs = rosterEditLogRepository
                .findAllByEntryIdOrderByEditedAtDesc(sourceEntryId);
        assertEquals(1, logs.size());
        assertEquals(reason, logs.get(0).getOverrideReason());
        assertEquals(sourceEmployee.getId(), logs.get(0).getPreviousEmployeeId());
        assertEquals(target.getId(), logs.get(0).getNewEmployeeId());
    }

    @Test
    void manualEditRequiresOverrideReason() throws Exception {
        Brand brand = newBrand("P4 Edit Reason");
        Employee employee = newEmployee("p4reason", "P4 Reason");
        assign(employee, brand, ProcessType.CS);
        configure(brand, CalendarType.DAYS_365, Map.of(ProcessType.CS, 1));
        JsonNode month = generate(YEAR, MONTH);
        JsonNode entry = findEntry(month, "P4 Edit Reason", "2027-05-04", employee.getId());
        assertNotNull(entry);

        var body = editBody(employee.getId(), null, null, " ");
        mockMvc.perform(patch("/api/v1/rosters/entries/" + entry.get("id").asLong())
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void manualEditRejectsUnassignedEmployee() throws Exception {
        Brand brand = newBrand("P4 Edit Unassigned");
        Brand other = newBrand("P4 Edit Other");
        Employee member = newEmployee("p4unassignedA", "P4 Unassigned A");
        Employee outsider = newEmployee("p4unassignedB", "P4 Unassigned B");
        assign(member, brand, ProcessType.CS);
        assign(outsider, other, ProcessType.CS);
        configure(brand, CalendarType.DAYS_365, Map.of(ProcessType.CS, 1));
        configure(other, CalendarType.DAYS_365, Map.of(ProcessType.CS, 1));
        JsonNode month = generate(YEAR, MONTH);
        JsonNode entry = findEntry(month, "P4 Edit Unassigned", "2027-05-05", member.getId());
        assertNotNull(entry);

        var body = editBody(outsider.getId(), null, null, "Cross-brand swap");
        mockMvc.perform(patch("/api/v1/rosters/entries/" + entry.get("id").asLong())
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("EMPLOYEE_NOT_ELIGIBLE"));
    }
}
