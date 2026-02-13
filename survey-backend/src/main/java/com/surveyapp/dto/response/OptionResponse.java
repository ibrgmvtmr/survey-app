package com.surveyapp.dto.response;

public record OptionResponse(
        Long id,
        String text,
        int sortOrder,
        boolean correct
) {}
