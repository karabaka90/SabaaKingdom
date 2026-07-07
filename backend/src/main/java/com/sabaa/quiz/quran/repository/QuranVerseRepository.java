package com.sabaa.quiz.quran.repository;

import com.sabaa.quiz.quran.entity.QuranVerseEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface QuranVerseRepository extends JpaRepository<QuranVerseEntity, Long> {

    @Query("""
            SELECT v FROM QuranVerseEntity v JOIN FETCH v.surah s
            WHERE s.surahNumber = :surahNumber AND s.riwaya = :riwaya
            ORDER BY v.ayahNumber ASC
            """)
    List<QuranVerseEntity> findBySurahNumberAndRiwayaOrderByAyah(
            @Param("surahNumber") int surahNumber,
            @Param("riwaya") String riwaya
    );

    @Query("""
            SELECT v FROM QuranVerseEntity v JOIN FETCH v.surah s
            WHERE s.surahNumber = :surahNumber AND v.ayahNumber = :ayah AND s.riwaya = :riwaya
            """)
    Optional<QuranVerseEntity> findBySurahNumberAndAyahAndRiwaya(
            @Param("surahNumber") int surahNumber,
            @Param("ayah") int ayah,
            @Param("riwaya") String riwaya
    );
}
