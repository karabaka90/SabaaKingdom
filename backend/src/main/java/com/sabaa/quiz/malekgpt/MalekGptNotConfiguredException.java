package com.sabaa.quiz.malekgpt;

/** Levée lorsque la clé OpenAI est absente ou factice — pas de RAG ni d’appel modèle. */
public class MalekGptNotConfiguredException extends RuntimeException {
    public MalekGptNotConfiguredException(String message) {
        super(message);
    }
}
