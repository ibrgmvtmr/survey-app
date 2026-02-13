package com.surveyapp.service;

import com.surveyapp.entity.ResultSnapshot;
import com.surveyapp.repository.AnswerRepository;
import com.surveyapp.repository.ResultSnapshotRepository;
import com.surveyapp.repository.SubmissionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResultSnapshotService {

    private final ResultSnapshotRepository resultSnapshotRepository;
    private final SubmissionRepository submissionRepository;
    private final AnswerRepository answerRepository;

    @Async
    @Transactional
    public void recomputeAsync(Long surveyId) {
        try {
            long totalSubmissions = submissionRepository.countBySurveyId(surveyId);

            ResultSnapshot snapshot = resultSnapshotRepository.findBySurveyId(surveyId)
                    .orElse(ResultSnapshot.builder().surveyId(surveyId).snapshotData("{}").build());

            snapshot.setTotalSubmissions((int) totalSubmissions);
            snapshot.setComputedAt(Instant.now());
            snapshot.setSnapshotData("{\"totalSubmissions\":" + totalSubmissions + "}");

            resultSnapshotRepository.save(snapshot);
            log.debug("Recomputed result snapshot for survey {}: {} submissions", surveyId, totalSubmissions);
        } catch (Exception e) {
            log.error("Failed to recompute result snapshot for survey {}", surveyId, e);
        }
    }
}
