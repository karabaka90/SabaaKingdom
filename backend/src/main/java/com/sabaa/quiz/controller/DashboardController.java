package com.sabaa.quiz.controller;

import com.sabaa.quiz.dto.ApiDtos;
import com.sabaa.quiz.service.AiQuestionService;
import com.sabaa.quiz.service.BillingService;
import com.sabaa.quiz.service.ClaimService;
import com.sabaa.quiz.service.DashboardService;
import com.sabaa.quiz.service.QuestionReportService;
import com.sabaa.quiz.quran.QuranSettingsService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;
    private final AiQuestionService aiQuestionService;
    private final BillingService billingService;
    private final ClaimService claimService;
    private final QuestionReportService questionReportService;
    private final QuranSettingsService quranSettingsService;

    public DashboardController(
            DashboardService dashboardService,
            AiQuestionService aiQuestionService,
            BillingService billingService,
            ClaimService claimService,
            QuestionReportService questionReportService,
            QuranSettingsService quranSettingsService
    ) {
        this.dashboardService = dashboardService;
        this.aiQuestionService = aiQuestionService;
        this.billingService = billingService;
        this.claimService = claimService;
        this.questionReportService = questionReportService;
        this.quranSettingsService = quranSettingsService;
    }

    @GetMapping
    public ApiDtos.DashboardResponse getDashboard() {
        return dashboardService.dashboard();
    }

    @PostMapping("/generation-mode")
    public ApiDtos.DashboardResponse updateGenerationMode(@Valid @RequestBody ApiDtos.UpdateGenerationModeRequest request) {
        try {
            AiQuestionService.GenerationMode mode = AiQuestionService.GenerationMode.valueOf(request.getMode().trim().toUpperCase());
            if (mode != AiQuestionService.GenerationMode.FALLBACK_ONLY) {
                throw new IllegalArgumentException("Les sessions utilisent toujours la banque locale.");
            }
            aiQuestionService.setGenerationMode(mode);
            return dashboardService.dashboard();
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }

    @PostMapping("/question-bank/load")
    public ApiDtos.DashboardResponse loadQuestionBank(
            @RequestBody(required = false) ApiDtos.LoadQuestionBankRequest request
    ) {
        if (!aiQuestionService.isOpenAiConfigured()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "OpenAI non configurée : définissez OPENAI_API_KEY avec une clé valide.");
        }
        try {
            Integer perLanguage = request == null ? null : request.getQuestionsPerLanguage();
            return dashboardService.loadQuestionBank(perLanguage);
        } catch (IllegalStateException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }

    @PostMapping("/billing-mode")
    public ApiDtos.DashboardResponse updateBillingMode(@Valid @RequestBody ApiDtos.UpdateBillingModeRequest request) {
        try {
            BillingService.MonetizationMode mode = BillingService.MonetizationMode.valueOf(request.getMode().trim().toUpperCase());
            billingService.setMonetizationMode(mode);
            return dashboardService.dashboard();
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mode billing invalide. Utilise LIMITED ou UNLIMITED_FREE.");
        }
    }

    @PostMapping("/quran-settings")
    public ApiDtos.DashboardResponse updateQuranSettings(@Valid @RequestBody ApiDtos.UpdateQuranSettingsRequest request) {
        if (request.getDailyLimitGuest() != null && request.getDailyLimitGuest() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "dailyLimitGuest doit être >= 0.");
        }
        if (request.getDailyLimitSimpleUser() != null && request.getDailyLimitSimpleUser() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "dailyLimitSimpleUser doit être >= 0.");
        }
        if (request.getDailyLimitSchool() != null && request.getDailyLimitSchool() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "dailyLimitSchool doit être >= 0.");
        }
        if (request.getMaxVersesPerSession() != null && request.getMaxVersesPerSession() < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "maxVersesPerSession doit être >= 1.");
        }
        if (request.getMaxRecordingSeconds() != null && request.getMaxRecordingSeconds() < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "maxRecordingSeconds doit être >= 1.");
        }
        quranSettingsService.update(request);
        return dashboardService.dashboard();
    }

    @PostMapping("/claims")
    public ApiDtos.ClaimView submitClaim(@Valid @RequestBody ApiDtos.SubmitClaimRequest request) {
        var created = claimService.submit(
                request.getSessionId(),
                request.getPlayerId(),
                request.getPlayerName(),
                request.getQuestionId(),
                request.getQuestionText(),
                request.getUserSelectedAnswer(),
                request.getSiteCorrectAnswer(),
                request.getOtherChoices(),
                request.getMessage()
        );
        return ApiDtos.ClaimView.builder()
                .id(created.id())
                .sessionId(created.sessionId())
                .playerId(created.playerId())
                .playerName(created.playerName())
                .questionId(created.questionId())
                .questionText(created.questionText())
                .userSelectedAnswer(created.userSelectedAnswer())
                .siteCorrectAnswer(created.siteCorrectAnswer())
                .otherChoices(created.otherChoices())
                .message(created.message())
                .read(created.read())
                .createdAt(created.createdAt())
                .build();
    }

    @PostMapping("/claims/read")
    public ApiDtos.DashboardResponse markClaimRead(@Valid @RequestBody ApiDtos.MarkClaimReadRequest request) {
        claimService.markRead(request.getClaimId());
        return dashboardService.dashboard();
    }

    @GetMapping("/generated-questions/{questionId}")
    public ApiDtos.GeneratedQuestionDetailView getGeneratedQuestion(@PathVariable Long questionId) {
        return questionReportService.getQuestionForEdit(questionId);
    }

    @PostMapping("/generated-questions/{questionId}/correct")
    public ApiDtos.DashboardResponse correctGeneratedQuestion(
            @PathVariable Long questionId,
            @Valid @RequestBody ApiDtos.CorrectGeneratedQuestionRequest request
    ) {
        questionReportService.correctGeneratedQuestion(questionId, request);
        return dashboardService.dashboard();
    }

    @PostMapping("/question-reports/{reportId}/read")
    public ApiDtos.DashboardResponse markQuestionReportRead(@PathVariable Long reportId) {
        questionReportService.markReportRead(reportId);
        return dashboardService.dashboard();
    }
}
