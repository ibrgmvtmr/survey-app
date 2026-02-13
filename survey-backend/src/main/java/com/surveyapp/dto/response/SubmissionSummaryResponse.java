package com.surveyapp.dto.response;

import java.time.Instant;

public record SubmissionSummaryResponse(
        Long id,
        Long surveyId,
        String surveyTitle,
        Instant submittedAt
) {}
