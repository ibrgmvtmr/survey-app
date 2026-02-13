package com.surveyapp.controller;

import com.surveyapp.dto.request.*;
import com.surveyapp.dto.response.QuestionResponse;
import com.surveyapp.dto.response.SurveyDetailResponse;
import com.surveyapp.dto.response.SurveyListResponse;
import com.surveyapp.entity.SurveyStatus;
import com.surveyapp.service.SurveyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/surveys")
@Tag(name = "Admin Survey Management")
@RequiredArgsConstructor
public class AdminSurveyController {

    private final SurveyService surveyService;

    @GetMapping
    @Operation(summary = "List all surveys (admin)")
    public Page<SurveyListResponse> list(
            @RequestParam(required = false) SurveyStatus status,
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return surveyService.listForAdmin(status, pageable);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new survey")
    public SurveyDetailResponse create(
            @Valid @RequestBody SurveyCreateRequest dto,
            @AuthenticationPrincipal UserDetails user) {
        return surveyService.create(dto, user.getUsername());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get survey details (with questions)")
    public SurveyDetailResponse get(@PathVariable Long id) {
        return surveyService.getDetailView(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update survey title/description")
    public SurveyDetailResponse update(
            @PathVariable Long id,
            @Valid @RequestBody SurveyUpdateRequest dto) {
        return surveyService.update(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a survey")
    public void delete(@PathVariable Long id) {
        surveyService.delete(id);
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Change survey status (DRAFT/PUBLISHED/ARCHIVED)")
    public SurveyListResponse changeStatus(
            @PathVariable Long id,
            @Valid @RequestBody StatusChangeRequest dto) {
        return surveyService.changeStatus(id, dto);
    }

    // ---- Questions ----

    @PostMapping("/{id}/questions")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a question to a survey")
    public QuestionResponse addQuestion(
            @PathVariable Long id,
            @Valid @RequestBody QuestionCreateRequest dto) {
        return surveyService.addQuestion(id, dto);
    }

    @PutMapping("/{surveyId}/questions/{questionId}")
    @Operation(summary = "Update a question")
    public QuestionResponse updateQuestion(
            @PathVariable Long surveyId,
            @PathVariable Long questionId,
            @Valid @RequestBody QuestionUpdateRequest dto) {
        return surveyService.updateQuestion(surveyId, questionId, dto);
    }

    @DeleteMapping("/{surveyId}/questions/{questionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a question from a survey")
    public void deleteQuestion(
            @PathVariable Long surveyId,
            @PathVariable Long questionId) {
        surveyService.deleteQuestion(surveyId, questionId);
    }

    @PutMapping("/{id}/questions/reorder")
    @Operation(summary = "Reorder questions within a survey")
    public List<QuestionResponse> reorderQuestions(
            @PathVariable Long id,
            @Valid @RequestBody ReorderRequest dto) {
        return surveyService.reorderQuestions(id, dto);
    }
}
