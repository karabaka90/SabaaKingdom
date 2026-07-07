package com.sabaa.quiz.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sabaa.quiz.model.GameEnums;
import com.sabaa.quiz.model.SessionModels.QuizQuestion;
import com.sabaa.quiz.util.QuestionSignatureUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeoutException;

@Service
public class AiQuestionService {
    private static final Logger log = LoggerFactory.getLogger(AiQuestionService.class);
    private static final int RECENT_WINDOW_SIZE = 40;
    private static final int MAX_OPENAI_CALLS_PER_SESSION = 1;
    private static final int MAX_SINGLE_RETRIES = 3;
    private static final int MAX_NETWORK_RETRIES = 1;
    private static final int NETWORK_BACKOFF_BASE_MS = 300;
    private static final int AVOID_LIST_LIMIT = 10;
    private static final int DEFAULT_OPENAI_TIMEOUT_SECONDS = 10;
    private static final String SYSTEM_PROMPT = """
            You are an Islamic quiz generator.
            Rules:
            - Questions must be based on Quran or authentic Hadith
            - Keep wording simple and clear
            - Each item: question, 4 choices, correctIndex (0-3)
            - Return STRICT JSON only, no markdown, no code fences, no extra text
            Batch format: {"questions":[{"question":"...","choices":["A","B","C","D"],"correctIndex":1}]}
            Single format: {"question":"...","choices":["A","B","C","D"],"correctIndex":1}
            """;
    public enum GenerationMode {
        FALLBACK_ONLY,
        OPENAI
    }
    public record GenerationReport(
            List<QuizQuestion> questions,
            String effectiveSource,
            int openAiCalls,
            int promptChars,
            int completionChars
    ) {
        public int estimatedPromptTokens() {
            return estimateTokens(promptChars);
        }

        public int estimatedCompletionTokens() {
            return estimateTokens(completionChars);
        }

        public int estimatedTotalTokens() {
            return estimatedPromptTokens() + estimatedCompletionTokens();
        }

        // Rough approximation: ~4 chars/token for mixed text.
        private static int estimateTokens(int chars) {
            if (chars <= 0) {
                return 0;
            }
            return (int) Math.ceil(chars / 4.0);
        }
    }

