package com.sabaa.quiz.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(
        name = "generated_questions",
        uniqueConstraints = @UniqueConstraint(name = "uq_genq_bucket_sig", columnNames = {"bucket", "signature"}),
        indexes = @Index(name = "idx_genq_bucket_created", columnList = "bucket,createdAt")
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GeneratedQuestionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 96)
    private String bucket;

    @Column(nullable = false, length = 256)
    private String signature;

    @Column(nullable = false, length = 4000)
    private String questionText;

    @Column(nullable = false, length = 8000)
    private String choicesJson;

    @Column(nullable = false)
    private int correctIndex;

    @Column(nullable = false, length = 32)
    private String source;

    @Column(nullable = false)
    private Instant createdAt;

    /** {@code true} des qu'au moins un signalement existe (table {@code question_reports}). */
    @Column(name = "reported", nullable = false)
    @Builder.Default
    private boolean reported = false;
}
