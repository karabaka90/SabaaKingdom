package com.sabaa.quiz.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sabaa.quiz.dto.ApiDtos;
import com.sabaa.quiz.persistence.entity.GeneratedQuestionEntity;
import com.sabaa.quiz.persistence.entity.QuestionReportEntity;
import com.sabaa.quiz.persistence.repository.GeneratedQuestionRepository;
import com.sabaa.quiz.persistence.repository.QuestionReportRepository;
import com.sabaa.quiz.util.QuestionSignatureUtil;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
public class QuestionReportService {

    private final GeneratedQuestionRepository generatedQuestionRepository;
    private final QuestionReportRepository questionReportRepository;
    private final ObjectMapper objectMapper;

    public QuestionReportService(
            GeneratedQuestionRepository generatedQuestionRepository,
            QuestionReportRepository questionReportRepository,
            ObjectMapper objectMapper
    ) {
        this.generatedQuestionRepository = generatedQuestionRepository;
        this.questionReportRepository = questionReportRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public ApiDtos.QuestionReportView submit(Long questionId, ApiDtos.SubmitQuestionReportRequest request) {
        if (request.getQuestionId() != null && !request.getQuestionId().equals(questionId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "questionId du corps ne correspond pas a l'URL.");
        }
        GeneratedQuestionEntity q = generatedQuestionRepository.findById(questionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Question introuvable."));
        String normalizedEmail = request.getReporterEmail().trim().toLowerCase();
        String normalizedReport = request.getReportText().trim();
        if (normalizedReport.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rapport vide.");
        }
        QuestionReportEntity r = QuestionReportEntity.builder()
                .question(q)
                .reportText(normalizedReport)
                .reporterEmail(normalizedEmail)
                .createdAt(Instant.now())
                .readByAdmin(false)
                .build();
        questionReportRepository.save(r);
        q.setReported(true);
        generatedQuestionRepository.save(q);
        return ApiDtos.QuestionReportView.builder()
                .id(r.getId())
                .questionId(q.getId())
                .reportText(r.getReportText())
                .createdAt(r.getCreatedAt())
                .reporterEmail(r.getReporterEmail())
                .readByAdmin(r.isReadByAdmin())
                .build();
    }

    @Transactional(readOnly = true)
    public List<ApiDtos.QuestionReportDashboardView> listReportsForDashboard() {
        return questionReportRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt")).stream()
                .map(this::toDashboardView)
                .toList();
    }

    @Transactional(readOnly = true)
    public long countUnreadReports() {
        return questionReportRepository.countByReadByAdminFalse();
    }

    @Transactional(readOnly = true)
    public ApiDtos.GeneratedQuestionDetailView getQuestionForEdit(Long questionId) {
        GeneratedQuestionEntity q = generatedQuestionRepository.findById(questionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Question introuvable."));
        List<String> choices = parseChoices(q.getChoicesJson());
        return ApiDtos.GeneratedQuestionDetailView.builder()
                .id(q.getId())
                .bucket(q.getBucket())
                .questionText(q.getQuestionText())
                .choices(choices)
                .correctIndex(q.getCorrectIndex())
                .reported(q.isReported())
                .build();
    }

    @Transactional
    public void markReportRead(Long reportId) {
        QuestionReportEntity r = questionReportRepository.findById(reportId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Signalement introuvable."));
        r.setReadByAdmin(true);
        questionReportRepository.save(r);
    }

    @Transactional
    public void correctGeneratedQuestion(Long questionId, ApiDtos.CorrectGeneratedQuestionRequest request) {
        GeneratedQuestionEntity q = generatedQuestionRepository.findById(questionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Question introuvable."));
        List<String> choices = request.getChoices();
        if (choices == null || choices.size() != 4) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Exactement 4 choix requis.");
        }
        int idx = request.getCorrectIndex();
        if (idx < 0 || idx > 3) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "correctIndex doit etre entre 0 et 3.");
        }
        String text = request.getQuestionText().trim();
        if (text.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Texte de question vide.");
        }
        String newSig = QuestionSignatureUtil.signatureOf(text);
        if (newSig.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Signature de question invalide.");
        }
        Optional<GeneratedQuestionEntity> sameSig = generatedQuestionRepository.findByBucketAndSignature(q.getBucket(), newSig);
        if (sameSig.isPresent() && !sameSig.get().getId().equals(questionId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Une autre question du meme bucket utilise deja cette signature.");
        }
        try {
            String json = objectMapper.writeValueAsString(choices);
            q.setQuestionText(text);
            q.setChoicesJson(json);
            q.setCorrectIndex(idx);
            q.setSignature(newSig);
            q.setReported(false);
            generatedQuestionRepository.save(q);
            questionReportRepository.deleteByQuestion_Id(questionId);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur serialisation des choix.");
        }
    }

    private ApiDtos.QuestionReportDashboardView toDashboardView(QuestionReportEntity e) {
        GeneratedQuestionEntity q = e.getQuestion();
        String preview = q.getQuestionText();
        if (preview != null && preview.length() > 200) {
            preview = preview.substring(0, 200) + "…";
        }
        return ApiDtos.QuestionReportDashboardView.builder()
                .id(e.getId())
                .questionId(q.getId())
                .reportText(e.getReportText())
                .reporterEmail(e.getReporterEmail())
                .createdAt(e.getCreatedAt())
                .readByAdmin(e.isReadByAdmin())
                .questionTextPreview(preview != null ? preview : "")
                .reported(q.isReported())
                .build();
    }

    private List<String> parseChoices(String json) {
        if (json == null || json.isBlank()) {
            return List.of("", "", "", "");
        }
        try {
            List<String> list = objectMapper.readValue(json, new TypeReference<>() {});
            if (list.size() >= 4) {
                return list.subList(0, 4);
            }
            List<String> out = new java.util.ArrayList<>(list);
            while (out.size() < 4) {
                out.add("");
            }
            return out.subList(0, 4);
        } catch (Exception e) {
            return List.of("", "", "", "");
        }
    }
}
