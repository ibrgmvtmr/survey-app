package com.surveyapp.dto.response;

public record UserResponse(
        Long id,
        String username,
        String email,
        String role
) {}
