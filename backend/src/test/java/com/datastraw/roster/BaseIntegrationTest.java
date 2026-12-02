package com.datastraw.roster;

import com.datastraw.roster.domain.Employee;
import com.datastraw.roster.dto.LoginRequest;
import com.datastraw.roster.repository.AppUserRepository;
import com.datastraw.roster.repository.EmployeeRepository;
import com.datastraw.roster.security.JwtService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public abstract class BaseIntegrationTest {
    static {
        TestDatabase.ensure();
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected JwtService jwtService;

    @Autowired
    protected AppUserRepository userRepository;

    @Autowired
    protected EmployeeRepository employeeRepository;

    protected String login(String email, String password) throws Exception {
        return objectMapper.readTree(loginResponse(email, password)).get("accessToken").asText();
    }

    protected String refreshToken(String email, String password) throws Exception {
        return objectMapper.readTree(loginResponse(email, password)).get("refreshToken").asText();
    }

    protected JsonNode loginJson(String email, String password) throws Exception {
        return objectMapper.readTree(loginResponse(email, password));
    }

    private String loginResponse(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, password))))
                .andExpect(status().isOk())
                .andReturn();
        return result.getResponse().getContentAsString();
    }

    protected Employee employeeByEmail(String email) {
        return employeeRepository.findByUserId(
                        userRepository.findByEmailIgnoreCase(email).orElseThrow().getId())
                .orElseThrow();
    }
}
