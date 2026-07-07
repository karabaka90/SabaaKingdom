package com.sabaa.quiz.quran.repository;

import com.sabaa.quiz.quran.entity.ReadingResultEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReadingResultEntityRepository extends JpaRepository<ReadingResultEntity, Long> {

    Optional<ReadingResultEntity> findBySession_Id(Long sessionId);

    @Query("""
            SELECT r FROM ReadingResultEntity r
            JOIN FETCH r.session s JOIN FETCH s.verse v JOIN FETCH v.surah
            WHERE s.user.id = :userId
            ORDER BY r.createdAt DESC
            """)
    List<ReadingResultEntity> findHistoryByUserId(@Param("userId") Long userId);
}
