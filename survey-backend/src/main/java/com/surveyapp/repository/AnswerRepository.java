package com.surveyapp.repository;

import com.surveyapp.entity.Answer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AnswerRepository extends JpaRepository<Answer, Long> {

    @Query("SELECT ao.id, ao.text, COUNT(a) FROM Answer a " +
            "JOIN a.selectedOptions ao " +
            "WHERE a.question.id = :questionId " +
            "GROUP BY ao.id, ao.text ORDER BY COUNT(a) DESC")
    List<Object[]> countOptionSelections(@Param("questionId") Long questionId);

    @Query("SELECT a.textValue FROM Answer a " +
            "WHERE a.question.id = :questionId AND a.textValue IS NOT NULL " +
            "ORDER BY a.submission.submittedAt DESC")
    Page<String> findTextResponses(@Param("questionId") Long questionId, Pageable pageable);
}
