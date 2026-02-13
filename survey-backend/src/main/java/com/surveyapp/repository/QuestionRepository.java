package com.surveyapp.repository;

import com.surveyapp.entity.Question;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface QuestionRepository extends JpaRepository<Question, Long> {

    List<Question> findBySurveyIdOrderBySortOrderAsc(Long surveyId);

    Optional<Question> findByIdAndSurveyId(Long id, Long surveyId);
}
