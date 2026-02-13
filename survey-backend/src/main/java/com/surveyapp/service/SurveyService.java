package com.surveyapp.service;

import com.surveyapp.dto.request.*;
import com.surveyapp.dto.response.QuestionResponse;
import com.surveyapp.dto.response.SurveyDetailResponse;
import com.surveyapp.dto.response.SurveyListResponse;
import com.surveyapp.dto.response.SurveyTakeResponse;
import com.surveyapp.entity.*;
import com.surveyapp.exception.ResourceNotFoundException;
import com.surveyapp.exception.ValidationException;
import com.surveyapp.mapper.QuestionMapper;
import com.surveyapp.mapper.SurveyMapper;
import com.surveyapp.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SurveyService {

    private final SurveyRepository surveyRepository;
    private final QuestionRepository questionRepository;
    private final OptionRepository optionRepository;
    private final UserRepository userRepository;
    private final SubmissionRepository submissionRepository;
    private final SurveyMapper surveyMapper;
    private final QuestionMapper questionMapper;

    public Page<SurveyListResponse> listForAdmin(SurveyStatus status, Pageable pageable) {
        Page<Survey> page;
        if (status != null) {
            page = surveyRepository.findByStatus(status, pageable);
        } else {
            page = surveyRepository.findAll(pageable);
        }
        return page.map(s -> {
            SurveyListResponse resp = surveyMapper.toListResponse(s);
            long count = submissionRepository.countBySurveyId(s.getId());
            return new SurveyListResponse(resp.id(), resp.title(), resp.description(),
                    s.getSurveyType(), resp.status(), resp.questionCount(), count, resp.createdAt(), resp.updatedAt());
        });
    }

    @Transactional
    public SurveyDetailResponse create(SurveyCreateRequest dto, String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Survey survey = surveyMapper.toEntity(dto);
        survey.setCreatedBy(user);
        return surveyMapper.toDetailResponse(surveyRepository.save(survey));
    }

    public SurveyDetailResponse getDetailView(Long id) {
        Survey survey = surveyRepository.findWithQuestionsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Survey", id));
        return surveyMapper.toDetailResponse(survey);
    }

    @Transactional
    public SurveyDetailResponse update(Long id, SurveyUpdateRequest dto) {
        Survey survey = findOrThrow(id);
        surveyMapper.updateEntity(dto, survey);
        survey.setUpdatedAt(Instant.now());
        return surveyMapper.toDetailResponse(surveyRepository.save(survey));
    }

    @Transactional
    public void delete(Long id) {
        Survey survey = findOrThrow(id);
        surveyRepository.delete(survey);
    }

    @Transactional
    public SurveyListResponse changeStatus(Long id, StatusChangeRequest dto) {
        Survey survey = surveyRepository.findWithQuestionsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Survey", id));

        if (dto.status() == SurveyStatus.PUBLISHED && survey.getQuestions().isEmpty()) {
            throw new ValidationException("Cannot publish a survey with zero questions");
        }

        survey.setStatus(dto.status());
        survey.setUpdatedAt(Instant.now());
        Survey saved = surveyRepository.save(survey);
        SurveyListResponse resp = surveyMapper.toListResponse(saved);
        long count = submissionRepository.countBySurveyId(saved.getId());
        return new SurveyListResponse(resp.id(), resp.title(), resp.description(),
                saved.getSurveyType(), resp.status(), resp.questionCount(), count, resp.createdAt(), resp.updatedAt());
    }

    @Transactional
    public QuestionResponse addQuestion(Long surveyId, QuestionCreateRequest dto) {
        Survey survey = surveyRepository.findWithQuestionsById(surveyId)
                .orElseThrow(() -> new ResourceNotFoundException("Survey", surveyId));
        assertDraft(survey);
        validateQuestionOptions(dto.type(), dto.options());

        Question question = questionMapper.toEntity(dto);
        question.setSurvey(survey);

        if (question.getOptions() != null) {
            question.getOptions().forEach(opt -> opt.setQuestion(question));
        }

        survey.getQuestions().add(question);
        surveyRepository.save(survey);
        surveyRepository.flush();
        return questionMapper.toResponse(question);
    }

    @Transactional
    public QuestionResponse updateQuestion(Long surveyId, Long questionId, QuestionUpdateRequest dto) {
        Survey survey = surveyRepository.findWithQuestionsById(surveyId)
                .orElseThrow(() -> new ResourceNotFoundException("Survey", surveyId));
        assertDraft(survey);

        Question question = questionRepository.findByIdAndSurveyId(questionId, surveyId)
                .orElseThrow(() -> new ResourceNotFoundException("Question", questionId));

        validateQuestionOptions(dto.type(), dto.options());

        question.setText(dto.text());
        question.setType(dto.type());
        question.setRequired(dto.required());
        question.setSortOrder(dto.sortOrder());

        question.getOptions().clear();
        if (dto.options() != null) {
            for (OptionRequest optDto : dto.options()) {
                Option opt = Option.builder()
                        .text(optDto.text())
                        .sortOrder(optDto.sortOrder())
                        .question(question)
                        .build();
                question.getOptions().add(opt);
            }
        }

        questionRepository.save(question);
        return questionMapper.toResponse(question);
    }

    @Transactional
    public void deleteQuestion(Long surveyId, Long questionId) {
        Survey survey = findOrThrow(surveyId);
        assertDraft(survey);

        Question question = questionRepository.findByIdAndSurveyId(questionId, surveyId)
                .orElseThrow(() -> new ResourceNotFoundException("Question", questionId));

        survey.getQuestions().remove(question);
        surveyRepository.save(survey);
    }

    @Transactional
    public List<QuestionResponse> reorderQuestions(Long surveyId, ReorderRequest dto) {
        Survey survey = surveyRepository.findWithQuestionsById(surveyId)
                .orElseThrow(() -> new ResourceNotFoundException("Survey", surveyId));
        assertDraft(survey);

        List<Long> ids = dto.questionIds();
        for (int i = 0; i < ids.size(); i++) {
            final int order = i;
            survey.getQuestions().stream()
                    .filter(q -> q.getId().equals(ids.get(order)))
                    .findFirst()
                    .ifPresent(q -> q.setSortOrder(order));
        }

        surveyRepository.save(survey);
        return questionMapper.toResponseList(
                questionRepository.findBySurveyIdOrderBySortOrderAsc(surveyId));
    }


    public Page<SurveyListResponse> listPublished(String search, Pageable pageable) {
        Page<Survey> page;
        if (search != null && !search.isBlank()) {
            page = surveyRepository.searchByStatusAndTitle(SurveyStatus.PUBLISHED, search, pageable);
        } else {
            page = surveyRepository.findByStatus(SurveyStatus.PUBLISHED, pageable);
        }
        return page.map(s -> {
            SurveyListResponse resp = surveyMapper.toListResponse(s);
            return new SurveyListResponse(resp.id(), resp.title(), resp.description(),
                    s.getSurveyType(), resp.status(), resp.questionCount(), 0, resp.createdAt(), resp.updatedAt());
        });
    }

    public SurveyTakeResponse getTakeView(Long id, String username) {
        Survey survey = surveyRepository.findWithQuestionsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Survey", id));

        if (survey.getStatus() != SurveyStatus.PUBLISHED) {
            throw new ValidationException("Survey is not available");
        }

        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        boolean alreadySubmitted = submissionRepository.existsByUserIdAndSurveyId(user.getId(), id);

        SurveyDetailResponse detail = surveyMapper.toDetailResponse(survey);
        return new SurveyTakeResponse(
                detail.id(), detail.title(), detail.description(),
                detail.questions(), alreadySubmitted);
    }


    private Survey findOrThrow(Long id) {
        return surveyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Survey", id));
    }

    private void assertDraft(Survey survey) {
        if (survey.getStatus() != SurveyStatus.DRAFT) {
            throw new ValidationException("Can only modify questions on DRAFT surveys");
        }
    }

    private void validateQuestionOptions(QuestionType type, List<OptionRequest> options) {
        boolean isChoice = type == QuestionType.SINGLE_CHOICE || type == QuestionType.MULTIPLE_CHOICE;
        if (isChoice && (options == null || options.isEmpty())) {
            throw new ValidationException("Choice questions must have at least one option");
        }
    }
}
