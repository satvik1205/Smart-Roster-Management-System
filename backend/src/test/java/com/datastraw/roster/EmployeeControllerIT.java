package com.datastraw.roster;

import com.datastraw.roster.domain.Employee;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.Map;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EmployeeControllerIT extends BaseIntegrationTest {

    @Test
    void adminListsAllEmployees() throws Exception {
        String token = login("admin@datastraw.test", "Admin@123");

        mockMvc.perform(get("/api/v1/employees").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(30));
    }

    @Test
    void podLeadSeesOnlyOwnPod() throws Exception {
        String token = login("lead1@datastraw.test", "Lead@123");

        mockMvc.perform(get("/api/v1/employees").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(6))
                .andExpect(jsonPath("$[*].podName", everyItem(is("Alpha"))));
    }

    @Test
    void employeeSeesOnlySelf() throws Exception {
        String token = login("emp1@datastraw.test", "Emp@123");
        Employee self = employeeByEmail("emp1@datastraw.test");

        mockMvc.perform(get("/api/v1/employees").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(self.getId()));
    }

    @Test
    void employeeCannotReadAnotherEmployee() throws Exception {
        String token = login("emp1@datastraw.test", "Emp@123");
        Employee other = employeeByEmail("emp2@datastraw.test");

        mockMvc.perform(get("/api/v1/employees/" + other.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void employeeCannotCreateEmployee() throws Exception {
        String token = login("emp1@datastraw.test", "Emp@123");
        String body = objectMapper.writeValueAsString(Map.of(
                "email", "new.emp@datastraw.test",
                "password", "NewEmp@123",
                "name", "New Employee",
                "podId", 1));

        mockMvc.perform(post("/api/v1/employees")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void missingEmployeeReturns404() throws Exception {
        String token = login("admin@datastraw.test", "Admin@123");

        mockMvc.perform(get("/api/v1/employees/99999").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void invalidEmployeePayloadReturns400() throws Exception {
        String token = login("admin@datastraw.test", "Admin@123");
        String body = objectMapper.writeValueAsString(Map.of(
                "email", "not-an-email",
                "password", "short",
                "name", "",
                "podId", 1));

        mockMvc.perform(post("/api/v1/employees")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists())
                .andExpect(jsonPath("$.fieldErrors.name").exists());
    }

    @Test
    void adminSoftDeletesEmployee() throws Exception {
        String token = login("admin@datastraw.test", "Admin@123");
        Employee employee = employeeByEmail("emp30@datastraw.test");

        mockMvc.perform(delete("/api/v1/employees/" + employee.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/employees/" + employee.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        assertThat(employee.isActive()).isFalse();
        assertThat(employee.getUser().isActive()).isFalse();
    }
}
