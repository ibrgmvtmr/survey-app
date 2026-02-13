package com.surveyapp.dto.response;

import java.util.Map;

public record ErrorResponse(
        int status,
        String message,
        Map<String, String> fieldErrors
) {
    public ErrorResponse(int status, String message) {
        this(status, message, null);
    }
}
