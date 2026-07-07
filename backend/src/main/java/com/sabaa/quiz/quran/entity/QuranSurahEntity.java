package com.sabaa.quiz.quran.entity;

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

@Entity
@Table(
        name = "quran_surahs",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_quran_surahs_number_riwaya",
                columnNames = {"surah_number", "riwaya"}
        ),
        indexes = @Index(name = "idx_quran_surahs_number_riwaya", columnList = "surah_number, riwaya")
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuranSurahEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "surah_number", nullable = false)
    private int surahNumber;

    @Column(name = "name_ar", nullable = false, length = 120)
    private String nameAr;

    @Column(name = "name_en", length = 120)
    private String nameEn;

    @Column(name = "name_fr", length = 120)
    private String nameFr;

    @Column(name = "verse_count", nullable = false)
    private int verseCount;

    @Column(name = "revelation_type", length = 16)
    private String revelationType;

    /** Riwaya du texte de référence (ex. QALUN, HAFS). */
    @Column(name = "riwaya", nullable = false, length = 16)
    private String riwaya;
}
