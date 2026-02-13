package com.surveyapp.repository;

import com.surveyapp.entity.Submission;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SubmissionRepository extends JpaRepository<Submission, Long> {

    boolean existsByUserIdAndSurveyId(Long userId, Long surveyId);

    @EntityGraph(attributePaths = {"answers", "answers.question", "answers.selectedOptions"})
    Optional<Submission> findByUserIdAndSurveyId(Long userId, Long surveyId);

    Page<Submission> findByUserId(Long userId, Pageable pageable);

    long countBySurveyId(Long surveyId);

    @EntityGraph(attributePaths = {"answers", "answers.question", "answers.selectedOptions", "user"})
    Page<Submission> findBySurveyId(Long surveyId, Pageable pageable);
}
