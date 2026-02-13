package com.surveyapp.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SurveyUpdateRequest(
        @NotBlank @Size(max = 255) String title,
        @Size(max = 2000) String description
) {}
