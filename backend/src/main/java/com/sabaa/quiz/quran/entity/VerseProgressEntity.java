package com.sabaa.quiz.quran.entity;

import com.sabaa.quiz.auth.AppUserEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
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
        name = "quran_verse_progress",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_quran_verse_progress_user_verse",
                columnNames = {"user_id", "verse_id"}
        ),
        indexes = @Index(name = "idx_quran_verse_progress_user", columnList = "user_id")
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerseProgressEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUserEntity user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "verse_id", nullable = false)
    private QuranVerseEntity verse;

    @Column(name = "best_score", nullable = false)
    private double bestScore;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "last_score")
    private Double lastScore;

    @Column(name = "mastered", nullable = false)
    private boolean mastered;

    @Column(name = "last_attempt_at")
    private Instant lastAttemptAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
