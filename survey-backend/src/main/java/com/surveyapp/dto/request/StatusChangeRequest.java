package com.surveyapp.dto.request;

import com.surveyapp.entity.SurveyStatus;
import jakarta.validation.constraints.NotNull;

public record StatusChangeRequest(
        @NotNull SurveyStatus status
) {}
