package com.sabaa.quiz.controller;

import com.sabaa.quiz.dto.ApiDtos;
import com.sabaa.quiz.service.AiQuestionService;
import com.sabaa.quiz.service.BillingService;
import com.sabaa.quiz.service.ClaimService;
import com.sabaa.quiz.service.DashboardService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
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

    public DashboardController(
            DashboardService dashboardService,
            AiQuestionService aiQuestionService,
            BillingService billingService,
            ClaimService claimService
    ) {
        this.dashboardService = dashboardService;
        this.aiQuestionService = aiQuestionService;
        this.billingService = billingService;
        this.claimService = claimService;
    }

    @GetMapping
    public ApiDtos.DashboardResponse getDashboard() {
        return dashboardService.dashboard();
    }

    @PostMapping("/generation-mode")
    public ApiDtos.DashboardResponse updateGenerationMode(@Valid @RequestBody ApiDtos.UpdateGenerationModeRequest request) {
        try {
            AiQuestionService.GenerationMode mode = AiQuestionService.GenerationMode.valueOf(request.getMode().trim().toUpperCase());
            aiQuestionService.setGenerationMode(mode);
            return dashboardService.dashboard();
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mode invalide. Utilise FALLBACK_ONLY ou OPENAI.");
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
}
