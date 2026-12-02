package com.datastraw.roster;

import com.datastraw.roster.domain.Employee;
import com.datastraw.roster.domain.Pod;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PodIdorIT extends Phase4TestSupport {

    @Test
    void podLeadCanReadOwnPodAndIsForbiddenFromAnotherPod() throws Exception {
        Pod alpha = podRepository.findByName("Alpha").orElseThrow();
        Pod beta = podRepository.findByName("Beta").orElseThrow();
        String lead1 = login("lead1@datastraw.test", "Lead@123");
        String lead2 = login("lead2@datastraw.test", "Lead@123");

        mockMvc.perform(get("/api/v1/rosters/2027/5/pods/" + alpha.getId())
                        .header("Authorization", "Bearer " + lead1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.podName").value("Alpha"));

        mockMvc.perform(get("/api/v1/rosters/2027/5/pods/" + beta.getId())
                        .header("Authorization", "Bearer " + lead1))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        mockMvc.perform(get("/api/v1/rosters/2027/5/pods/" + beta.getId())
                        .header("Authorization", "Bearer " + lead2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.podName").value("Beta"));
    }

    @Test
    void employeeCanReadOwnPodOnly() throws Exception {
        Pod alpha = podRepository.findByName("Alpha").orElseThrow();
        Pod beta = podRepository.findByName("Beta").orElseThrow();
        Employee first = employeeByEmail("emp1@datastraw.test");
        Employee second = employeeByEmail("emp2@datastraw.test");
        String emp1 = login("emp1@datastraw.test", "Emp@123");
        String emp2 = login("emp2@datastraw.test", "Emp@123");

        mockMvc.perform(get("/api/v1/rosters/2027/5/pods/" + alpha.getId())
                        .header("Authorization", "Bearer " + emp1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.podName").value(first.getPod().getName()));

        mockMvc.perform(get("/api/v1/rosters/2027/5/pods/" + beta.getId())
                        .header("Authorization", "Bearer " + emp1))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/rosters/2027/5/pods/" + beta.getId())
                        .header("Authorization", "Bearer " + emp2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.podName").value(second.getPod().getName()));
    }

    @Test
    void adminCanReadAnyPodAndMissingPodIs404() throws Exception {
        Pod alpha = podRepository.findByName("Alpha").orElseThrow();
        Pod beta = podRepository.findByName("Beta").orElseThrow();
        String admin = adminToken();

        mockMvc.perform(get("/api/v1/rosters/2027/5/pods/" + alpha.getId())
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/rosters/2027/5/pods/" + beta.getId())
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/rosters/2027/5/pods/999999")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void podViewEntriesStayInsideTheRequestedPod() throws Exception {
        generate(2027, 5);
        Pod alpha = podRepository.findByName("Alpha").orElseThrow();
        String admin = adminToken();

        String response = mockMvc.perform(get("/api/v1/rosters/2027/5/pods/" + alpha.getId())
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        var json = objectMapper.readTree(response);
        for (var entry : array(json.get("entries"))) {
            if (entry.get("podId").asLong() != alpha.getId()) {
                throw new AssertionError("Pod view leaked an entry from pod "
                        + entry.get("podName").asText());
            }
        }
    }
}
