package com.ledge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FoundationSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void registrationCompanyCreationRefreshRotationAndCrossCompanyIsolation() throws Exception {
        // 1. Register user A
        MvcResult regA = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "owner.a@example.in",
                                  "fullName": "Owner A",
                                  "password": "StrongPassword123!"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode jsonA = objectMapper.readTree(regA.getResponse().getContentAsString());
        String tokenA = jsonA.get("accessToken").asText();
        String refreshA = jsonA.get("refreshToken").asText();
        assertThat(tokenA).isNotBlank();

        // 2. Refresh token rotation invalidates old refresh token
        MvcResult refRes = mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshA + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String newRefreshA = objectMapper.readTree(refRes.getResponse().getContentAsString()).get("refreshToken").asText();
        assertThat(newRefreshA).isNotEqualTo(refreshA);

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshA + "\"}"))
                .andExpect(status().isUnauthorized());

        // 3. Create Company A
        MvcResult compRes = mockMvc.perform(post("/api/v1/companies")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "code": "COMP_A",
                                  "name": "Shree Ganesh Traders Pvt Ltd",
                                  "stateName": "Maharashtra",
                                  "stateCode": "27",
                                  "gstin": "27AABCS1429B1ZS",
                                  "pan": "AABCS1429B"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long companyAId = objectMapper.readTree(compRes.getResponse().getContentAsString()).get("id").asLong();

        // 4. Register user B and ensure User B cannot access Company A
        MvcResult regB = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "outsider.b@example.in",
                                  "fullName": "User B",
                                  "password": "StrongPassword123!"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String tokenB = objectMapper.readTree(regB.getResponse().getContentAsString()).get("accessToken").asText();

        mockMvc.perform(get("/api/v1/companies/current")
                        .header("Authorization", "Bearer " + tokenB)
                        .header("X-Company-Id", companyAId))
                .andExpect(status().isForbidden());

        // 5. User A can access Company A branches & financial years & audit logs
        mockMvc.perform(get("/api/v1/companies/current/branches")
                        .header("Authorization", "Bearer " + tokenA)
                        .header("X-Company-Id", companyAId))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/admin/audit-logs")
                        .header("Authorization", "Bearer " + tokenA)
                        .header("X-Company-Id", companyAId))
                .andExpect(status().isOk());

        // 6. Public liveness endpoints require no authentication
        mockMvc.perform(get("/heath"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/health"))
                .andExpect(status().isOk());
    }
}
