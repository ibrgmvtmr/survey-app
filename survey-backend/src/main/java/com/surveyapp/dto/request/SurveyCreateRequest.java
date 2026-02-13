package com.surveyapp.dto.request;

import com.surveyapp.entity.SurveyType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SurveyCreateRequest(
        @NotBlank @Size(max = 255) String title,
        @Size(max = 2000) String description,
        SurveyType surveyType
) {}