    private final ObjectProvider<ChatClient.Builder> chatClientBuilderProvider;
    private final ObjectMapper objectMapper;
    private final QuestionHistoryService questionHistoryService;
    private final GeneratedQuestionBankService generatedQuestionBankService;
    private final String configuredApiKey;
    private final int openAiTimeoutSeconds;
    private final SecureRandom random = new SecureRandom();
    private final ExecutorService openAiCallExecutor = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "openai-quiz-call");
        t.setDaemon(true);
        return t;
    });
    private final Map<String, Deque<String>> recentQuestionHistory = new ConcurrentHashMap<>();
    private final Map<String, String> cachedFallbackAvoid = new ConcurrentHashMap<>();
    private final Map<String, Set<String>> cachedFallbackSignatures = new ConcurrentHashMap<>();
    private final Map<String, List<FallbackQuestion>> cachedStaticFallbackBanks = new ConcurrentHashMap<>();
    private final Map<String, LevelDirectives> directiveCache = new ConcurrentHashMap<>();
    private volatile GenerationMode generationMode;
    private volatile BankLoadReport lastBankLoadReport;

    public record BankLoadReport(
            int questionsPerLanguage,
            int questionsRequestedTotal,
            int questionsAccepted,
            int openAiCalls,
            int promptChars,
            int completionChars,
            long durationMs,
            List<String> batchErrors
    ) {
        public int estimatedTotalTokens() {
            return (int) Math.ceil(promptChars / 4.0) + (int) Math.ceil(completionChars / 4.0);
        }
    }

    public AiQuestionService(
            ObjectProvider<ChatClient.Builder> chatClientBuilderProvider,
            ObjectMapper objectMapper,
            QuestionHistoryService questionHistoryService,
            GeneratedQuestionBankService generatedQuestionBankService,
            @Value("${spring.ai.openai.api-key:}") String configuredApiKey,
            @Value("${app.ai.default-generation-mode:OPENAI}") String defaultGenerationMode,
            @Value("${app.ai.openai-timeout-seconds:" + DEFAULT_OPENAI_TIMEOUT_SECONDS + "}") int openAiTimeoutSeconds
    ) {
        this.chatClientBuilderProvider = chatClientBuilderProvider;
        this.objectMapper = objectMapper;
        this.questionHistoryService = questionHistoryService;
        this.generatedQuestionBankService = generatedQuestionBankService;
        this.configuredApiKey = configuredApiKey == null ? "" : configuredApiKey.trim();
        this.generationMode = GenerationMode.FALLBACK_ONLY;
        this.openAiTimeoutSeconds = Math.max(5, Math.min(30, openAiTimeoutSeconds));
    }

    public BankLoadReport getLastBankLoadReport() {
        return lastBankLoadReport;
    }

    /**
     * Admin dashboard : génère des questions OpenAI et les enregistre dans {@code generated_questions}.
     * {@code questionsPerLanguage} réparties sur les 5 niveaux (ex. 50 → 10 par niveau × 3 langues).
     */
    public synchronized BankLoadReport loadQuestionBank(int questionsPerLanguage) {
        if (!isOpenAiConfigured()) {
            throw new IllegalStateException("OpenAI non configurée : impossible de charger la banque.");
        }
        int perLanguage = Math.max(5, Math.min(100, questionsPerLanguage));
        int perLevel = Math.max(1, perLanguage / GameEnums.LevelOption.values().length);
        int requestedTotal = perLanguage * GameEnums.LanguageOption.values().length;
        Instant started = Instant.now();
        int accepted = 0;
        int openAiCalls = 0;
        int promptChars = 0;
        int completionChars = 0;
        List<String> batchErrors = new ArrayList<>();
        for (GameEnums.LanguageOption language : GameEnums.LanguageOption.values()) {
            for (GameEnums.LevelOption level : GameEnums.LevelOption.values()) {
                try {
                    List<QuizQuestion> batch = generateBatchQuestions(language, level, perLevel, List.of());
                    if (lastPromptCharCount > 0 || lastCompletionCharCount > 0) {
                        openAiCalls++;
                        promptChars += lastPromptCharCount;
                        completionChars += lastCompletionCharCount;
                    }
                    accepted += batch.size();
                    log.info("Bank load {}_{}: {} question(s) accepted", language.name(), level.name(), batch.size());
                } catch (Exception ex) {
                    String msg = language.name() + "_" + level.name() + ": " + ex.getMessage();
                    batchErrors.add(msg);
                    log.warn("Bank load failed for {}_{}: {}", language.name(), level.name(), ex.getMessage());
                }
            }
        }
        long durationMs = java.time.Duration.between(started, Instant.now()).toMillis();
        BankLoadReport report = new BankLoadReport(
                perLanguage,
                requestedTotal,
                accepted,
                openAiCalls,
                promptChars,
                completionChars,
                durationMs,
                List.copyOf(batchErrors)
        );
        lastBankLoadReport = report;
        log.info("Bank load finished: {} accepted / {} requested, {} OpenAI call(s), {} ms",
                accepted, requestedTotal, openAiCalls, durationMs);
        return report;
    }

    @PostConstruct
    void warmDirectiveCache() {
        for (GameEnums.LanguageOption language : GameEnums.LanguageOption.values()) {
            for (GameEnums.LevelOption level : GameEnums.LevelOption.values()) {
                String key = language.name() + "_" + level.name();
                directiveCache.put(key, new LevelDirectives(
                        styleDirective(level, language),
                        domainDirective(level, language),
                        difficultyDirective(level)
                ));
                List<FallbackQuestion> fallback = staticFallbackBank(language, level);
                cachedFallbackAvoid.put(key, joinLimited(
                        fallback.stream().map(FallbackQuestion::question).toList(),
                        AVOID_LIST_LIMIT
                ));
                Set<String> signatures = new HashSet<>();
                for (FallbackQuestion fq : fallback) {
                    signatures.add(signatureOf(fq.question()));
                }
                cachedFallbackSignatures.put(key, signatures);
                cachedStaticFallbackBanks.put(key, List.copyOf(fallback));
            }
        }
    }

    private record FallbackGenerationContext(
            String historyKey,
            List<FallbackQuestion> bank,
            Set<String> recentDbFingerprints,
            Deque<String> recentInMemory
    ) {}

    /**
     * Prépare banque + historique une seule fois par génération (évite N requêtes SQL).
     * {@code includeGeneratedFromDb=false} pour le mode fallback forcé dashboard (plus rapide).
     */
    private FallbackGenerationContext createFallbackContext(
            GameEnums.LanguageOption language,
            GameEnums.LevelOption level,
            boolean includeGeneratedFromDb
    ) {
        String historyKey = language.name() + "_" + level.name();
        List<FallbackQuestion> bank = new ArrayList<>(
                cachedStaticFallbackBanks.getOrDefault(historyKey, staticFallbackBank(language, level)));
        if (includeGeneratedFromDb) {
            for (GeneratedQuestionBankService.GeneratedEntry e : generatedQuestionBankService.list(historyKey)) {
                if (e.choices() != null && e.choices().size() == 4) {
                    bank.add(new FallbackQuestion(
                            e.question(),
                            e.choices(),
                            Math.max(0, Math.min(3, e.correctIndex()))));
                }
            }
        }
        Set<String> recentDb = new HashSet<>(
                questionHistoryService.recentFingerprints(historyKey, RECENT_WINDOW_SIZE));
        Deque<String> recentMem = recentQuestionHistory.computeIfAbsent(historyKey, k -> new ConcurrentLinkedDeque<>());
        return new FallbackGenerationContext(historyKey, bank, recentDb, recentMem);
    }

    private List<QuizQuestion> generateFallbackQuestions(
            GameEnums.LanguageOption language,
            GameEnums.LevelOption level,
            int totalCount,
            boolean includeGeneratedFromDb
    ) {
        FallbackGenerationContext ctx = createFallbackContext(language, level, includeGeneratedFromDb);
        List<QuizQuestion> out = new ArrayList<>(totalCount);
        for (int i = 0; i < totalCount; i++) {
            out.add(fallbackQuestion(language, level, i + 1, out, ctx));
        }
        return out;
    }

    private LevelDirectives directivesFor(GameEnums.LanguageOption language, GameEnums.LevelOption level) {
        return directiveCache.getOrDefault(
                language.name() + "_" + level.name(),
                new LevelDirectives(
                        styleDirective(level, language),
                        domainDirective(level, language),
                        difficultyDirective(level)
                )
        );
    }

    private record LevelDirectives(String style, String domains, String difficulty) {
    }

    private static GenerationMode parseDefaultGenerationMode(String raw) {
        if (raw == null || raw.isBlank()) {
            return GenerationMode.OPENAI;
        }
        try {
            return GenerationMode.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return GenerationMode.OPENAI;
        }
    }

    public boolean isOpenAiConfigured() {
        return !configuredApiKey.isBlank()
                && !"dev-local-placeholder".equalsIgnoreCase(configuredApiKey)
                && chatClientBuilderProvider.getIfAvailable() != null;
    }

    public GenerationMode getGenerationMode() {
        return generationMode;
    }

    public void setGenerationMode(GenerationMode generationMode) {
        if (generationMode != null) {
            this.generationMode = generationMode;
        }
    }

    public GenerationReport generateTenQuestionsReport(GameEnums.LanguageOption language, GameEnums.LevelOption level) {
        return generateQuestionsReport(language, level, 10);
    }

    /**
     * Génère exactement {@code totalCount} questions (10 ou 20 pour le lobby).
     */
    public GenerationReport generateQuestionsReport(
            GameEnums.LanguageOption language,
            GameEnums.LevelOption level,
            int totalCount
    ) {
        if (totalCount != 10 && totalCount != 20) {
            throw new IllegalArgumentException("Seuls 10 ou 20 questions sont supportés pour l’instant.");
        }
        List<QuizQuestion> fromBank = generateFallbackQuestions(language, level, totalCount, true);
        return new GenerationReport(fromBank, "BANK", 0, 0, 0);
    }

    public List<QuizQuestion> generateTenQuestions(GameEnums.LanguageOption language, GameEnums.LevelOption level) {
        return generateQuestionsReport(language, level, 10).questions();
    }

    private volatile int lastPromptCharCount = 0;
    private volatile int lastCompletionCharCount = 0;

    private List<QuizQuestion> generateBatchQuestions(
            GameEnums.LanguageOption language,
            GameEnums.LevelOption level,
            int count,
            List<QuizQuestion> sessionSoFar
    ) {
        lastPromptCharCount = 0;
        lastCompletionCharCount = 0;
        List<QuizQuestion> out = new ArrayList<>();
        try {
            String historyKey = language.name() + "_" + level.name();
            ChatClient.Builder builder = chatClientBuilderProvider.getIfAvailable();
            if (builder == null) {
                return out;
            }
            LevelDirectives directives = directivesFor(language, level);
            String fallbackAvoid = cachedFallbackAvoid.getOrDefault(historyKey, "");
            Set<String> fallbackSignatures = cachedFallbackSignatures.getOrDefault(historyKey, Set.of());
            String recentAvoid = joinLimited(
                    questionHistoryService.recentFingerprints(historyKey, AVOID_LIST_LIMIT),
                    AVOID_LIST_LIMIT
            );
            String generatedAvoid = joinLimited(
                    generatedQuestionBankService.recentQuestionTexts(historyKey, AVOID_LIST_LIMIT),
                    AVOID_LIST_LIMIT
            );
            String sessionAvoid = joinLimited(
                    sessionSoFar.stream().map(QuizQuestion::getContent).toList(),
                    AVOID_LIST_LIMIT
            );
            Set<String> generatedSignatures = generatedQuestionBankService.signatureSet(historyKey);
            Set<String> sessionSignatures = new HashSet<>();
            for (QuizQuestion q : sessionSoFar) {
                sessionSignatures.add(signatureOf(q.getContent()));
            }

            String userPrompt = """
                    Generate %d DIFFERENT multiple choice questions.
                    Language: %s
                    Level: %s
                    Level style: %s
                    Priority domains: %s
                    Difficulty: %s
                    Avoid session: %s
                    Avoid fallback: %s
                    Avoid generated: %s
                    Avoid recent fingerprints: %s
                    """.formatted(
                    count,
                    language.name(),
                    level.name(),
                    directives.style(),
                    directives.domains(),
                    directives.difficulty(),
                    sessionAvoid,
                    fallbackAvoid,
                    generatedAvoid,
                    recentAvoid
            );

            String text = callOpenAiWithRetry(builder, userPrompt, MAX_NETWORK_RETRIES);
            lastPromptCharCount = SYSTEM_PROMPT.length() + userPrompt.length();
            lastCompletionCharCount = text == null ? 0 : text.length();
            JsonNode root = objectMapper.readTree(extractJsonObject(sanitizeJson(text)));
            JsonNode arr = root.path("questions");
            if (!arr.isArray()) {
                return out;
            }
            Deque<String> recent = recentQuestionHistory.computeIfAbsent(historyKey, k -> new ConcurrentLinkedDeque<>());
            Set<String> batchSignatures = new HashSet<>();
            for (JsonNode node : arr) {
                if (out.size() >= count) {
                    break;
                }
                String content = node.path("question").asText();
                JsonNode choicesNode = node.path("choices");
                List<String> choices = new ArrayList<>();
                choicesNode.forEach(c -> choices.add(c.asText()));
                int correctIndex = node.path("correctIndex").asInt(0);
                String fp = signatureOf(content);
                boolean duplicateInFallback = fallbackSignatures.contains(fp);
                boolean duplicateInGenerated = generatedSignatures.contains(fp);
                boolean duplicateInBatch = !batchSignatures.add(fp);
                boolean duplicateInSession = sessionSignatures.contains(fp);
                boolean recentlyUsed = questionHistoryService.isUsedInRecentWindow(historyKey, fp, RECENT_WINDOW_SIZE);
                boolean inMemoryRecent = recent.contains(fp);
                if (content.isBlank()
                        || choices.size() != 4
                        || duplicateInBatch
                        || duplicateInSession
                        || recentlyUsed
                        || inMemoryRecent
                        || duplicateInFallback
                        || duplicateInGenerated) {
                    continue;
                }
                ShuffledChoices shuffled = shuffleChoices(choices, Math.max(0, Math.min(3, correctIndex)));
                rememberQuestion(historyKey, content);
                questionHistoryService.markUsed(historyKey, fp);
                generatedSignatures.add(fp);
                Optional<Long> bankIdOpt = generatedQuestionBankService.addIfNew(
                        historyKey, fp, content, shuffled.choices(), shuffled.correctIndex());
                out.add(QuizQuestion.builder()
                        .id(UUID.randomUUID().toString())
                        .bankQuestionId(bankIdOpt.orElse(null))
                        .content(content)
                        .choices(shuffled.choices())
                        .correctAnswer(shuffled.correctIndex())
                        .timerSeconds(5 + random.nextInt(16))
                        .answerMode(random.nextBoolean() ? GameEnums.AnswerMode.STANDARD : GameEnums.AnswerMode.SPEED)
                        .source(GameEnums.QuestionSource.OPENAI)
                        .build());
            }
        } catch (OpenAiCallTimeoutException ex) {
            log.warn("OpenAI quiz batch timed out after {}s ({} question(s) requested): {}",
                    openAiTimeoutSeconds, count, ex.getMessage());
        } catch (Exception ex) {
            log.warn("OpenAI quiz batch failed ({} question(s) requested): {}",
                    count, ex.getMessage());
        }
        return out;
    }

    private QuizQuestion generateOne(
            GameEnums.LanguageOption language,
            GameEnums.LevelOption level,
            int number,
            List<QuizQuestion> existing
    ) {
        lastPromptCharCount = 0;
        lastCompletionCharCount = 0;
        try {
            String historyKey = language.name() + "_" + level.name();
            FallbackGenerationContext fallbackCtx = createFallbackContext(language, level, true);
            LevelDirectives directives = directivesFor(language, level);
            String fallbackAvoid = cachedFallbackAvoid.getOrDefault(historyKey, "");
            Set<String> fallbackSignatures = cachedFallbackSignatures.getOrDefault(historyKey, Set.of());
            ChatClient.Builder builder = chatClientBuilderProvider.getIfAvailable();
            if (builder == null) {
                return fallbackQuestion(language, level, number, existing, fallbackCtx);
            }
            String avoid = joinLimited(existing.stream().map(QuizQuestion::getContent).toList(), AVOID_LIST_LIMIT);
            String recentAvoid = joinLimited(
                    questionHistoryService.recentFingerprints(historyKey, AVOID_LIST_LIMIT),
                    AVOID_LIST_LIMIT
            );
            String generatedAvoid = joinLimited(
                    generatedQuestionBankService.recentQuestionTexts(historyKey, AVOID_LIST_LIMIT),
                    AVOID_LIST_LIMIT
            );
            Set<String> generatedSignatures = generatedQuestionBankService.signatureSet(historyKey);
            Set<String> sessionSignatures = new HashSet<>();
            for (QuizQuestion q : existing) {
                sessionSignatures.add(signatureOf(q.getContent()));
            }
            for (int attempt = 0; attempt < MAX_SINGLE_RETRIES; attempt++) {
                String userPrompt = """
                        Generate 1 multiple choice question.
                        Language: %s
                        Level: %s
                        Level style: %s
                        Priority domains: %s
                        Difficulty: %s
                        Avoid previous: %s
                        Avoid fallback: %s
                        Avoid generated: %s
                        Avoid recent fingerprints: %s
                        """.formatted(
                        language.name(),
                        level.name(),
                        directives.style(),
                        directives.domains(),
                        directives.difficulty(),
                        avoid,
                        fallbackAvoid,
                        generatedAvoid,
                        recentAvoid
                );

                String text = callOpenAiWithRetry(builder, userPrompt, MAX_NETWORK_RETRIES);
                lastPromptCharCount = SYSTEM_PROMPT.length() + userPrompt.length();
                lastCompletionCharCount = text == null ? 0 : text.length();
                JsonNode node = objectMapper.readTree(extractJsonObject(sanitizeJson(text)));
                String content = node.path("question").asText();
                JsonNode choicesNode = node.path("choices");
                List<String> choices = new ArrayList<>();
                choicesNode.forEach(c -> choices.add(c.asText()));
                int correctIndex = node.path("correctIndex").asInt(0);
                String fp = signatureOf(content);
                Deque<String> recent = recentQuestionHistory.computeIfAbsent(historyKey, k -> new ConcurrentLinkedDeque<>());
                boolean duplicateInFallback = fallbackSignatures.contains(fp);
                boolean duplicateInGenerated = generatedSignatures.contains(fp);
                boolean duplicate = sessionSignatures.contains(fp);
                boolean recentlyUsed = questionHistoryService.isUsedInRecentWindow(historyKey, fp, RECENT_WINDOW_SIZE);
                boolean inMemoryRecent = recent.contains(fp);
                // First attempts are strict to force novelty; last attempts relax static-bank constraint to avoid all-fallback sessions.
                boolean strictNovelty = attempt < 6;
                if (content.isBlank()
                        || choices.size() != 4
                        || duplicate
                        || recentlyUsed
                        || inMemoryRecent
                        || (strictNovelty && duplicateInFallback)
                        || duplicateInGenerated) {
                    continue;
                }
                ShuffledChoices shuffled = shuffleChoices(choices, Math.max(0, Math.min(3, correctIndex)));
                rememberQuestion(historyKey, content);
                questionHistoryService.markUsed(historyKey, fp);
                generatedSignatures.add(fp);
                Optional<Long> bankIdOpt = generatedQuestionBankService.addIfNew(
                        historyKey,
                        fp,
                        content,
                        shuffled.choices(),
                        shuffled.correctIndex()
                );
                return QuizQuestion.builder()
                        .id(UUID.randomUUID().toString())
                        .bankQuestionId(bankIdOpt.orElse(null))
                        .content(content)
                        .choices(shuffled.choices())
                        .correctAnswer(shuffled.correctIndex())
                        .timerSeconds(5 + random.nextInt(16))
                        .answerMode(random.nextBoolean() ? GameEnums.AnswerMode.STANDARD : GameEnums.AnswerMode.SPEED)
                        .source(GameEnums.QuestionSource.OPENAI)
                        .build();
            }
            return fallbackQuestion(language, level, number, existing, fallbackCtx);
        } catch (Exception e) {
            FallbackGenerationContext ctx = createFallbackContext(language, level, true);
            return fallbackQuestion(language, level, number, existing, ctx);
        }
    }

    private String sanitizeJson(String input) {
        String t = input == null ? "" : input.trim();
        if (t.startsWith("```")) {
            int firstNewLine = t.indexOf('\n');
            int lastFence = t.lastIndexOf("```");
            if (firstNewLine > 0 && lastFence > firstNewLine) {
                t = t.substring(firstNewLine + 1, lastFence).trim();
            }
        }
        return t;
    }

    private String extractJsonObject(String input) {
        String t = input == null ? "" : input.trim();
        int first = t.indexOf('{');
        int last = t.lastIndexOf('}');
        if (first >= 0 && last > first) {
            return t.substring(first, last + 1);
        }
        return t;
    }

    private String joinLimited(List<String> values, int limit) {
        if (values == null || values.isEmpty() || limit <= 0) {
            return "";
        }
        List<String> compact = values.stream()
                .filter(v -> v != null && !v.isBlank())
                .map(String::trim)
                .distinct()
                .limit(limit)
                .toList();
        return String.join(" | ", compact);
    }

    private QuizQuestion fallbackQuestion(
            GameEnums.LanguageOption language,
            GameEnums.LevelOption level,
            int number,
            List<QuizQuestion> existing,
            FallbackGenerationContext ctx
    ) {
        String historyKey = ctx.historyKey();
        List<FallbackQuestion> bank = ctx.bank();
        Deque<String> recent = ctx.recentInMemory();
        List<FallbackQuestion> candidates = bank.stream()
                .filter(fq -> !recent.contains(signatureOf(fq.question())))
                .filter(fq -> !ctx.recentDbFingerprints().contains(signatureOf(fq.question())))
                .filter(fq -> existing.stream().noneMatch(eq -> eq.getContent().contains(fq.question())))
                .toList();
        List<FallbackQuestion> pickFrom = candidates.isEmpty()
                ? bank.stream()
                .filter(fq -> !recent.contains(signatureOf(fq.question())))
                .toList()
                : candidates;
        if (pickFrom.isEmpty()) {
            pickFrom = bank;
        }
        FallbackQuestion q = pickFrom.get(random.nextInt(pickFrom.size()));
        rememberQuestion(historyKey, q.question());
        String fp = signatureOf(q.question());
        questionHistoryService.markUsed(historyKey, fp);
        ctx.recentDbFingerprints().add(fp);
        int timer = 7 + random.nextInt(11);
        if (language == GameEnums.LanguageOption.ARABIC) {
            q = new FallbackQuestion(
                    "سؤال " + number + ": " + q.question(),
                    q.choices(),
                    q.correctIndex()
            );
        } else if (language == GameEnums.LanguageOption.ENGLISH) {
            q = new FallbackQuestion(
                    "Question " + number + ": " + q.question(),
                    q.choices(),
                    q.correctIndex()
            );
        } else {
            q = new FallbackQuestion(
                    "Question " + number + " : " + q.question(),
                    q.choices(),
                    q.correctIndex()
            );
        }
        ShuffledChoices shuffled = shuffleChoices(q.choices(), q.correctIndex());
        return QuizQuestion.builder()
                .id(UUID.randomUUID().toString())
                .content(q.question())
                .choices(shuffled.choices())
                .correctAnswer(shuffled.correctIndex())
                .timerSeconds(timer)
                .answerMode(random.nextBoolean() ? GameEnums.AnswerMode.STANDARD : GameEnums.AnswerMode.SPEED)
                .source(GameEnums.QuestionSource.FALLBACK)
                .build();
    }

    private String difficultyDirective(GameEnums.LevelOption level) {
        return switch (level) {
            case CHILD -> "very easy, foundational facts, simple wording, suitable for children";
            case ADULT -> "easy to medium, practical knowledge and basic references";
            case MUSLIM_PRO -> "medium, include context and precise but accessible concepts";
            case MUSLIM_PRO_MAX -> "difficult, nuanced distinctions and deeper understanding";
            case MUSLIM_PRO_MAX_PLUS -> "very difficult, analytical reasoning and advanced references";
        };
    }

    private String styleDirective(GameEnums.LevelOption level, GameEnums.LanguageOption language) {
        if (language == GameEnums.LanguageOption.ARABIC) {
            return switch (level) {
                case CHILD -> "سهل جدا";
                case ADULT -> "سهل إلى متوسط";
                case MUSLIM_PRO -> "متوسط";
                case MUSLIM_PRO_MAX -> "صعب";
                case MUSLIM_PRO_MAX_PLUS -> "صعب جدا";
            };
        }
        if (language == GameEnums.LanguageOption.FRENCH) {
            return switch (level) {
                case CHILD -> "facile";
                case ADULT -> "facile a moyen";
                case MUSLIM_PRO -> "moyen";
                case MUSLIM_PRO_MAX -> "difficile";
                case MUSLIM_PRO_MAX_PLUS -> "tres difficile";
            };
        }
        return switch (level) {
            case CHILD -> "easy";
            case ADULT -> "easy to medium";
            case MUSLIM_PRO -> "medium";
            case MUSLIM_PRO_MAX -> "difficult";
            case MUSLIM_PRO_MAX_PLUS -> "very difficult";
        };
    }

    private String domainDirective(GameEnums.LevelOption level, GameEnums.LanguageOption language) {
        if (language == GameEnums.LanguageOption.ARABIC) {
            return switch (level) {
                case CHILD ->
                        "قصص الأنبياء المبسطة، أركان الإسلام، أركان الإيمان، السور القصيرة مثل الفاتحة والإخلاص، حسن الخلق واحترام الوالدين";
                case ADULT ->
                        "الأنبياء، السور والآيات، أحاديث بسيطة، فقه أساسي (الصلاة والصيام)، التاريخ الإسلامي";
                case MUSLIM_PRO ->
                        "التفسير، شرح الحديث، فقه مفصل، العقيدة الأساسية، الصحابة";
                case MUSLIM_PRO_MAX ->
                        "العقيدة المتقدمة، الفقه المقارن، التاريخ الإسلامي التفصيلي، التسلسل الزمني للأحداث، علوم الحديث";
                case MUSLIM_PRO_MAX_PLUS ->
                        "تفسير معمق، أصول الفقه، عقيدة متقدمة، سير مفصلة، أسئلة تحليلية/خادعة";
            };
        }
        if (language == GameEnums.LanguageOption.FRENCH) {
            return switch (level) {
                case CHILD ->
                        "Prophetes (histoires simples), Piliers de l'Islam, Piliers de la Foi, Sourates courtes (Al-Fatiha, Al-Ikhlas), Bon comportement";
                case ADULT ->
                        "Prophetes, Sourates et versets, Hadith simples, Fiqh de base (priere, jeune), Histoire islamique";
                case MUSLIM_PRO ->
                        "Tafsir (explication versets), Hadith (signification), Fiqh detaille, Aqida (bases), Compagnons (Sahaba)";
                case MUSLIM_PRO_MAX ->
                        "Aqida avancee, Fiqh compare, Histoire islamique detaillee, Chronologie des evenements, Sciences du Hadith";
                case MUSLIM_PRO_MAX_PLUS ->
                        "Tafsir approfondi, Usul al-fiqh, Aqida avancee, Biographies detaillees, Questions pieges et reflexion";
            };
        }
        return switch (level) {
            case CHILD ->
                    "Prophets (simple stories), Pillars of Islam, Pillars of Faith, short surahs (Al-Fatiha, Al-Ikhlas), good manners";
            case ADULT ->
                    "Prophets, surahs and verses, simple hadith, basic fiqh (prayer, fasting), Islamic history";
            case MUSLIM_PRO ->
                    "Tafsir, hadith meanings, detailed fiqh, aqida basics, companions (Sahaba)";
            case MUSLIM_PRO_MAX ->
                    "advanced aqida, comparative fiqh, detailed Islamic history, event chronology, hadith sciences";
            case MUSLIM_PRO_MAX_PLUS ->
                    "deep tafsir, usul al-fiqh, advanced aqida, detailed biographies, trick/reflection questions";
        };
    }

    private List<FallbackQuestion> staticFallbackBank(GameEnums.LanguageOption language, GameEnums.LevelOption level) {
        boolean hard = switch (level) {
            case MUSLIM_PRO, MUSLIM_PRO_MAX, MUSLIM_PRO_MAX_PLUS -> true;
            default -> false;
        };
        boolean medium = level == GameEnums.LevelOption.ADULT;
        if (language == GameEnums.LanguageOption.ARABIC) {
            if (hard) {
                return List.of(
                        new FallbackQuestion("ما معنى «السبع المثاني» في سورة الحجر غالبًا؟", List.of("السور الطوال", "الفاتحة", "المعوذات", "الناسخ والمنسوخ"), 1),
                        new FallbackQuestion("ما المقصود بالإحسان في حديث جبريل؟", List.of("كثرة الصدقة", "أن تعبد الله كأنك تراه", "ترك الطعام", "السفر للحج"), 1),
                        new FallbackQuestion("أي صحابي اشتهر بلقب «الفاروق»؟", List.of("عمر بن الخطاب", "أبو بكر", "عثمان", "علي"), 0),
                        new FallbackQuestion("ما حكم الوتر عند جمهور العلماء؟", List.of("واجب", "سنة مؤكدة", "فرض عين", "مكروه"), 1),
                        new FallbackQuestion("ما اسم السورة التي لا تبدأ بالبسملة؟", List.of("التوبة", "يونس", "هود", "الأنفال"), 0),
                        new FallbackQuestion("في الزكاة، النصاب في الذهب يقارب:", List.of("20 مثقالاً", "40 مثقالاً", "5 مثاقيل", "100 مثقال"), 0),
                        new FallbackQuestion("ما ترتيب الخلفاء الراشدين الصحيح؟", List.of("أبو بكر ثم عمر ثم عثمان ثم علي", "عمر ثم أبو بكر ثم عثمان ثم علي", "أبو بكر ثم عثمان ثم عمر ثم علي", "علي ثم عثمان ثم عمر ثم أبو بكر"), 0),
                        new FallbackQuestion("أي سورة تُسمى قلب القرآن؟", List.of("يس", "الرحمن", "الملك", "الكهف"), 0),
                        new FallbackQuestion("ما المقصود بسجود السهو؟", List.of("سجود التلاوة", "جبر خلل الصلاة", "سجود الشكر", "قيام الليل"), 1),
                        new FallbackQuestion("في صلاة الجمعة، الخطبة تكون:", List.of("بعد الصلاة", "قبل الصلاة", "عند الشروق", "ليلًا"), 1)
                );
            }
            if (medium) {
                return List.of(
                        new FallbackQuestion("كم عدد أبواب الجنة المذكورة في الحديث؟", List.of("6", "7", "8", "9"), 2),
                        new FallbackQuestion("أي سورة تتحدث عن أهل الكهف؟", List.of("الكهف", "مريم", "الأنبياء", "يس"), 0),
                        new FallbackQuestion("ما معنى الزكاة إجمالًا؟", List.of("الدعاء", "النماء والطهارة", "السفر", "البيع"), 1),
                        new FallbackQuestion("من أول من أسلم من الرجال؟", List.of("أبو بكر", "عمر", "عثمان", "علي"), 0),
                        new FallbackQuestion("كم عدد ركعات صلاة المغرب؟", List.of("2", "3", "4", "5"), 1),
                        new FallbackQuestion("ما اسم ليلة عظيمة في رمضان؟", List.of("ليلة البركة", "ليلة القدر", "ليلة النصف", "ليلة الإسراء"), 1),
                        new FallbackQuestion("ما أول مسجد بُني في الإسلام؟", List.of("المسجد الحرام", "مسجد قباء", "المسجد الأقصى", "المسجد النبوي"), 1),
                        new FallbackQuestion("أي ركن يتعلق بزيارة البيت الحرام؟", List.of("الصلاة", "الحج", "الزكاة", "الشهادة"), 1),
                        new FallbackQuestion("إلى أي مدينة هاجر النبي ﷺ؟", List.of("مكة", "المدينة", "القدس", "الطائف"), 1),
                        new FallbackQuestion("كم عدد الصلوات المفروضة يوميًا؟", List.of("3", "4", "5", "6"), 2)
                );
            }
            return List.of(
                    new FallbackQuestion("ما هي أول سورة في القرآن؟", List.of("الفاتحة", "البقرة", "الإخلاص", "الناس"), 0),
                    new FallbackQuestion("كم عدد أركان الإسلام؟", List.of("3", "4", "5", "6"), 2),
                    new FallbackQuestion("ما اسم نبي الله الذي ابتلعه الحوت؟", List.of("يونس", "موسى", "إبراهيم", "نوح"), 0),
                    new FallbackQuestion("في أي شهر يصوم المسلمون؟", List.of("رمضان", "شوال", "محرم", "ذو القعدة"), 0),
                    new FallbackQuestion("كم عدد الصلوات المفروضة يوميًا؟", List.of("3", "4", "5", "6"), 2),
                    new FallbackQuestion("إلى أي مدينة هاجر النبي ﷺ؟", List.of("مكة", "المدينة", "القدس", "الطائف"), 1),
                    new FallbackQuestion("ما هي قبلة المسلمين؟", List.of("المسجد النبوي", "الكعبة", "الأقصى", "قبة الصخرة"), 1),
                    new FallbackQuestion("من هو أول نبي؟", List.of("آدم", "نوح", "إدريس", "إبراهيم"), 0),
                    new FallbackQuestion("ما اسم الكتاب المنزل على النبي ﷺ؟", List.of("التوراة", "الإنجيل", "الزبور", "القرآن"), 3),
                    new FallbackQuestion("كم عدد أيام الأسبوع؟", List.of("5", "6", "7", "8"), 2)
            );
        }
        if (language == GameEnums.LanguageOption.ENGLISH) {
            if (hard) {
                return List.of(
                        new FallbackQuestion("In common tafsir, 'seven oft-repeated' usually refers to:", List.of("Long surahs", "Al-Fatiha", "Mu'awwidhat", "Abrogated verses"), 1),
                        new FallbackQuestion("Ihsan in the Hadith of Jibril means:", List.of("Giving charity often", "Worship Allah as if you see Him", "Fasting daily", "Traveling for Hajj"), 1),
                        new FallbackQuestion("Who is known as Al-Farooq?", List.of("Umar ibn Al-Khattab", "Abu Bakr", "Uthman", "Ali"), 0),
                        new FallbackQuestion("Witr according to majority scholars is:", List.of("Obligatory", "Emphasized Sunnah", "Fard Ayn", "Disliked"), 1),
                        new FallbackQuestion("Which surah does not begin with Bismillah?", List.of("At-Tawbah", "Yunus", "Hud", "Al-Anfal"), 0),
                        new FallbackQuestion("Gold nisab in zakah is roughly:", List.of("20 mithqal", "40 mithqal", "5 mithqal", "100 mithqal"), 0),
                        new FallbackQuestion("Correct order of Rightly Guided Caliphs:", List.of("Abu Bakr, Umar, Uthman, Ali", "Umar, Abu Bakr, Uthman, Ali", "Abu Bakr, Uthman, Umar, Ali", "Ali, Uthman, Umar, Abu Bakr"), 0),
                        new FallbackQuestion("Which surah is often called the heart of the Quran?", List.of("Ya-Sin", "Ar-Rahman", "Al-Mulk", "Al-Kahf"), 0),
                        new FallbackQuestion("Sujud as-sahw is performed to:", List.of("Recite Quran", "Compensate prayer mistakes", "Thank for blessings", "Start night prayer"), 1),
                        new FallbackQuestion("In Friday prayer, the khutbah occurs:", List.of("After prayer", "Before prayer", "At sunrise", "At midnight"), 1)
                );
            }
            if (medium) {
                return List.of(
                        new FallbackQuestion("How many gates of Jannah are mentioned in hadith?", List.of("6", "7", "8", "9"), 2),
                        new FallbackQuestion("Which surah tells the story of the cave companions?", List.of("Al-Kahf", "Maryam", "Al-Anbiya", "Ya-Sin"), 0),
                        new FallbackQuestion("General meaning of zakah includes:", List.of("Travel", "Growth and purification", "Trade", "Debate"), 1),
                        new FallbackQuestion("First adult male to accept Islam:", List.of("Abu Bakr", "Umar", "Uthman", "Ali"), 0),
                        new FallbackQuestion("How many rak'ahs in Maghrib?", List.of("2", "3", "4", "5"), 1),
                        new FallbackQuestion("Great night in Ramadan is called:", List.of("Night of Blessing", "Laylat al-Qadr", "Mid-Sha'ban night", "Night Journey"), 1),
                        new FallbackQuestion("First mosque built in Islam:", List.of("Masjid al-Haram", "Quba Mosque", "Al-Aqsa", "Prophet's Mosque"), 1),
                        new FallbackQuestion("Which pillar includes visiting the Kaaba?", List.of("Salah", "Hajj", "Zakah", "Shahadah"), 1),
                        new FallbackQuestion("To which city did the Prophet migrate?", List.of("Makkah", "Madinah", "Jerusalem", "Taif"), 1),
                        new FallbackQuestion("How many obligatory daily prayers?", List.of("3", "4", "5", "6"), 2)
                );
            }
            return List.of(
                    new FallbackQuestion("Which surah opens the Quran?", List.of("Al-Fatiha", "Al-Baqara", "Al-Ikhlas", "An-Nas"), 0),
                    new FallbackQuestion("How many pillars of Islam are there?", List.of("3", "4", "5", "6"), 2),
                    new FallbackQuestion("Which prophet was swallowed by a whale?", List.of("Yunus", "Musa", "Ibrahim", "Nuh"), 0),
                    new FallbackQuestion("In which month do Muslims fast?", List.of("Ramadan", "Shawwal", "Muharram", "Dhul-Qadah"), 0),
                    new FallbackQuestion("How many obligatory daily prayers?", List.of("3", "4", "5", "6"), 2),
                    new FallbackQuestion("To which city did the Prophet migrate?", List.of("Makkah", "Madinah", "Jerusalem", "Taif"), 1),
                    new FallbackQuestion("What is the qiblah of Muslims?", List.of("Masjid Nabawi", "Kaaba", "Al-Aqsa", "Dome of the Rock"), 1),
                    new FallbackQuestion("Who is the first prophet?", List.of("Adam", "Nuh", "Idris", "Ibrahim"), 0),
                    new FallbackQuestion("What is the revealed book of Prophet Muhammad?", List.of("Torah", "Gospel", "Psalms", "Quran"), 3),
                    new FallbackQuestion("How many days are in a week?", List.of("5", "6", "7", "8"), 2)
            );
        }
        if (hard) {
            return mergeUnique(List.of(
                    new FallbackQuestion("Dans le tafsir classique, les « sept versets répétés » désignent surtout :", List.of("Les sourates longues", "Al-Fatiha", "Les mou'awwidhat", "Les versets abrogés"), 1),
                    new FallbackQuestion("L'ihsan dans le hadith de Jibril signifie :", List.of("Donner beaucoup", "Adorer Allah comme si tu Le voyais", "Jeûner tous les jours", "Voyager au Hajj"), 1),
                    new FallbackQuestion("Quel compagnon est surnommé Al-Farouq ?", List.of("Umar ibn Al-Khattab", "Abu Bakr", "Uthman", "Ali"), 0),
                    new FallbackQuestion("Le witr, selon la majorité des savants, est :", List.of("Obligatoire", "Sunnah fortement recommandée", "Fard ayn", "Détestable"), 1),
                    new FallbackQuestion("Quelle sourate ne commence pas par la basmala ?", List.of("At-Tawbah", "Yunus", "Hud", "Al-Anfal"), 0),
                    new FallbackQuestion("Le nisab de l'or en zakat est environ :", List.of("20 mithqal", "40 mithqal", "5 mithqal", "100 mithqal"), 0),
                    new FallbackQuestion("Ordre correct des califes bien guidés :", List.of("Abu Bakr, Umar, Uthman, Ali", "Umar, Abu Bakr, Uthman, Ali", "Abu Bakr, Uthman, Umar, Ali", "Ali, Uthman, Umar, Abu Bakr"), 0),
                    new FallbackQuestion("Quelle sourate est souvent appelée « cœur du Coran » ?", List.of("Ya-Sin", "Ar-Rahman", "Al-Mulk", "Al-Kahf"), 0),
                    new FallbackQuestion("Le sujoud as-sahw sert à :", List.of("Faire tilawa", "Compenser un oubli en prière", "Remercier après une faveur", "Commencer le qiyam"), 1),
                    new FallbackQuestion("Dans la prière du vendredi, la khutbah se fait :", List.of("Après la prière", "Avant la prière", "Au lever du soleil", "La nuit"), 1)
            ), extraFrenchHard());
        }
        if (medium) {
            return mergeUnique(List.of(
                    new FallbackQuestion("Combien de portes du Paradis sont mentionnées dans les hadiths ?", List.of("6", "7", "8", "9"), 2),
                    new FallbackQuestion("Quelle sourate raconte les gens de la caverne ?", List.of("Al-Kahf", "Maryam", "Al-Anbiya", "Ya-Sin"), 0),
                    new FallbackQuestion("Le sens général de la zakat est :", List.of("Voyage", "Croissance et purification", "Commerce", "Débat"), 1),
                    new FallbackQuestion("Premier homme adulte converti à l'Islam :", List.of("Abu Bakr", "Umar", "Uthman", "Ali"), 0),
                    new FallbackQuestion("Combien de raka'at dans la prière du Maghrib ?", List.of("2", "3", "4", "5"), 1),
                    new FallbackQuestion("La nuit immense du Ramadan est :", List.of("Nuit de bénédiction", "Laylat al-Qadr", "Nuit du milieu", "Nuit de l'ascension"), 1),
                    new FallbackQuestion("Première mosquée construite en Islam :", List.of("Masjid al-Haram", "Mosquée de Quba", "Al-Aqsa", "Mosquée du Prophète"), 1),
                    new FallbackQuestion("Quel pilier concerne la visite de la Kaaba ?", List.of("Salat", "Hajj", "Zakat", "Shahada"), 1),
                    new FallbackQuestion("Le Prophète a émigré vers :", List.of("Mecque", "Médine", "Jérusalem", "Taif"), 1),
                    new FallbackQuestion("Combien de prières obligatoires par jour ?", List.of("3", "4", "5", "6"), 2)
            ), extraFrenchMedium());
        }
        return mergeUnique(List.of(
                new FallbackQuestion("Quelle sourate ouvre le Coran ?", List.of("Al-Fatiha", "Al-Baqara", "Al-Ikhlas", "An-Nas"), 0),
                new FallbackQuestion("Combien y a-t-il de piliers de l'Islam ?", List.of("3", "4", "5", "6"), 2),
                new FallbackQuestion("Quel prophète a été avalé par un poisson ?", List.of("Yunus", "Moussa", "Ibrahim", "Nuh"), 0),
                new FallbackQuestion("Dans quel mois les musulmans jeûnent-ils ?", List.of("Ramadan", "Chawwal", "Mouharram", "Dhou al-Qi'da"), 0),
                new FallbackQuestion("Combien de prières obligatoires par jour ?", List.of("3", "4", "5", "6"), 2),
                new FallbackQuestion("Vers quelle ville le Prophète a-t-il émigré ?", List.of("Mecque", "Médine", "Jérusalem", "Taif"), 1),
                new FallbackQuestion("Quelle est la qibla des musulmans ?", List.of("Mosquée du Prophète", "Kaaba", "Al-Aqsa", "Dôme du Rocher"), 1),
                new FallbackQuestion("Qui est le premier prophète ?", List.of("Adam", "Nuh", "Idris", "Ibrahim"), 0),
                new FallbackQuestion("Quel est le Livre révélé au Prophète Muhammad ﷺ ?", List.of("Tawrat", "Injil", "Zabur", "Coran"), 3),
                new FallbackQuestion("Combien de jours y a-t-il dans une semaine ?", List.of("5", "6", "7", "8"), 2)
        ), extraFrenchEasy());
    }

    private List<FallbackQuestion> extraFrenchEasy() {
        return List.of(
                new FallbackQuestion("Combien de piliers de la foi en Islam ?", List.of("4", "5", "6", "7"), 2),
                new FallbackQuestion("Quelle sourate commence par « Louange a Allah » ?", List.of("Al-Fatiha", "Al-Mulk", "Al-Kawthar", "Al-Asr"), 0),
                new FallbackQuestion("Quel pilier de l'Islam concerne l'aumone obligatoire ?", List.of("Zakat", "Hajj", "Shahada", "Sawm"), 0),
                new FallbackQuestion("Le jeûne du Ramadan se fait principalement le :", List.of("Jour", "Soir", "Nuit", "Weekend"), 0),
                new FallbackQuestion("Quel comportement est recommande en Islam ?", List.of("Respecter ses parents", "Mentir", "Insulter", "Tromper"), 0),
                new FallbackQuestion("Combien de raka'at dans Fajr ?", List.of("2", "3", "4", "5"), 0),
                new FallbackQuestion("Quelle sourate courte parle de l'unicite d'Allah ?", List.of("Al-Ikhlas", "An-Nasr", "Al-Masad", "Al-Fil"), 0),
                new FallbackQuestion("Qui est le dernier prophete ?", List.of("Moussa", "Isa", "Muhammad ﷺ", "Ibrahim"), 2),
                new FallbackQuestion("Le Coran est recite en quelle langue d'origine ?", List.of("Arabe", "Francais", "Turc", "Urdu"), 0),
                new FallbackQuestion("Dire la verite est un comportement :", List.of("Mauvais", "Recommande", "Interdit", "Inutile"), 1)
        );
    }

    private List<FallbackQuestion> extraFrenchMedium() {
        return List.of(
                new FallbackQuestion("Quel est le nom de la bataille du fosse ?", List.of("Badr", "Uhud", "Al-Khandaq", "Hunayn"), 2),
                new FallbackQuestion("Dans quels mois se trouve le Ramadan selon le calendrier islamique ?", List.of("Solaire", "Lunaire", "Grégorien fixe", "Scolaire"), 1),
                new FallbackQuestion("La sourate Al-Asr insiste sur :", List.of("Le commerce", "Le temps et les bonnes oeuvres", "Le voyage", "La guerre"), 1),
                new FallbackQuestion("La priere du vendredi remplace quelle priere pour l'homme resident ?", List.of("Fajr", "Dhuhr", "Asr", "Isha"), 1),
                new FallbackQuestion("Quel compagnon fut le premier muezzin celebre ?", List.of("Bilal", "Abu Hurayra", "Ibn Abbas", "Khalid"), 0),
                new FallbackQuestion("Combien de jours de jeûne pendant Ramadan (en general) ?", List.of("29 ou 30", "31", "28", "40"), 0),
                new FallbackQuestion("La hijra correspond a l'emigration vers :", List.of("Jerusalem", "Medine", "Taif", "Yemen"), 1),
                new FallbackQuestion("La zakat purifie principalement :", List.of("Le corps", "Les biens", "Le sommeil", "Le voyage"), 1),
                new FallbackQuestion("La sourate Al-Kawthar comporte :", List.of("3 versets", "5 versets", "7 versets", "10 versets"), 0),
                new FallbackQuestion("Le hadith « Les actes valent par les intentions » est rapporte par :", List.of("Umar ibn Al-Khattab", "Ali", "Anas", "Ibn Masud"), 0)
        );
    }

    private List<FallbackQuestion> extraFrenchHard() {
        return List.of(
                new FallbackQuestion("En usul al-fiqh, l'ijma' signifie :", List.of("Opinion personnelle", "Consensus des savants qualifies", "Analogie individuelle", "Tradition culturelle"), 1),
                new FallbackQuestion("Quelle science etudie la chaine de transmission d'un hadith ?", List.of("Nahw", "Mustalah al-hadith", "Balagha", "Tafsir linguistique"), 1),
                new FallbackQuestion("Le qiyas en fiqh est :", List.of("Consensus", "Analogie juridique", "Annulation d'un texte", "Interet commercial"), 1),
                new FallbackQuestion("Parmi les objectifs de la sharia (maqasid), on retrouve la protection :", List.of("De la richesse uniquement", "De la foi, vie, raison, descendance, biens", "Des frontieres", "Des langues"), 1),
                new FallbackQuestion("Un hadith mutawatir est caracterise par :", List.of("Une seule chaine", "Transmission massive rendant le mensonge improbable", "Absence de chaine", "Recit poetique"), 1),
                new FallbackQuestion("Dans la chronologie, Uhud a lieu :", List.of("Avant Badr", "Apres Badr", "Apres la conquete de la Mecque", "Apres Tabuk"), 1),
                new FallbackQuestion("La croyance au qadar inclut :", List.of("Nier la science divine", "Affirmer la science et la volonte d'Allah", "Nier les causes", "Nier la responsabilite humaine"), 1),
                new FallbackQuestion("En fiqh compare, un avis rajih est :", List.of("Le plus faible", "Le plus preponderant selon les preuves", "Le plus populaire seulement", "Le plus ancien"), 1),
                new FallbackQuestion("La collecte officielle du mushaf final est finalisee sous :", List.of("Abu Bakr", "Umar", "Uthman", "Ali"), 2),
                new FallbackQuestion("Le terme nass indique en usul :", List.of("Un texte explicite probant", "Une coutume locale", "Une opinion sans preuve", "Un recit historique"), 0)
        );
    }

    private String signatureOf(String question) {
        return QuestionSignatureUtil.signatureOf(question);
    }

    private void rememberQuestion(String key, String question) {
        Deque<String> queue = recentQuestionHistory.computeIfAbsent(key, k -> new ConcurrentLinkedDeque<>());
        queue.addLast(signatureOf(question));
        while (queue.size() > 30) {
            queue.pollFirst();
        }
    }

    private List<FallbackQuestion> mergeUnique(List<FallbackQuestion> base, List<FallbackQuestion> extra) {
        LinkedHashSet<String> seen = new LinkedHashSet<>();
        List<FallbackQuestion> out = new ArrayList<>();
        List<FallbackQuestion> all = new ArrayList<>();
        all.addAll(base);
        all.addAll(extra);
        Collections.shuffle(all, random);
        for (FallbackQuestion q : all) {
            String sig = signatureOf(q.question());
            if (seen.add(sig)) {
                out.add(q);
            }
        }
        return out;
    }

    private ShuffledChoices shuffleChoices(List<String> choices, int correctIndex) {
        List<Integer> order = new ArrayList<>(List.of(0, 1, 2, 3));
        Collections.shuffle(order, random);
        List<String> shuffled = new ArrayList<>();
        int newCorrect = 0;
        for (int i = 0; i < order.size(); i++) {
            int src = order.get(i);
            shuffled.add(choices.get(src));
            if (src == correctIndex) {
                newCorrect = i;
            }
        }
        return new ShuffledChoices(shuffled, newCorrect);
    }

    private record FallbackQuestion(String question, List<String> choices, int correctIndex) {
    }

    private record ShuffledChoices(List<String> choices, int correctIndex) {
    }

    private String callOpenAiWithRetry(ChatClient.Builder builder, String userPrompt, int maxAttempts) {
        RuntimeException lastFailure = null;
        int attempts = Math.max(1, maxAttempts);
        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                return callOpenAiWithTimeout(builder, userPrompt);
            } catch (OpenAiCallTimeoutException ex) {
                throw ex;
            } catch (RuntimeException ex) {
                lastFailure = ex;
                if (!isTransientNetworkError(ex) || attempt >= attempts) {
                    throw ex;
                }
                sleepBackoff(attempt);
            }
        }
        throw lastFailure == null ? new IllegalStateException("OpenAI call failed unexpectedly.") : lastFailure;
    }

    private String callOpenAiWithTimeout(ChatClient.Builder builder, String userPrompt) {
        Future<String> future = openAiCallExecutor.submit(
                () -> builder.build().prompt().system(SYSTEM_PROMPT).user(userPrompt).call().content()
        );
        try {
            return future.get(openAiTimeoutSeconds, TimeUnit.SECONDS);
        } catch (TimeoutException ex) {
            future.cancel(true);
            throw new OpenAiCallTimeoutException(
                    "OpenAI quiz generation timed out after " + openAiTimeoutSeconds + "s"
            );
        } catch (ExecutionException ex) {
            Throwable cause = ex.getCause();
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new IllegalStateException("OpenAI call failed.", cause);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            future.cancel(true);
            throw new IllegalStateException("OpenAI call interrupted.", ex);
        }
    }

    private static final class OpenAiCallTimeoutException extends RuntimeException {
        private OpenAiCallTimeoutException(String message) {
            super(message);
        }
    }

    private boolean isTransientNetworkError(Throwable error) {
        Throwable current = error;
        while (current != null) {
            String message = current.getMessage();
            if (message != null) {
                String m = message.toLowerCase();
                if (m.contains("connection reset")
                        || m.contains("i/o error")
                        || m.contains("timed out")
                        || m.contains("timeout")
                        || m.contains("temporarily unavailable")
                        || m.contains("connection refused")
                        || m.contains("broken pipe")
                        || m.contains("unexpected end of file")) {
                    return true;
                }
            }
            current = current.getCause();
        }
        return false;
    }

    private void sleepBackoff(int attempt) {
        long base = (long) NETWORK_BACKOFF_BASE_MS * (1L << Math.max(0, attempt - 1));
        long jitter = ThreadLocalRandom.current().nextLong(80, 220);
        long waitMs = Math.min(2000L, base + jitter);
        try {
            Thread.sleep(waitMs);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }
}
