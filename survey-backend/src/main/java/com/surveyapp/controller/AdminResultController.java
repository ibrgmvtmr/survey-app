package com.surveyapp.controller;

import com.surveyapp.dto.response.SubmissionResponse;
import com.surveyapp.dto.response.SurveyResultResponse;
import com.surveyapp.service.ResultService;
import com.surveyapp.service.SubmissionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;

@RestController
@RequestMapping("/api/admin/surveys/{surveyId}/results")
@Tag(name = "Admin Results")
@RequiredArgsConstructor
public class AdminResultController {

    private final ResultService resultService;
    private final SubmissionService submissionService;

    @GetMapping
    @Operation(summary = "Get aggregated survey results")
    public SurveyResultResponse getResults(@PathVariable Long surveyId) {
        return resultService.getSurveyResults(surveyId);
    }

    @GetMapping("/submissions")
    @Operation(summary = "List individual submissions for a survey")
    public Page<SubmissionResponse> getSubmissions(
            @PathVariable Long surveyId,
            @PageableDefault(size = 20) Pageable pageable) {
        return submissionService.getSubmissionsBySurvey(surveyId, pageable);
    }

    @GetMapping("/submissions/{submissionId}")
    @Operation(summary = "Get single submission details with answers")
    public SubmissionResponse getSubmission(
            @PathVariable Long surveyId,
            @PathVariable Long submissionId) {
        return submissionService.getSubmissionById(surveyId, submissionId);
    }

    @GetMapping("/export")
    @Operation(summary = "Export survey results as CSV")
    public void exportCsv(@PathVariable Long surveyId, HttpServletResponse response)
            throws IOException {
        response.setContentType("text/csv");
        response.setHeader("Content-Disposition",
                "attachment; filename=survey-" + surveyId + "-results.csv");
        resultService.exportCsv(surveyId, response.getWriter());
    }
}
