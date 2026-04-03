package com.sabaa.quiz.malekgpt;

import com.sabaa.quiz.malekgpt.dto.AskRequest;
import com.sabaa.quiz.malekgpt.dto.AskResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AskController {

    private final RagService ragService;

    public AskController(RagService ragService) {
        this.ragService = ragService;
    }

    /**
     * RAG MalekGPT : question utilisateur → retrieval sur les PDF indexés → réponse contrainte au contexte.
     */
    @PostMapping("/ask")
    public AskResponse ask(@Valid @RequestBody AskRequest request) {
        return ragService.ask(request.question());
    }
}
