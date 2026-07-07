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
        name = "quran_user_progress",
        indexes = @Index(name = "idx_quran_user_progress_user", columnList = "user_id", unique = true)
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserQuranProgressEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private AppUserEntity user;

    @Column(name = "total_sessions", nullable = false)
    private int totalSessions;

    @Column(name = "total_verses_practiced", nullable = false)
    private int totalVersesPracticed;

    @Column(name = "verses_mastered", nullable = false)
    private int versesMastered;

    @Column(name = "average_score", nullable = false)
    private double averageScore;

    @Column(name = "current_streak_days", nullable = false)
    private int currentStreakDays;

    @Column(name = "last_practice_date")
    private String lastPracticeDate;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
