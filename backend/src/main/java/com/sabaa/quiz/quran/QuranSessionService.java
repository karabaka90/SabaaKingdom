package com.sabaa.quiz.quran;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sabaa.quiz.auth.AppUserEntity;
import com.sabaa.quiz.quran.comparison.QuranComparisonResult;
import com.sabaa.quiz.quran.comparison.QuranTextComparator;
import com.sabaa.quiz.quran.comparison.WordHighlight;
import com.sabaa.quiz.quran.dto.AnalyzeResponse;
import com.sabaa.quiz.quran.dto.HistoryEntryDto;
import com.sabaa.quiz.quran.dto.StartSessionRequest;
import com.sabaa.quiz.quran.dto.StartSessionResponse;
import com.sabaa.quiz.quran.entity.QuranVerseEntity;
import com.sabaa.quiz.quran.entity.ReadingResultEntity;
import com.sabaa.quiz.quran.entity.ReadingSessionEntity;
import com.sabaa.quiz.quran.repository.ReadingResultEntityRepository;
import com.sabaa.quiz.quran.repository.ReadingSessionRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class QuranSessionService {

    private final QuranProperties properties;
    private final QuranCatalogService catalogService;
    private final QuranWhisperService whisperService;
    private final QuranTextComparator textComparator;
    private final QuranProgressService progressService;
    private final QuranQuotaService quotaService;
    private final QuranSettingsService settingsService;
    private final ReadingSessionRepository sessionRepository;
    private final ReadingResultEntityRepository resultRepository;
    private final ObjectMapper objectMapper;

    public QuranSessionService(
            QuranProperties properties,
            QuranCatalogService catalogService,
            QuranWhisperService whisperService,
            QuranTextComparator textComparator,
            QuranProgressService progressService,
            QuranQuotaService quotaService,
            QuranSettingsService settingsService,
            ReadingSessionRepository sessionRepository,
            ReadingResultEntityRepository resultRepository,
            ObjectMapper objectMapper
    ) {
        this.properties = properties;
        this.catalogService = catalogService;
        this.whisperService = whisperService;
        this.textComparator = textComparator;
        this.progressService = progressService;
        this.quotaService = quotaService;
        this.settingsService = settingsService;
        this.sessionRepository = sessionRepository;
        this.resultRepository = resultRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public StartSessionResponse startSession(
            StartSessionRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest
    ) {
        ensureEnabled();
        String riwaya = QuranRiwaya.normalize(request.riwaya());
        VerseRange range = catalogService.requireVerseRange(
                request.surahNumber(),
                request.fromAyah(),
                request.toAyah(),
                riwaya
        );
        boolean removeHarakat = request.removeHarakat() != null
                ? request.removeHarakat()
                : properties.isRemoveHarakatDefault();

        Optional<AppUserEntity> user = quotaService.resolveUser(authentication);
        String guestKey = user.isEmpty() ? quotaService.resolveGuestKey(httpRequest) : null;

        QuranVerseEntity first = range.firstVerse();
        ReadingSessionEntity session = ReadingSessionEntity.builder()
                .sessionToken(UUID.randomUUID())
                .user(user.orElse(null))
                .guestKey(guestKey)
                .verse(first)
                .fromAyah(range.fromAyah())
                .toAyah(range.toAyah())
                .referenceText(range.combinedText())
                .status(ReadingSessionEntity.SessionStatus.STARTED)
                .removeHarakat(removeHarakat)
                .createdAt(Instant.now())
                .build();
        sessionRepository.save(session);

        return new StartSessionResponse(
                session.getSessionToken(),
                first.getSurah().getSurahNumber(),
                range.fromAyah(),
                range.toAyah(),
                first.getSurah().getNameAr(),
                range.combinedText(),
                removeHarakat,
                riwaya
        );
    }

    @Transactional
    public AnalyzeResponse analyze(
            UUID sessionId,
            MultipartFile audio,
            Integer durationSeconds,
            Authentication authentication,
            HttpServletRequest httpRequest
    ) {
        ensureEnabled();
        quotaService.enforce(httpRequest, authentication);
        validateRecordingDuration(durationSeconds);

        ReadingSessionEntity session = sessionRepository.findBySessionToken(sessionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Session introuvable."));

        if (session.getStatus() == ReadingSessionEntity.SessionStatus.ANALYZED) {
            return loadExistingResult(session);
        }

        try {
            byte[] bytes = audio.getBytes();
            String recognized = whisperService.transcribe(
                    bytes,
                    audio.getOriginalFilename(),
                    audio.getContentType()
            );
            String reference = session.getReferenceText();
            QuranComparisonResult comparison = textComparator.compare(
                    reference,
                    recognized,
                    session.isRemoveHarakat()
            );

            session.setStatus(ReadingSessionEntity.SessionStatus.ANALYZED);
            session.setAudioMime(audio.getContentType());
            session.setAudioSizeBytes((long) bytes.length);
            session.setCompletedAt(Instant.now());
            sessionRepository.save(session);

            ReadingResultEntity result = ReadingResultEntity.builder()
                    .session(session)
                    .recognizedText(recognized)
                    .referenceText(reference)
                    .recognitionScore(comparison.recognitionScore())
                    .similarityPercent(comparison.similarityPercent())
                    .characterSimilarity(comparison.characterSimilarity())
                    .wordSimilarity(comparison.wordSimilarity())
                    .missingWordsJson(toJson(comparison.missingWords()))
                    .incorrectWordsJson(toJson(comparison.incorrectWords()))
                    .extraWordsJson(toJson(comparison.extraWords()))
                    .highlightsJson(toJson(comparison.highlights()))
                    .createdAt(Instant.now())
                    .build();
            resultRepository.save(result);

            if (session.getUser() != null) {
                VerseRange range = catalogService.requireVerseRange(
                        session.getVerse().getSurah().getSurahNumber(),
                        session.getFromAyah(),
                        session.getToAyah(),
                        session.getVerse().getSurah().getRiwaya()
                );
                progressService.recordRangeAttempt(session.getUser(), range.verses(), comparison.recognitionScore());
            }

            return toAnalyzeResponse(session, recognized, reference, comparison);
        } catch (IllegalArgumentException ex) {
            session.setStatus(ReadingSessionEntity.SessionStatus.FAILED);
            sessionRepository.save(session);
            throw ex;
        } catch (Exception ex) {
            session.setStatus(ReadingSessionEntity.SessionStatus.FAILED);
            sessionRepository.save(session);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Analyse échouée : " + ex.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public List<HistoryEntryDto> history(Authentication authentication) {
        AppUserEntity user = quotaService.resolveUser(authentication)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Connexion requise."));
        return resultRepository.findHistoryByUserId(user.getId()).stream()
                .map(r -> new HistoryEntryDto(
                        r.getSession().getSessionToken(),
                        r.getSession().getVerse().getSurah().getSurahNumber(),
                        r.getSession().getVerse().getSurah().getNameAr(),
                        r.getSession().getFromAyah(),
                        r.getSession().getToAyah(),
                        r.getRecognitionScore(),
                        r.getSimilarityPercent(),
                        r.getCreatedAt()
                ))
                .toList();
    }

    private AnalyzeResponse loadExistingResult(ReadingSessionEntity session) {
        ReadingResultEntity result = resultRepository.findBySession_Id(session.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Session déjà traitée sans résultat."));
        return new AnalyzeResponse(
                session.getSessionToken(),
                result.getRecognizedText(),
                result.getReferenceText(),
                result.getRecognitionScore(),
                result.getSimilarityPercent(),
                result.getCharacterSimilarity(),
                result.getWordSimilarity(),
                readList(result.getMissingWordsJson()),
                readList(result.getIncorrectWordsJson()),
                readList(result.getExtraWordsJson()),
                readHighlights(result.getHighlightsJson())
        );
    }

    private AnalyzeResponse toAnalyzeResponse(
            ReadingSessionEntity session,
            String recognized,
            String reference,
            QuranComparisonResult comparison
    ) {
        List<AnalyzeResponse.WordHighlightDto> highlights = comparison.highlights().stream()
                .map(h -> new AnalyzeResponse.WordHighlightDto(h.word(), h.status()))
                .toList();
        return new AnalyzeResponse(
                session.getSessionToken(),
                recognized,
                reference,
                comparison.recognitionScore(),
                comparison.similarityPercent(),
                comparison.characterSimilarity(),
                comparison.wordSimilarity(),
                comparison.missingWords(),
                comparison.incorrectWords(),
                comparison.extraWords(),
                highlights
        );
    }

    private void validateRecordingDuration(Integer durationSeconds) {
        int max = settingsService.getMaxRecordingSeconds();
        if (durationSeconds == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Durée d'enregistrement manquante (max " + max + " secondes)."
            );
        }
        if (durationSeconds < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enregistrement trop court.");
        }
        if (durationSeconds > max) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Enregistrement trop long (max " + max + " secondes)."
            );
        }
    }

    private void ensureEnabled() {
        if (!properties.isEnabled()) {
            throw new QuranNotConfiguredException("Module Quran Learning désactivé.");
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("unchecked")
    private List<String> readList(String json) {
        try {
            return objectMapper.readValue(json, List.class);
        } catch (Exception e) {
            return List.of();
        }
    }

    private List<AnalyzeResponse.WordHighlightDto> readHighlights(String json) {
        try {
            WordHighlight[] arr = objectMapper.readValue(json, WordHighlight[].class);
            return java.util.Arrays.stream(arr)
                    .map(h -> new AnalyzeResponse.WordHighlightDto(h.word(), h.status()))
                    .toList();
        } catch (Exception e) {
            return List.of();
        }
    }
}
