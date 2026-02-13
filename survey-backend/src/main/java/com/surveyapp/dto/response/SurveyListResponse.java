package com.surveyapp.dto.response;

import com.surveyapp.entity.SurveyStatus;
import com.surveyapp.entity.SurveyType;

import java.time.Instant;

public record SurveyListResponse(
        Long id,
        String title,
        String description,
        SurveyType surveyType,
        SurveyStatus status,
        int questionCount,
        long submissionCount,
        Instant createdAt,
        Instant updatedAt
) {}
