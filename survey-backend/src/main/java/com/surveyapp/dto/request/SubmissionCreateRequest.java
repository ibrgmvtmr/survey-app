package com.surveyapp.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record SubmissionCreateRequest(
        @NotEmpty @Valid List<AnswerRequest> answers
) {}
