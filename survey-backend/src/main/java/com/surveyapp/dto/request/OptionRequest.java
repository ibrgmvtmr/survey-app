package com.surveyapp.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OptionRequest(
        Long id,
        @NotBlank @Size(max = 500) String text,
        int sortOrder,
        boolean correct
) {}
