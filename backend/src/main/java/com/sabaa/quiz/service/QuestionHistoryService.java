package com.sabaa.quiz.service;

import com.sabaa.quiz.persistence.entity.QuestionUsageEntity;
import com.sabaa.quiz.persistence.repository.QuestionUsageRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
public class QuestionHistoryService {

    private static final int KEEP_MAX_PER_BUCKET = 400;
    private static final int KEEP_DAYS = 30;

    private final QuestionUsageRepository repository;

    public QuestionHistoryService(QuestionUsageRepository repository) {
        this.repository = repository;
    }

    private Instant retentionCutoff() {
        return Instant.now().minus(KEEP_DAYS, ChronoUnit.DAYS);
    }

    @Transactional(readOnly = true)
    public boolean isRecentlyUsed(String bucket, String fingerprint) {
        return repository.existsByBucketAndFingerprintAndUsedAtGreaterThanEqual(
                bucket, fingerprint, retentionCutoff());
    }

    @Transactional(readOnly = true)
    public boolean isUsedInRecentWindow(String bucket, String fingerprint, int lastN) {
        int n = Math.max(1, lastN);
        List<String> recent = repository.findFingerprintsByBucketAndUsedAtSinceOrderByUsedAtDesc(
                bucket, retentionCutoff(), PageRequest.of(0, n));
        return recent.contains(fingerprint);
    }

    @Transactional(readOnly = true)
    public List<String> recentFingerprints(String bucket, int lastN) {
        int n = Math.max(1, lastN);
        List<String> desc = repository.findFingerprintsByBucketAndUsedAtSinceOrderByUsedAtDesc(
                bucket, retentionCutoff(), PageRequest.of(0, n));
        List<String> out = new ArrayList<>(desc);
        Collections.reverse(out);
        return out;
    }

    @Transactional
    public void markUsed(String bucket, String fingerprint) {
        repository.save(QuestionUsageEntity.builder()
                .bucket(bucket)
                .fingerprint(fingerprint)
                .usedAt(Instant.now())
                .build());
        repository.deleteByBucketAndUsedAtBefore(bucket, retentionCutoff());
        trimExcess(bucket);
    }

    private void trimExcess(String bucket) {
        long count = repository.countByBucket(bucket);
        if (count <= KEEP_MAX_PER_BUCKET) {
            return;
        }
        int excess = (int) Math.min(Integer.MAX_VALUE, count - KEEP_MAX_PER_BUCKET);
        List<Long> ids = repository.findIdsByBucketOrderByUsedAtAsc(bucket, PageRequest.of(0, excess));
        if (!ids.isEmpty()) {
            repository.deleteAllByIdInBatch(ids);
        }
    }
}
