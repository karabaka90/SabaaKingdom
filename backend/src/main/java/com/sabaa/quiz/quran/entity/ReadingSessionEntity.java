package com.sabaa.quiz.quran.entity;

import com.sabaa.quiz.auth.AppUserEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "quran_reading_sessions",
        indexes = {
                @Index(name = "idx_quran_sessions_user", columnList = "user_id"),
                @Index(name = "idx_quran_sessions_token", columnList = "session_token", unique = true),
                @Index(name = "idx_quran_sessions_created", columnList = "created_at")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReadingSessionEntity {

    public enum SessionStatus {
        STARTED, UPLOADED, ANALYZED, FAILED, EXPIRED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_token", nullable = false, unique = true, length = 36)
    private UUID sessionToken;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private AppUserEntity user;

    @Column(name = "guest_key", length = 128)
    private String guestKey;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "verse_id", nullable = false)
    private QuranVerseEntity verse;

    @Column(name = "from_ayah", nullable = false)
    private int fromAyah;

    @Column(name = "to_ayah", nullable = false)
    private int toAyah;

    @Column(name = "reference_text", nullable = false, columnDefinition = "TEXT")
    private String referenceText;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private SessionStatus status;

    @Column(name = "remove_harakat", nullable = false)
    private boolean removeHarakat;

    @Column(name = "audio_mime", length = 64)
    private String audioMime;

    @Column(name = "audio_size_bytes")
    private Long audioSizeBytes;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "completed_at")
    private Instant completedAt;
}
