package com.surveyapp.dto.response;

import com.surveyapp.entity.QuestionType;

import java.util.List;

public record QuestionResultResponse(
        Long questionId,
        String questionText,
        QuestionType questionType,
        List<OptionResultResponse> optionResults,
        List<String> textResponses,
        long totalTextResponses
) {}
