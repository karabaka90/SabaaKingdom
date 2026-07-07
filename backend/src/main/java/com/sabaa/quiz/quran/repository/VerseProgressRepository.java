package com.sabaa.quiz.quran.repository;

import com.sabaa.quiz.quran.entity.VerseProgressEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface VerseProgressRepository extends JpaRepository<VerseProgressEntity, Long> {

    Optional<VerseProgressEntity> findByUser_IdAndVerse_Id(Long userId, Long verseId);

    @Query("""
            SELECT p FROM VerseProgressEntity p
            JOIN FETCH p.verse v JOIN FETCH v.surah
            WHERE p.user.id = :userId
            ORDER BY v.surah.surahNumber, v.ayahNumber
            """)
    List<VerseProgressEntity> findAllByUserId(@Param("userId") Long userId);
}
