package com.surveyapp.controller;

import com.surveyapp.dto.request.SubmissionCreateRequest;
import com.surveyapp.dto.response.SubmissionResponse;
import com.surveyapp.dto.response.SubmissionSummaryResponse;
import com.surveyapp.dto.response.SurveyListResponse;
import com.surveyapp.dto.response.SurveyTakeResponse;
import com.surveyapp.service.SubmissionService;
import com.surveyapp.service.SurveyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@Tag(name = "User Surveys")
@RequiredArgsConstructor
public class SurveyController {

    private final SurveyService surveyService;
    private final SubmissionService submissionService;

    @GetMapping("/surveys")
    @Operation(summary = "List published surveys")
    public Page<SurveyListResponse> listPublished(
            @RequestParam(defaultValue = "") String search,
            @PageableDefault(size = 10) Pageable pageable) {
        return surveyService.listPublished(search, pageable);
    }

    @GetMapping("/surveys/{id}")
    @Operation(summary = "Get a survey for taking")
    public SurveyTakeResponse get(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails user) {
        return surveyService.getTakeView(id, user.getUsername());
    }

    @GetMapping("/surveys/{id}/my-submission")
    @Operation(summary = "Get current user's submission for a survey")
    public ResponseEntity<SubmissionResponse> mySubmission(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails user) {
        return submissionService.findByUserAndSurvey(user.getUsername(), id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/surveys/{id}/submissions")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Submit answers for a survey")
    public SubmissionResponse submit(
            @PathVariable Long id,
            @Valid @RequestBody SubmissionCreateRequest dto,
            @AuthenticationPrincipal UserDetails user) {
        return submissionService.submit(id, user.getUsername(), dto);
    }

    @GetMapping("/my-submissions")
    @Operation(summary = "List current user's submission history")
    public Page<SubmissionSummaryResponse> mySubmissions(
            @AuthenticationPrincipal UserDetails user,
            @PageableDefault(size = 10) Pageable pageable) {
        return submissionService.getMySubmissions(user.getUsername(), pageable);
    }
}
