package com.sabaa.quiz.quran.repository;

import com.sabaa.quiz.quran.entity.ReadingSessionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReadingSessionRepository extends JpaRepository<ReadingSessionEntity, Long> {

    Optional<ReadingSessionEntity> findBySessionToken(UUID sessionToken);

    @Query("""
            SELECT s FROM ReadingSessionEntity s
            JOIN FETCH s.verse v JOIN FETCH v.surah
            WHERE s.user.id = :userId
            ORDER BY s.createdAt DESC
            """)
    List<ReadingSessionEntity> findRecentByUserId(@Param("userId") Long userId);

    @Query("""
            SELECT s FROM ReadingSessionEntity s
            JOIN FETCH s.verse v JOIN FETCH v.surah
            WHERE s.guestKey = :guestKey
            ORDER BY s.createdAt DESC
            """)
    List<ReadingSessionEntity> findRecentByGuestKey(@Param("guestKey") String guestKey);
}
