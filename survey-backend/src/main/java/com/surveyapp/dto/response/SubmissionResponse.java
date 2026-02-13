package com.surveyapp.dto.response;

import java.time.Instant;
import java.util.List;

public record SubmissionResponse(
        Long id,
        Long surveyId,
        String surveyTitle,
        String username,
        String userEmail,
        Instant submittedAt,
        Integer score,
        Integer maxScore,
        List<AnswerResponse> answers
) {}
