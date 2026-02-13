package com.surveyapp.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.surveyapp.dto.request.*;
import com.surveyapp.entity.QuestionType;
import com.surveyapp.entity.SurveyStatus;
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
class SurveyControllerIT {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    private String adminToken;
    private String userToken;
    private Long publishedSurveyId;
    private Long questionId;

    @BeforeEach
    void setUp() throws Exception {
        // Login as admin
        var loginReq = new LoginRequest("admin", "admin123");
        String resp = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andReturn().getResponse().getContentAsString();
        adminToken = objectMapper.readTree(resp).get("token").asText();

        // Register a user
        var regReq = new RegisterRequest("testuser", "test@test.com", "password123");
        resp = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(regReq)))
                .andReturn().getResponse().getContentAsString();
        userToken = objectMapper.readTree(resp).get("token").asText();

        // Create and publish a survey with a question
        var createReq = new SurveyCreateRequest("Published Survey", "Take this!", null);
        MvcResult createResult = mockMvc.perform(post("/api/admin/surveys")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andReturn();
        publishedSurveyId = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .get("id").asLong();

        var qReq = new QuestionCreateRequest("Rate us?", QuestionType.SINGLE_CHOICE, true, 0,
                List.of(new OptionRequest(null, "Good", 0, false), new OptionRequest(null, "Bad", 1, false)));
        mockMvc.perform(post("/api/admin/surveys/" + publishedSurveyId + "/questions")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(qReq)));

        // Publish
        var statusReq = new StatusChangeRequest(SurveyStatus.PUBLISHED);
        mockMvc.perform(patch("/api/admin/surveys/" + publishedSurveyId + "/status")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(statusReq)));

        // Read the question ID from the survey detail (IDs are populated after flush)
        MvcResult detailResult = mockMvc.perform(get("/api/admin/surveys/" + publishedSurveyId)
                        .header("Authorization", "Bearer " + adminToken))
                .andReturn();
        questionId = objectMapper.readTree(detailResult.getResponse().getContentAsString())
                .get("questions").get(0).get("id").asLong();
    }

    @Test
    void listPublished_returnsOnlyPublished() throws Exception {
        // Create another survey (stays DRAFT)
        var req = new SurveyCreateRequest("Draft Survey", null, null);
        mockMvc.perform(post("/api/admin/surveys")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)));

        mockMvc.perform(get("/api/surveys")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Published Survey"));
    }

    @Test
    void getSurvey_includesQuestions() throws Exception {
        mockMvc.perform(get("/api/surveys/" + publishedSurveyId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Published Survey"))
                .andExpect(jsonPath("$.questions.length()").value(1))
                .andExpect(jsonPath("$.questions[0].options.length()").value(2))
                .andExpect(jsonPath("$.alreadySubmitted").value(false));
    }

    @Test
    void submitSurvey_success() throws Exception {
        // Get options
        MvcResult surveyResult = mockMvc.perform(get("/api/surveys/" + publishedSurveyId)
                        .header("Authorization", "Bearer " + userToken))
                .andReturn();
        Long optionId = objectMapper.readTree(surveyResult.getResponse().getContentAsString())
                .get("questions").get(0).get("options").get(0).get("id").asLong();

        var submission = new SubmissionCreateRequest(
                List.of(new AnswerRequest(questionId, null, List.of(optionId))));

        mockMvc.perform(post("/api/surveys/" + publishedSurveyId + "/submissions")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(submission)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.surveyTitle").value("Published Survey"));
    }

    @Test
    void submitSurvey_duplicate_returns409() throws Exception {
        // Get options
        MvcResult surveyResult = mockMvc.perform(get("/api/surveys/" + publishedSurveyId)
                        .header("Authorization", "Bearer " + userToken))
                .andReturn();
        Long optionId = objectMapper.readTree(surveyResult.getResponse().getContentAsString())
                .get("questions").get(0).get("options").get(0).get("id").asLong();

        var submission = new SubmissionCreateRequest(
                List.of(new AnswerRequest(questionId, null, List.of(optionId))));

        // First submission
        mockMvc.perform(post("/api/surveys/" + publishedSurveyId + "/submissions")
                .header("Authorization", "Bearer " + userToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(submission)));

        // Duplicate submission
        mockMvc.perform(post("/api/surveys/" + publishedSurveyId + "/submissions")
                        .header("Authorization", "Bearer " + userToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(submission)))
                .andExpect(status().isConflict());
    }

    @Test
    void mySubmissions_returnsUserHistory() throws Exception {
        mockMvc.perform(get("/api/my-submissions")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void surveyEndpoints_withoutAuth_returns401() throws Exception {
        mockMvc.perform(get("/api/surveys"))
                .andExpect(status().isUnauthorized());
    }
}
