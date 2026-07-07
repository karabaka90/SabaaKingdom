package com.sabaa.quiz.quran.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(
        name = "quran_reading_results",
        indexes = @Index(name = "idx_quran_results_session", columnList = "session_id", unique = true)
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReadingResultEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false, unique = true)
    private ReadingSessionEntity session;

    @Column(name = "recognized_text", columnDefinition = "TEXT")
    private String recognizedText;

    @Column(name = "reference_text", nullable = false, columnDefinition = "TEXT")
    private String referenceText;

    @Column(name = "recognition_score", nullable = false)
    private double recognitionScore;

    @Column(name = "similarity_percent", nullable = false)
    private double similarityPercent;

    @Column(name = "character_similarity", nullable = false)
    private double characterSimilarity;

    @Column(name = "word_similarity", nullable = false)
    private double wordSimilarity;

    @Column(name = "missing_words_json", columnDefinition = "TEXT")
    private String missingWordsJson;

    @Column(name = "incorrect_words_json", columnDefinition = "TEXT")
    private String incorrectWordsJson;

    @Column(name = "extra_words_json", columnDefinition = "TEXT")
    private String extraWordsJson;

    @Column(name = "highlights_json", nullable = false, columnDefinition = "TEXT")
    private String highlightsJson;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
