package com.surveyapp.dto.response;

import java.util.List;

public record SurveyResultResponse(
        Long surveyId,
        String surveyTitle,
        long totalSubmissions,
        List<QuestionResultResponse> questions
) {}
