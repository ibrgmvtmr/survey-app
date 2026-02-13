package com.surveyapp.service;

import com.surveyapp.dto.request.QuestionCreateRequest;
import com.surveyapp.dto.request.OptionRequest;
import com.surveyapp.dto.request.StatusChangeRequest;
import com.surveyapp.dto.request.SurveyCreateRequest;
import com.surveyapp.dto.response.QuestionResponse;
import com.surveyapp.dto.response.SurveyDetailResponse;
import com.surveyapp.dto.response.SurveyListResponse;
import com.surveyapp.entity.*;
import com.surveyapp.exception.ResourceNotFoundException;
import com.surveyapp.exception.ValidationException;
import com.surveyapp.mapper.QuestionMapper;
import com.surveyapp.mapper.SurveyMapper;
import com.surveyapp.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SurveyServiceTest {

    @Mock private SurveyRepository surveyRepository;
    @Mock private QuestionRepository questionRepository;
    @Mock private OptionRepository optionRepository;
    @Mock private UserRepository userRepository;
    @Mock private SubmissionRepository submissionRepository;
    @Mock private SurveyMapper surveyMapper;
    @Mock private QuestionMapper questionMapper;

    @InjectMocks
    private SurveyService surveyService;

    private User admin;
    private Survey draftSurvey;

    @BeforeEach
    void setUp() {
        admin = User.builder().id(1L).username("admin").role(Role.ADMIN).build();
        draftSurvey = Survey.builder()
                .id(1L)
                .title("Test Survey")
                .status(SurveyStatus.DRAFT)
                .createdBy(admin)
                .questions(new LinkedHashSet<>())
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
    }

    @Test
    void create_success() {
        var request = new SurveyCreateRequest("New Survey", "Description", null);
        var response = new SurveyDetailResponse(1L, "New Survey", "Description",
                SurveyType.SURVEY, SurveyStatus.DRAFT, List.of(), Instant.now(), Instant.now());

        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(admin));
        when(surveyMapper.toEntity(request)).thenReturn(draftSurvey);
        when(surveyRepository.save(any())).thenReturn(draftSurvey);
        when(surveyMapper.toDetailResponse(draftSurvey)).thenReturn(response);

        SurveyDetailResponse result = surveyService.create(request, "admin");

        assertThat(result.title()).isEqualTo("New Survey");
        verify(surveyRepository).save(any());
    }

    @Test
    void changeStatus_publishWithNoQuestions_throws() {
        var request = new StatusChangeRequest(SurveyStatus.PUBLISHED);
        when(surveyRepository.findWithQuestionsById(1L)).thenReturn(Optional.of(draftSurvey));

        assertThatThrownBy(() -> surveyService.changeStatus(1L, request))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("zero questions");
    }

    @Test
    void changeStatus_publishWithQuestions_succeeds() {
        Question q = Question.builder().id(1L).text("Q1").type(QuestionType.FREE_TEXT).build();
        draftSurvey.getQuestions().add(q);

        var request = new StatusChangeRequest(SurveyStatus.PUBLISHED);
        var listResponse = new SurveyListResponse(1L, "Test", null,
                SurveyType.SURVEY, SurveyStatus.PUBLISHED, 1, 0, Instant.now(), Instant.now());

        when(surveyRepository.findWithQuestionsById(1L)).thenReturn(Optional.of(draftSurvey));
        when(surveyRepository.save(any())).thenReturn(draftSurvey);
        when(surveyMapper.toListResponse(any())).thenReturn(listResponse);
        when(submissionRepository.countBySurveyId(1L)).thenReturn(0L);

        SurveyListResponse result = surveyService.changeStatus(1L, request);
        assertThat(result.status()).isEqualTo(SurveyStatus.PUBLISHED);
    }

    @Test
    void addQuestion_toPublishedSurvey_throws() {
        draftSurvey.setStatus(SurveyStatus.PUBLISHED);
        var request = new QuestionCreateRequest("Q1", QuestionType.FREE_TEXT, true, 0, null);
        when(surveyRepository.findWithQuestionsById(1L)).thenReturn(Optional.of(draftSurvey));

        assertThatThrownBy(() -> surveyService.addQuestion(1L, request))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("DRAFT");
    }

    @Test
    void addQuestion_choiceWithoutOptions_throws() {
        var request = new QuestionCreateRequest("Q1", QuestionType.SINGLE_CHOICE, true, 0, List.of());
        when(surveyRepository.findWithQuestionsById(1L)).thenReturn(Optional.of(draftSurvey));

        assertThatThrownBy(() -> surveyService.addQuestion(1L, request))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("at least one option");
    }

    @Test
    void addQuestion_freeText_success() {
        var request = new QuestionCreateRequest("Q1", QuestionType.FREE_TEXT, true, 0, null);
        var question = Question.builder().id(1L).text("Q1").type(QuestionType.FREE_TEXT)
                .options(new ArrayList<>()).build();
        var qResponse = new QuestionResponse(1L, "Q1", QuestionType.FREE_TEXT, true, 0, List.of());

        when(surveyRepository.findWithQuestionsById(1L)).thenReturn(Optional.of(draftSurvey));
        when(questionMapper.toEntity(request)).thenReturn(question);
        when(surveyRepository.save(any())).thenReturn(draftSurvey);
        when(questionMapper.toResponse(question)).thenReturn(qResponse);

        QuestionResponse result = surveyService.addQuestion(1L, request);
        assertThat(result.text()).isEqualTo("Q1");
    }

    @Test
    void getDetailView_notFound_throws() {
        when(surveyRepository.findWithQuestionsById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> surveyService.getDetailView(999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
