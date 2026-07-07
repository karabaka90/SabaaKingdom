package com.sabaa.quiz.quran;

import com.openai.client.OpenAIClient;
import com.openai.models.audio.AudioModel;
import com.openai.models.audio.transcriptions.Transcription;
import com.openai.models.audio.transcriptions.TranscriptionCreateParams;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;

@Service
public class QuranWhisperService {

    private static final Logger log = LoggerFactory.getLogger(QuranWhisperService.class);

    private final QuranProperties properties;
    private final OpenAIClient openAIClient;
    private final String configuredApiKey;

    public QuranWhisperService(
            QuranProperties properties,
            @Autowired(required = false) OpenAIClient openAIClient,
            @Value("${spring.ai.openai.api-key:}") String configuredApiKey
    ) {
        this.properties = properties;
        this.openAIClient = openAIClient;
        this.configuredApiKey = configuredApiKey;
    }

    public String transcribe(byte[] audioBytes, String filename, String mimeType) {
        ensureConfigured();
        validateAudio(audioBytes);

        int attempts = properties.getRetryMaxAttempts();
        RuntimeException lastError = null;
        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                return callWhisper(audioBytes, filename);
            } catch (RuntimeException ex) {
                lastError = ex;
                log.warn("Whisper attempt {}/{} failed: {}", attempt, attempts, ex.getMessage());
                if (attempt < attempts) {
                    sleep(properties.getRetryBackoffMs() * attempt);
                }
            }
        }
        throw lastError != null ? lastError : new QuranNotConfiguredException("Transcription échouée.");
    }

    private String callWhisper(byte[] audioBytes, String filename) {
        String ext = extensionFromFilename(filename);
        Path temp = null;
        try {
            temp = Files.createTempFile("quran-recitation-", ext);
            Files.write(temp, audioBytes);

            TranscriptionCreateParams params = TranscriptionCreateParams.builder()
                    .model(AudioModel.WHISPER_1)
                    .file(temp)
                    .language(properties.getWhisperLanguage())
                    .build();

            Transcription transcription = openAIClient.audio().transcriptions().create(params).asTranscription();
            String text = transcription.text();
            if (text == null || text.isBlank()) {
                throw new IllegalArgumentException("Whisper n'a retourné aucun texte.");
            }
            log.debug("Whisper transcription length={}", text.length());
            return text.trim();
        } catch (Exception e) {
            if (e instanceof RuntimeException re) {
                throw re;
            }
            throw new IllegalStateException("Erreur transcription Whisper", e);
        } finally {
            if (temp != null) {
                try {
                    Files.deleteIfExists(temp);
                } catch (Exception ignored) {
                    log.debug("Temp audio file cleanup failed: {}", temp);
                }
            }
        }
    }

    private static String extensionFromFilename(String filename) {
        if (filename == null || !filename.contains(".")) {
            return ".webm";
        }
        return filename.substring(filename.lastIndexOf('.'));
    }

    private void ensureConfigured() {
        if (!properties.isEnabled()) {
            throw new QuranNotConfiguredException("Module Quran Learning désactivé.");
        }
        if (openAIClient == null || configuredApiKey == null || configuredApiKey.isBlank()
                || configuredApiKey.contains("placeholder")) {
            throw new QuranNotConfiguredException(
                    "OpenAI API key manquante. Définissez OPENAI_API_KEY pour la transcription Whisper."
            );
        }
    }

    private void validateAudio(byte[] audioBytes) {
        if (audioBytes == null || audioBytes.length == 0) {
            throw new IllegalArgumentException("Fichier audio vide.");
        }
        if (audioBytes.length > properties.getMaxAudioBytes()) {
            throw new IllegalArgumentException(
                    "Audio trop volumineux (max " + properties.getMaxAudioBytes() + " octets)."
            );
        }
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
