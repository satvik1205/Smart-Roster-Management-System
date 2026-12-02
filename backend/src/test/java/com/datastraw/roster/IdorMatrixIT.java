package com.datastraw.roster;

import com.datastraw.roster.domain.Assignment;
import com.datastraw.roster.domain.Employee;
import com.datastraw.roster.repository.AssignmentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class IdorMatrixIT extends BaseIntegrationTest {
    @Autowired
    private AssignmentRepository assignmentRepository;

    @Test
    void employeeACannotReadEmployeeB() throws Exception {
        String token = login("emp1@datastraw.test", "Emp@123");
        Employee other = employeeByEmail("emp2@datastraw.test");

        mockMvc.perform(get("/api/v1/employees/" + other.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void podLeadACannotReadPodBEmployee() throws Exception {
        String token = login("lead1@datastraw.test", "Lead@123");
        Employee podBEmployee = employeeByEmail("emp2@datastraw.test");

        mockMvc.perform(get("/api/v1/employees/" + podBEmployee.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void podLeadSeesOnlyOwnPodAssignments() throws Exception {
        String token = login("lead1@datastraw.test", "Lead@123");

        mockMvc.perform(get("/api/v1/assignments").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].podName", everyItem(is("Alpha"))));
    }

    @Test
    void employeeCannotReadAnotherEmployeesAssignment() throws Exception {
        String token = login("emp1@datastraw.test", "Emp@123");
        Employee other = employeeByEmail("emp2@datastraw.test");
        List<Assignment> otherAssignments = assignmentRepository.findAllByEmployeeId(other.getId());
        Assignment otherAssignment = otherAssignments.get(0);

        mockMvc.perform(get("/api/v1/assignments/" + otherAssignment.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void employeeSeesOnlyOwnAssignmentsInList() throws Exception {
        String token = login("emp1@datastraw.test", "Emp@123");

        mockMvc.perform(get("/api/v1/assignments").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].employeeName", everyItem(is("Riya Nair"))));
    }
}
