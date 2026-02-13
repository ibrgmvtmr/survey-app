package com.surveyapp.dto.response;

import com.surveyapp.entity.QuestionType;

import java.util.List;

public record QuestionResponse(
        Long id,
        String text,
        QuestionType type,
        boolean required,
        int sortOrder,
        List<OptionResponse> options
) {}
