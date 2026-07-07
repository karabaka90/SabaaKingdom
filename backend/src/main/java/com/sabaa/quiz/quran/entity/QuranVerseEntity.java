package com.sabaa.quiz.quran.entity;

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

@Entity
@Table(
        name = "quran_verses",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_quran_verses_surah_ayah",
                columnNames = {"surah_id", "ayah_number"}
        ),
        indexes = {
                @Index(name = "idx_quran_verses_surah_ayah", columnList = "surah_id, ayah_number")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuranVerseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "surah_id", nullable = false)
    private QuranSurahEntity surah;

    @Column(name = "ayah_number", nullable = false)
    private int ayahNumber;

    @Column(name = "text_uthmani", nullable = false, columnDefinition = "TEXT")
    private String textUthmani;

    @Column(name = "text_simple", columnDefinition = "TEXT")
    private String textSimple;
}
