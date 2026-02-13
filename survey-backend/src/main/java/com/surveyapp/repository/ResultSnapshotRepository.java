package com.surveyapp.repository;

import com.surveyapp.entity.ResultSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ResultSnapshotRepository extends JpaRepository<ResultSnapshot, Long> {

    Optional<ResultSnapshot> findBySurveyId(Long surveyId);
}
