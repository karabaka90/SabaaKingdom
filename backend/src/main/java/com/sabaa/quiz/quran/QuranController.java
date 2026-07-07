package com.sabaa.quiz.quran;

import com.sabaa.quiz.quran.dto.AnalyzeResponse;
import com.sabaa.quiz.quran.dto.HistoryEntryDto;
import com.sabaa.quiz.quran.dto.QuranConfigDto;
import com.sabaa.quiz.quran.dto.QuranStatisticsDto;
import com.sabaa.quiz.quran.dto.StartSessionRequest;
import com.sabaa.quiz.quran.dto.StartSessionResponse;
import com.sabaa.quiz.quran.dto.SurahDto;
import com.sabaa.quiz.quran.dto.UserProgressDto;
import com.sabaa.quiz.quran.dto.VerseDto;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/quran")
public class QuranController {

    private final QuranCatalogService catalogService;
    private final QuranSessionService sessionService;
    private final QuranProgressService progressService;
    private final QuranSettingsService settingsService;

    public QuranController(
            QuranCatalogService catalogService,
            QuranSessionService sessionService,
            QuranProgressService progressService,
            QuranSettingsService settingsService
    ) {
        this.catalogService = catalogService;
        this.sessionService = sessionService;
        this.progressService = progressService;
        this.settingsService = settingsService;
    }

    @GetMapping("/config")
    public QuranConfigDto config() {
        return settingsService.publicConfig();
    }

    @GetMapping("/riwayas")
    public List<String> listRiwayas() {
        return settingsService.publicConfig().riwayas();
    }

    @GetMapping("/surahs")
    public List<SurahDto> listSurahs(@RequestParam(defaultValue = QuranRiwaya.QALUN) String riwaya) {
        return catalogService.listSurahs(riwaya);
    }

    @GetMapping("/surahs/{number}/verses")
    public List<VerseDto> listVerses(
            @PathVariable int number,
            @RequestParam(defaultValue = QuranRiwaya.QALUN) String riwaya
    ) {
        return catalogService.listVerses(number, riwaya);
    }

    @GetMapping("/surahs/{number}/verses/{ayah}")
    public VerseDto getVerse(
            @PathVariable int number,
            @PathVariable int ayah,
            @RequestParam(defaultValue = QuranRiwaya.QALUN) String riwaya
    ) {
        return catalogService.getVerse(number, ayah, riwaya);
    }

    /** Démarre une session de récitation (alias REST : POST /api/quran/start). */
    @PostMapping({"/sessions/start", "/start"})
    @ResponseStatus(HttpStatus.CREATED)
    public StartSessionResponse start(
            @Valid @RequestBody StartSessionRequest request,
            HttpServletRequest httpRequest
    ) {
        return sessionService.startSession(request, currentAuth(), httpRequest);
    }

    /**
     * Upload audio + analyse Whisper + comparaison.
     * Multipart : champ {@code audio}, paramètre {@code sessionId}.
     */
    @PostMapping(value = "/analyze", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AnalyzeResponse analyzeWithParam(
            @RequestParam UUID sessionId,
            @RequestPart("audio") MultipartFile audio,
            @RequestParam(required = false) Integer durationSeconds,
            HttpServletRequest httpRequest
    ) {
        return sessionService.analyze(sessionId, audio, durationSeconds, currentAuth(), httpRequest);
    }

    @PostMapping(value = "/sessions/{sessionId}/analyze", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AnalyzeResponse analyze(
            @PathVariable UUID sessionId,
            @RequestPart("audio") MultipartFile audio,
            @RequestParam(required = false) Integer durationSeconds,
            HttpServletRequest httpRequest
    ) {
        return sessionService.analyze(sessionId, audio, durationSeconds, currentAuth(), httpRequest);
    }

    /** Alias upload-only documenté — l'analyse est combinée avec analyze. */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AnalyzeResponse upload(
            @RequestParam UUID sessionId,
            @RequestPart("audio") MultipartFile audio,
            @RequestParam(required = false) Integer durationSeconds,
            HttpServletRequest httpRequest
    ) {
        return sessionService.analyze(sessionId, audio, durationSeconds, currentAuth(), httpRequest);
    }

    @GetMapping("/history")
    public List<HistoryEntryDto> history() {
        return sessionService.history(currentAuth());
    }

    @GetMapping("/progress")
    public UserProgressDto progress() {
        return progressService.getProgress(currentAuth());
    }

    @GetMapping("/statistics")
    public QuranStatisticsDto statistics() {
        return progressService.getStatistics(currentAuth());
    }

    private static Authentication currentAuth() {
        return SecurityContextHolder.getContext().getAuthentication();
    }
}
