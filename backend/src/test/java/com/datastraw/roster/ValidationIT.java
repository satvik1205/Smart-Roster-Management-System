package com.datastraw.roster;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 1 validation contract: invalid payloads are rejected with HTTP 400,
 * code VALIDATION_ERROR, a clear message and per-field errors before any
 * persistence, while valid payloads still succeed. Existing business rules
 * (e.g. INVALID_DATE_RANGE, INVALID_OPERATING_RULES) remain untouched.
 */
class ValidationIT extends BaseIntegrationTest {

    private String adminToken() throws Exception {
        return login("admin@datastraw.test", "Admin@123");
    }

    private Map<String, Object> validEmployeeBody() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("email", "new.emp@datastraw.test");
        body.put("password", "Valid@123");
        body.put("name", "New Employee");
        body.put("podId", 1);
        return body;
    }

    @Test
    void validEmployeeIsCreated() throws Exception {
        mockMvc.perform(post("/api/v1/employees")
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validEmployeeBody())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("new.emp@datastraw.test"));
    }

    @Test
    void whitespaceOnlyNameIsRejected() throws Exception {
        Map<String, Object> body = validEmployeeBody();
        body.put("name", "   ");

        mockMvc.perform(post("/api/v1/employees")
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").isString())
                .andExpect(jsonPath("$.fieldErrors.name").exists());
    }

    @Test
    void emailLengthIsRejected() throws Exception {
        Map<String, Object> body = validEmployeeBody();
        body.put("email", "a".repeat(200) + "@datastraw.test");

        mockMvc.perform(post("/api/v1/employees")
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.email").exists());
    }

    @Test
    void passwordMustIncludeUppercaseLowercaseNumberAndSpecial() throws Exception {
        assertPasswordRejected("alllowercase1!");   // no uppercase
        assertPasswordRejected("ALLUPPERCASE1!");   // no lowercase
        assertPasswordRejected("NoNumberHere!");    // no digit
        assertPasswordRejected("NoSpecial123");     // no special
        assertPasswordRejected("Sh0rt!");           // too short
        assertPasswordRejected("a".repeat(101));    // too long
    }

    private void assertPasswordRejected(String password) throws Exception {
        Map<String, Object> body = validEmployeeBody();
        body.put("password", password);

        mockMvc.perform(post("/api/v1/employees")
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void assignmentRequiresPositiveIds() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("employeeId", 0);
        body.put("brandId", 1);
        body.put("processId", 1);

        mockMvc.perform(post("/api/v1/assignments")
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.employeeId").exists());
    }

    @Test
    void assignmentRequiresAllIds() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("employeeId", 1);

        mockMvc.perform(post("/api/v1/assignments")
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.brandId").exists())
                .andExpect(jsonPath("$.fieldErrors.processId").exists());
    }

    @Test
    void operatingRulesRejectNullProcessRuleElement() throws Exception {
        String json = "{\"calendarType\":\"DAYS_365\",\"processRules\":[null]}";

        mockMvc.perform(put("/api/v1/brands/1/operating-rules")
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void operatingRulesRejectOutOfRangeMinHeadcount() throws Exception {
        String json = "{\"calendarType\":\"DAYS_365\",\"processRules\":"
                + "[{\"processId\":1,\"minHeadcount\":1000}]}";

        mockMvc.perform(put("/api/v1/brands/1/operating-rules")
                        .header("Authorization", "Bearer " + adminToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void loginRejectsBlankAndMalformedFields() throws Exception {
        String blankEmail = "{\"email\":\"   \",\"password\":\"x\"}";
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(blankEmail))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.email").exists());

        String malformedEmail = "{\"email\":\"not-an-email\",\"password\":\"x\"}";
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(malformedEmail))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.email").exists());

        String blankPassword = "{\"email\":\"admin@datastraw.test\",\"password\":\"   \"}";
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(blankPassword))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void loginDoesNotEnforcePasswordComplexity() throws Exception {
        // Existing demo credentials are shorter than the new-password policy;
        // login must still validate shape only and let authentication decide.
        String body = "{\"email\":\"emp1@datastraw.test\",\"password\":\"Emp@123\"}";
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
    }
}
