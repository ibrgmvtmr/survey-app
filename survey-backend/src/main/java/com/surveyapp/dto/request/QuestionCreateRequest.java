package com.surveyapp.dto.request;

import com.surveyapp.entity.QuestionType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record QuestionCreateRequest(
        @NotBlank @Size(max = 1000) String text,
        @NotNull QuestionType type,
        boolean required,
        int sortOrder,
        @Valid List<OptionRequest> options
) {}
