package com.surveyapp.service;

import com.surveyapp.dto.request.AnswerRequest;
import com.surveyapp.dto.request.SubmissionCreateRequest;
import com.surveyapp.dto.response.SubmissionResponse;
import com.surveyapp.dto.response.SubmissionSummaryResponse;
import com.surveyapp.entity.*;
import com.surveyapp.exception.DuplicateSubmissionException;
import com.surveyapp.exception.ResourceNotFoundException;
import com.surveyapp.exception.ValidationException;
import com.surveyapp.mapper.SubmissionMapper;
import com.surveyapp.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SubmissionService {

    private final SubmissionRepository submissionRepository;
    private final SurveyRepository surveyRepository;
    private final UserRepository userRepository;
    private final OptionRepository optionRepository;
    private final SubmissionMapper submissionMapper;
    private final ResultSnapshotService resultSnapshotService;

    @Transactional
    public SubmissionResponse submit(Long surveyId, String username, SubmissionCreateRequest dto) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Survey survey = surveyRepository.findWithQuestionsById(surveyId)
                .orElseThrow(() -> new ResourceNotFoundException("Survey", surveyId));

        if (survey.getStatus() != SurveyStatus.PUBLISHED) {
            throw new ValidationException("Survey is not available for submission");
        }

        if (submissionRepository.existsByUserIdAndSurveyId(user.getId(), surveyId)) {
            throw new DuplicateSubmissionException();
        }

        Map<Long, Question> questionMap = survey.getQuestions().stream()
                .collect(Collectors.toMap(Question::getId, q -> q));

        for (Question q : survey.getQuestions()) {
            if (q.isRequired()) {
                boolean answered = dto.answers().stream()
                        .anyMatch(a -> a.questionId().equals(q.getId()) && isAnswered(a, q.getType()));
                if (!answered) {
                    throw new ValidationException("Question '" + q.getText() + "' is required");
                }
            }
        }

        Submission submission = Submission.builder()
                .survey(survey)
                .user(user)
                .build();

        List<Answer> answers = new ArrayList<>();
        for (AnswerRequest answerReq : dto.answers()) {
            Question question = questionMap.get(answerReq.questionId());
            if (question == null) {
                throw new ValidationException("Invalid question id: " + answerReq.questionId());
            }

            Answer answer = Answer.builder()
                    .submission(submission)
                    .question(question)
                    .build();

            if (question.getType() == QuestionType.FREE_TEXT) {
                answer.setTextValue(answerReq.textValue());
            } else {
                if (answerReq.selectedOptionIds() != null && !answerReq.selectedOptionIds().isEmpty()) {
                    Set<Long> validOptionIds = question.getOptions().stream()
                            .map(Option::getId).collect(Collectors.toSet());
                    for (Long optId : answerReq.selectedOptionIds()) {
                        if (!validOptionIds.contains(optId)) {
                            throw new ValidationException("Invalid option id: " + optId);
                        }
                    }

                    if (question.getType() == QuestionType.SINGLE_CHOICE
                            && answerReq.selectedOptionIds().size() > 1) {
                        throw new ValidationException(
                                "Single choice question allows only one selection");
                    }

                    List<Option> selectedOpts = optionRepository.findByIdIn(answerReq.selectedOptionIds());
                    answer.setSelectedOptions(new HashSet<>(selectedOpts));
                }
            }

            answers.add(answer);
        }

        submission.setAnswers(answers);

        if (survey.getSurveyType() == SurveyType.TEST) {
            int score = 0;
            int maxScore = 0;

            for (Answer answer : answers) {
                Question question = answer.getQuestion();
                if (question.getType() != QuestionType.FREE_TEXT) {
                    maxScore++;

                    Set<Long> correctOptionIds = question.getOptions().stream()
                            .filter(Option::isCorrect)
                            .map(Option::getId)
                            .collect(Collectors.toSet());

                    Set<Long> selectedOptionIds = answer.getSelectedOptions().stream()
                            .map(Option::getId)
                            .collect(Collectors.toSet());

                    if (correctOptionIds.equals(selectedOptionIds)) {
                        score++;
                    }
                }
            }

            submission.setScore(score);
            submission.setMaxScore(maxScore);
        }

        Submission saved = submissionRepository.save(submission);

        resultSnapshotService.recomputeAsync(surveyId);

        return submissionMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public Optional<SubmissionResponse> findByUserAndSurvey(String username, Long surveyId) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return submissionRepository.findByUserIdAndSurveyId(user.getId(), surveyId)
                .map(submissionMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<SubmissionSummaryResponse> getMySubmissions(String username, Pageable pageable) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return submissionRepository.findByUserId(user.getId(), pageable)
                .map(submissionMapper::toSummaryResponse);
    }

    @Transactional(readOnly = true)
    public Page<SubmissionResponse> getSubmissionsBySurvey(Long surveyId, Pageable pageable) {
        if (!surveyRepository.existsById(surveyId)) {
            throw new ResourceNotFoundException("Survey", surveyId);
        }
        return submissionRepository.findBySurveyId(surveyId, pageable)
                .map(submissionMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public SubmissionResponse getSubmissionById(Long surveyId, Long submissionId) {
        Submission submission = submissionRepository.findById(submissionId)
                .orElseThrow(() -> new ResourceNotFoundException("Submission", submissionId));

        if (!submission.getSurvey().getId().equals(surveyId)) {
            throw new ValidationException("Submission does not belong to this survey");
        }

        return submissionMapper.toResponse(submission);
    }

    private boolean isAnswered(AnswerRequest a, QuestionType type) {
        if (type == QuestionType.FREE_TEXT) {
            return a.textValue() != null && !a.textValue().isBlank();
        }
        return a.selectedOptionIds() != null && !a.selectedOptionIds().isEmpty();
    }
}
