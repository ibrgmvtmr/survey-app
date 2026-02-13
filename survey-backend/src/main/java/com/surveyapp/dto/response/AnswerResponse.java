package com.surveyapp.dto.response;

import java.util.List;

public record AnswerResponse(
        Long questionId,
        String questionText,
        String textValue,
        List<OptionResponse> selectedOptions
) {}
