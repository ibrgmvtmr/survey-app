package com.surveyapp.dto.response;

import com.surveyapp.entity.SurveyStatus;
import com.surveyapp.entity.SurveyType;

import java.time.Instant;
import java.util.List;

public record SurveyDetailResponse(
        Long id,
        String title,
        String description,
        SurveyType surveyType,
        SurveyStatus status,
        List<QuestionResponse> questions,
        Instant createdAt,
        Instant updatedAt
) {}
