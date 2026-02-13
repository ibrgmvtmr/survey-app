package com.surveyapp.dto.response;

import java.util.List;

public record SurveyTakeResponse(
        Long id,
        String title,
        String description,
        List<QuestionResponse> questions,
        boolean alreadySubmitted
) {}
