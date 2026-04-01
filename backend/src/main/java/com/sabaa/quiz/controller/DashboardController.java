package com.sabaa.quiz.controller;

import com.sabaa.quiz.dto.ApiDtos;
import com.sabaa.quiz.service.AiQuestionService;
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

    public DashboardController(DashboardService dashboardService, AiQuestionService aiQuestionService) {
        this.dashboardService = dashboardService;
        this.aiQuestionService = aiQuestionService;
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
}
