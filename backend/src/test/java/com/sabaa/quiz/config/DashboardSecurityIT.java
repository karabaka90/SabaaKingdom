package com.sabaa.quiz.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class DashboardSecurityIT {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void getDashboard_withoutAuth_returns401() throws Exception {
        mockMvc.perform(get("/api/dashboard")).andExpect(status().isUnauthorized());
    }

    @Test
    void postDashboardClaims_withoutAuth_isAllowed() throws Exception {
        mockMvc.perform(
                        post("/api/dashboard/claims")
                                .contentType("application/json")
                                .content("{\"sessionId\":\"x\",\"playerId\":\"p\",\"playerName\":\"n\",\"questionId\":\"q\",\"questionText\":\"t\",\"userSelectedAnswer\":\"a\",\"siteCorrectAnswer\":\"b\",\"otherChoices\":[],\"message\":\"m\"}")
                )
                .andExpect(status().isBadRequest());
    }

    @Test
    void getDashboard_withWrongBasicAuth_returns401() throws Exception {
        mockMvc.perform(get("/api/dashboard").header("Authorization", "Basic " + java.util.Base64.getEncoder().encodeToString("admin:wrong".getBytes())))
                .andExpect(status().isUnauthorized());
    }
}
