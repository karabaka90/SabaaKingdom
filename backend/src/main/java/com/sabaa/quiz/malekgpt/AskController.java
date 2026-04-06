package com.sabaa.quiz.malekgpt;

import com.sabaa.quiz.malekgpt.dto.AskRequest;
import com.sabaa.quiz.malekgpt.dto.AskResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AskController {

    private final RagService ragService;
    private final MalekGptQuotaService malekGptQuotaService;

    public AskController(RagService ragService, MalekGptQuotaService malekGptQuotaService) {
        this.ragService = ragService;
        this.malekGptQuotaService = malekGptQuotaService;
    }

    /**
     * RAG MalekGPT : question utilisateur → retrieval sur les PDF indexés → réponse contrainte au contexte.
     */
    @PostMapping("/ask")
    public AskResponse ask(@Valid @RequestBody AskRequest request, HttpServletRequest httpRequest) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        malekGptQuotaService.enforce(httpRequest, authentication);
        return ragService.ask(request.question());
    }
}
