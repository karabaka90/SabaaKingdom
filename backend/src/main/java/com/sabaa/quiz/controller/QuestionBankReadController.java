package com.sabaa.quiz.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sabaa.quiz.config.QuestionBankProperties;
import com.sabaa.quiz.persistence.entity.GeneratedQuestionEntity;
import com.sabaa.quiz.persistence.repository.GeneratedQuestionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/question-bank")
public class QuestionBankReadController {

    private final QuestionBankProperties questionBankProperties;
    private final GeneratedQuestionRepository generatedQuestionRepository;
    private final ObjectMapper objectMapper;

    public QuestionBankReadController(
            QuestionBankProperties questionBankProperties,
            GeneratedQuestionRepository generatedQuestionRepository,
            ObjectMapper objectMapper
    ) {
        this.questionBankProperties = questionBankProperties;
        this.generatedQuestionRepository = generatedQuestionRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * Liste paginée des questions stockées (banque générée). Désactivé par défaut — activer via
     * {@code app.question-bank.read-api-enabled=true} et définir {@code app.question-bank.read-api-key}.
     */
    @GetMapping("/questions")
    public ResponseEntity<?> listQuestions(
            @RequestHeader(value = "X-API-Key", required = false) String apiKey,
            @RequestParam String bucket,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        if (!questionBankProperties.isReadApiEnabled()
                || questionBankProperties.getReadApiKey() == null
                || questionBankProperties.getReadApiKey().isBlank()) {
            return ResponseEntity.notFound().build();
        }
        if (apiKey == null || !questionBankProperties.getReadApiKey().equals(apiKey)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "invalid_api_key"));
        }
        if (bucket.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "bucket_required"));
        }
        int safeSize = Math.min(200, Math.max(1, size));
        int safePage = Math.max(0, page);
        Page<GeneratedQuestionEntity> pg = generatedQuestionRepository.findByBucketOrderByCreatedAtDesc(
                bucket.trim(),
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"))
        );
        List<Map<String, Object>> items = pg.getContent().stream().map(this::toWire).toList();
        Map<String, Object> body = new HashMap<>();
        body.put("content", items);
        body.put("totalElements", pg.getTotalElements());
        body.put("totalPages", pg.getTotalPages());
        body.put("page", pg.getNumber());
        body.put("size", pg.getSize());
        return ResponseEntity.ok(body);
    }

    private Map<String, Object> toWire(GeneratedQuestionEntity e) {
        List<String> choices = List.of();
        try {
            choices = objectMapper.readValue(e.getChoicesJson(), new TypeReference<>() {});
        } catch (Exception ignored) {
        }
        Map<String, Object> m = new HashMap<>();
        m.put("id", e.getId());
        m.put("reported", e.isReported());
        m.put("bucket", e.getBucket());
        m.put("signature", e.getSignature());
        m.put("question", e.getQuestionText());
        m.put("choices", choices);
        m.put("correctIndex", e.getCorrectIndex());
        m.put("source", e.getSource());
        m.put("createdAt", e.getCreatedAt().toString());
        return m;
    }
}
