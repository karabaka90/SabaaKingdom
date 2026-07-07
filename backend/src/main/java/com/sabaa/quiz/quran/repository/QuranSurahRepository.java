package com.sabaa.quiz.quran.repository;

import com.sabaa.quiz.quran.entity.QuranSurahEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface QuranSurahRepository extends JpaRepository<QuranSurahEntity, Long> {

    Optional<QuranSurahEntity> findBySurahNumberAndRiwaya(int surahNumber, String riwaya);

    List<QuranSurahEntity> findAllByRiwayaOrderBySurahNumberAsc(String riwaya);

    long countByRiwaya(String riwaya);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM QuranVerseEntity v WHERE v.surah.riwaya = :riwaya")
    void deleteVersesByRiwaya(@Param("riwaya") String riwaya);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM QuranSurahEntity s WHERE s.riwaya = :riwaya")
    void deleteSurahsByRiwaya(@Param("riwaya") String riwaya);
}
