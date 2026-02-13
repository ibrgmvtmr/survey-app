package com.surveyapp.dto.response;

public record OptionResultResponse(
        Long optionId,
        String optionText,
        long count,
        double percentage
) {}
