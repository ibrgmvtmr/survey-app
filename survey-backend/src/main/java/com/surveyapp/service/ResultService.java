package com.surveyapp.service;

import com.surveyapp.dto.response.*;
import com.surveyapp.entity.Option;
import com.surveyapp.entity.Question;
import com.surveyapp.entity.QuestionType;
import com.surveyapp.entity.Survey;
import com.surveyapp.exception.ResourceNotFoundException;
import com.surveyapp.repository.AnswerRepository;
import com.surveyapp.repository.SubmissionRepository;
import com.surveyapp.repository.SurveyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ResultService {

    private final SurveyRepository surveyRepository;
    private final SubmissionRepository submissionRepository;
    private final AnswerRepository answerRepository;

    public SurveyResultResponse getSurveyResults(Long surveyId) {
        Survey survey = surveyRepository.findWithQuestionsById(surveyId)
                .orElseThrow(() -> new ResourceNotFoundException("Survey", surveyId));

        long totalSubmissions = submissionRepository.countBySurveyId(surveyId);

        List<QuestionResultResponse> questionResults = new ArrayList<>();
        for (Question question : survey.getQuestions()) {
            questionResults.add(buildQuestionResult(question, totalSubmissions));
        }

        return new SurveyResultResponse(
                survey.getId(),
                survey.getTitle(),
                totalSubmissions,
                questionResults
        );
    }

    public void exportCsv(Long surveyId, PrintWriter writer) {
        Survey survey = surveyRepository.findWithQuestionsById(surveyId)
                .orElseThrow(() -> new ResourceNotFoundException("Survey", surveyId));

        boolean isTest = survey.getSurveyType() == com.surveyapp.entity.SurveyType.TEST;

        List<String> headers = new ArrayList<>();
        headers.add(escapeCsv("Submission ID"));
        headers.add(escapeCsv("Username"));
        headers.add(escapeCsv("Email"));
        headers.add(escapeCsv("Submitted At"));
        if (isTest) {
            headers.add(escapeCsv("Score"));
            headers.add(escapeCsv("Max Score"));
            headers.add(escapeCsv("Percentage"));
        }
        for (Question q : survey.getQuestions()) {
            headers.add(escapeCsv(q.getText()));
        }
        writer.println(String.join(",", headers));

        var submissions = submissionRepository.findBySurveyId(surveyId, PageRequest.of(0, 10000));
        for (var submission : submissions) {
            List<String> row = new ArrayList<>();
            row.add(escapeCsv(String.valueOf(submission.getId())));
            row.add(escapeCsv(submission.getUser().getUsername()));
            row.add(escapeCsv(submission.getUser().getEmail()));
            row.add(escapeCsv(submission.getSubmittedAt().toString()));

            if (isTest) {
                Integer score = submission.getScore();
                Integer maxScore = submission.getMaxScore();
                row.add(escapeCsv(score != null ? String.valueOf(score) : "0"));
                row.add(escapeCsv(maxScore != null ? String.valueOf(maxScore) : "0"));
                if (score != null && maxScore != null && maxScore > 0) {
                    row.add(escapeCsv(String.format("%.1f%%", (double) score / maxScore * 100)));
                } else {
                    row.add(escapeCsv("0%"));
                }
            }

            Map<Long, com.surveyapp.entity.Answer> answerMap = submission.getAnswers().stream()
                    .collect(Collectors.toMap(
                            a -> a.getQuestion().getId(),
                            a -> a,
                            (existing, replacement) -> existing
                    ));

            for (Question q : survey.getQuestions()) {
                var answer = answerMap.get(q.getId());
                if (answer == null) {
                    row.add(escapeCsv(""));
                } else if (q.getType() == QuestionType.FREE_TEXT) {
                    row.add(escapeCsv(answer.getTextValue() != null ? answer.getTextValue() : ""));
                } else {
                    String opts = answer.getSelectedOptions().stream()
                            .map(Option::getText)
                            .collect(Collectors.joining("; "));
                    row.add(escapeCsv(opts));
                }
            }
            writer.println(String.join(",", row));
        }
    }

    private QuestionResultResponse buildQuestionResult(Question question, long totalSubmissions) {
        if (question.getType() == QuestionType.FREE_TEXT) {
            var textPage = answerRepository.findTextResponses(question.getId(), PageRequest.of(0, 50));
            return new QuestionResultResponse(
                    question.getId(),
                    question.getText(),
                    question.getType(),
                    null,
                    textPage.getContent(),
                    textPage.getTotalElements()
            );
        }

        List<Object[]> counts = answerRepository.countOptionSelections(question.getId());
        Map<Long, Long> countMap = counts.stream()
                .collect(Collectors.toMap(
                        row -> (Long) row[0],
                        row -> (Long) row[2],
                        (existing, replacement) -> existing + replacement
                ));

        List<OptionResultResponse> optionResults = question.getOptions().stream()
                .map(opt -> {
                    long count = countMap.getOrDefault(opt.getId(), 0L);
                    double pct = totalSubmissions > 0 ? (double) count / totalSubmissions * 100 : 0;
                    return new OptionResultResponse(opt.getId(), opt.getText(), count,
                            Math.round(pct * 10.0) / 10.0);
                })
                .toList();

        return new QuestionResultResponse(
                question.getId(),
                question.getText(),
                question.getType(),
                optionResults,
                null,
                0
        );
    }

    private String escapeCsv(String value) {
        if (value == null) return "\"\"";
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
