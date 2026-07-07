package com.sabaa.quiz.persistence.repository;

import com.sabaa.quiz.persistence.entity.GeneratedQuestionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface GeneratedQuestionRepository extends JpaRepository<GeneratedQuestionEntity, Long> {

    boolean existsByBucketAndSignature(String bucket, String signature);

    Optional<GeneratedQuestionEntity> findByBucketAndSignature(String bucket, String signature);

    Page<GeneratedQuestionEntity> findByBucketOrderByCreatedAtDesc(String bucket, Pageable pageable);

    long countByBucket(String bucket);

    @Query("SELECT g.id FROM GeneratedQuestionEntity g WHERE g.bucket = :bucket ORDER BY g.createdAt ASC")
    List<Long> findIdsByBucketOrderByCreatedAtAsc(@Param("bucket") String bucket, Pageable pageable);

    @Query("SELECT g.questionText FROM GeneratedQuestionEntity g WHERE g.bucket = :bucket ORDER BY g.createdAt DESC")
    List<String> findQuestionTextsByBucketOrderByCreatedAtDesc(@Param("bucket") String bucket, Pageable pageable);

    @Query("SELECT g.signature FROM GeneratedQuestionEntity g WHERE g.bucket = :bucket")
    List<String> findSignaturesByBucket(@Param("bucket") String bucket);
}
