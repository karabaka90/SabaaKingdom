package com.sabaa.quiz.persistence.repository;

import com.sabaa.quiz.persistence.entity.QuestionUsageEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface QuestionUsageRepository extends JpaRepository<QuestionUsageEntity, Long> {

    @Modifying
    @Query("DELETE FROM QuestionUsageEntity u WHERE u.bucket = :bucket AND u.usedAt < :cutoff")
    int deleteByBucketAndUsedAtBefore(@Param("bucket") String bucket, @Param("cutoff") Instant cutoff);

    long countByBucket(String bucket);

    @Query("SELECT u.id FROM QuestionUsageEntity u WHERE u.bucket = :bucket ORDER BY u.usedAt ASC")
    List<Long> findIdsByBucketOrderByUsedAtAsc(@Param("bucket") String bucket, Pageable pageable);

    @Query("SELECT u.fingerprint FROM QuestionUsageEntity u WHERE u.bucket = :bucket ORDER BY u.usedAt DESC")
    List<String> findFingerprintsByBucketOrderByUsedAtDesc(@Param("bucket") String bucket, Pageable pageable);

    @Query("SELECT u.fingerprint FROM QuestionUsageEntity u WHERE u.bucket = :bucket AND u.usedAt >= :since ORDER BY u.usedAt DESC")
    List<String> findFingerprintsByBucketAndUsedAtSinceOrderByUsedAtDesc(
            @Param("bucket") String bucket,
            @Param("since") Instant since,
            Pageable pageable
    );

    boolean existsByBucketAndFingerprintAndUsedAtGreaterThanEqual(String bucket, String fingerprint, Instant since);
}
