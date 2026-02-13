package com.surveyapp.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.List;

public record AnswerRequest(
        @NotNull Long questionId,
        String textValue,
        List<Long> selectedOptionIds
) {}
