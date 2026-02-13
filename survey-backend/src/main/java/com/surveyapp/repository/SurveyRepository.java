package com.surveyapp.repository;

import com.surveyapp.entity.Survey;
import com.surveyapp.entity.SurveyStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SurveyRepository extends JpaRepository<Survey, Long> {

    Page<Survey> findByStatus(SurveyStatus status, Pageable pageable);

    Page<Survey> findAll(Pageable pageable);

    @Query("SELECT DISTINCT s FROM Survey s LEFT JOIN FETCH s.questions q LEFT JOIN FETCH q.options WHERE s.id = :id")
    Optional<Survey> findWithQuestionsById(@Param("id") Long id);

    @Query("SELECT s FROM Survey s WHERE s.status = :status " +
            "AND LOWER(s.title) LIKE LOWER(CONCAT('%', :search, '%'))")
    Page<Survey> searchByStatusAndTitle(@Param("status") SurveyStatus status,
                                        @Param("search") String search,
                                        Pageable pageable);
}
