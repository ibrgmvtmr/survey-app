package com.surveyapp.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.surveyapp.dto.request.*;
import com.surveyapp.entity.QuestionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class AdminSurveyControllerIT {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        var loginReq = new LoginRequest("admin", "admin123");
        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andReturn().getResponse().getContentAsString();
        adminToken = objectMapper.readTree(response).get("token").asText();
    }

    @Test
    void createSurvey_returns201() throws Exception {
        var request = new SurveyCreateRequest("Test Survey", "A description", null);

        mockMvc.perform(post("/api/admin/surveys")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Test Survey"))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void createSurvey_asRegularUser_returns403() throws Exception {
        // Register a regular user
        var regReq = new RegisterRequest("user1", "user1@test.com", "password123");
        String response = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(regReq)))
                .andReturn().getResponse().getContentAsString();
        String userToken = objectMapper.readTree(response).get("token").asText();

        var request = new SurveyCreateRequest("Test", "Desc", null);

        mockMvc.perform(post("/api/admin/surveys")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void addQuestionAndPublish_fullLifecycle() throws Exception {
        // 1. Create survey
        var createReq = new SurveyCreateRequest("Lifecycle Survey", null, null);
        MvcResult createResult = mockMvc.perform(post("/api/admin/surveys")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andReturn();

        Long surveyId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .get("id").asLong();

        // 2. Try to publish with no questions — should fail
        var statusReq = new StatusChangeRequest(com.surveyapp.entity.SurveyStatus.PUBLISHED);
        mockMvc.perform(patch("/api/admin/surveys/" + surveyId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(statusReq)))
                .andExpect(status().isBadRequest());

        // 3. Add a question
        var questionReq = new QuestionCreateRequest(
                "What is your favorite color?",
                QuestionType.SINGLE_CHOICE,
                true, 0,
                List.of(
                        new OptionRequest(null, "Red", 0, false),
                        new OptionRequest(null, "Blue", 1, false),
                        new OptionRequest(null, "Green", 2, false)
                ));

        mockMvc.perform(post("/api/admin/surveys/" + surveyId + "/questions")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(questionReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.text").value("What is your favorite color?"))
                .andExpect(jsonPath("$.options.length()").value(3));

        // 4. Now publish — should succeed
        mockMvc.perform(patch("/api/admin/surveys/" + surveyId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(statusReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
    }

    @Test
    void listSurveys_pagination() throws Exception {
        // Create 3 surveys
        for (int i = 1; i <= 3; i++) {
            var req = new SurveyCreateRequest("Survey " + i, null, null);
            mockMvc.perform(post("/api/admin/surveys")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isCreated());
        }

        mockMvc.perform(get("/api/admin/surveys")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test
    void deleteSurvey_returns204() throws Exception {
        var req = new SurveyCreateRequest("To Delete", null, null);
        MvcResult result = mockMvc.perform(post("/api/admin/surveys")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andReturn();

        Long id = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(delete("/api/admin/surveys/" + id)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/admin/surveys/" + id)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());
    }
}
