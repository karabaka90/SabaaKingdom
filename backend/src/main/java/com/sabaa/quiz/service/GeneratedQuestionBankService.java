package com.sabaa.quiz.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sabaa.quiz.persistence.entity.GeneratedQuestionEntity;
import com.sabaa.quiz.persistence.repository.GeneratedQuestionRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class GeneratedQuestionBankService {

    private static final int MAX_PER_BUCKET = 600;

    private final GeneratedQuestionRepository repository;
    private final ObjectMapper objectMapper;

    public GeneratedQuestionBankService(GeneratedQuestionRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<GeneratedEntry> list(String bucket) {
        List<GeneratedQuestionEntity> rows = repository.findByBucketOrderByCreatedAtDesc(
                bucket, PageRequest.of(0, MAX_PER_BUCKET)).getContent();
        List<GeneratedEntry> out = new ArrayList<>(rows.size());
        for (GeneratedQuestionEntity e : rows) {
            out.add(toEntry(e));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public boolean containsSignature(String bucket, String signature) {
        return repository.existsByBucketAndSignature(bucket, signature);
    }

    /**
     * Insère la question si nouvelle, ou retourne l'ID existant pour la même signature de bucket.
     */
    @Transactional
    public Optional<Long> addIfNew(String bucket, String signature, String question, List<String> choices, int correctIndex) {
        Optional<GeneratedQuestionEntity> existing = repository.findByBucketAndSignature(bucket, signature);
        if (existing.isPresent()) {
            return Optional.of(existing.get().getId());
        }
        try {
            String json = objectMapper.writeValueAsString(choices);
            GeneratedQuestionEntity entity = GeneratedQuestionEntity.builder()
                    .bucket(bucket)
                    .signature(signature)
                    .questionText(question)
                    .choicesJson(json)
                    .correctIndex(correctIndex)
                    .source("OPENAI")
                    .createdAt(Instant.now())
                    .reported(false)
                    .build();
            GeneratedQuestionEntity saved = repository.save(entity);
            trimBucket(bucket);
            return Optional.of(saved.getId());
        } catch (Exception ignored) {
            return Optional.empty();
        }
    }

    private void trimBucket(String bucket) {
        long count = repository.countByBucket(bucket);
        if (count <= MAX_PER_BUCKET) {
            return;
        }
        int excess = (int) Math.min(Integer.MAX_VALUE, count - MAX_PER_BUCKET);
        List<Long> ids = repository.findIdsByBucketOrderByCreatedAtAsc(bucket, PageRequest.of(0, excess));
        if (!ids.isEmpty()) {
            repository.deleteAllByIdInBatch(ids);
        }
    }

    private GeneratedEntry toEntry(GeneratedQuestionEntity e) {
        List<String> choices = List.of();
        try {
            choices = objectMapper.readValue(e.getChoicesJson(), new TypeReference<>() {});
        } catch (Exception ignored) {
        }
        return new GeneratedEntry(
                e.getSignature(),
                e.getQuestionText(),
                choices,
                e.getCorrectIndex(),
                e.getCreatedAt().toString()
        );
    }

    public record GeneratedEntry(
            String signature,
            String question,
            List<String> choices,
            int correctIndex,
            String createdAt
    ) {
    }
}
