package com.surveyapp.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "result_snapshots")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResultSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "survey_id", nullable = false, unique = true)
    private Long surveyId;

    @Column(nullable = false)
    @Builder.Default
    private int totalSubmissions = 0;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String snapshotData;

    @Column(nullable = false)
    @Builder.Default
    private Instant computedAt = Instant.now();
}
