package com.sabaa.quiz.malekgpt;

import com.sabaa.quiz.malekgpt.dto.AskResponse;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.query.Query;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RagService {

    private static final Logger log = LoggerFactory.getLogger(RagService.class);

    public static final String NOT_IN_SOURCES_FR =
            "Je ne trouve pas cette information dans les sources de l'Imam Malik.";

    private static final String SYSTEM_PROMPT = """
            You are MalekGPT, an Islamic assistant specialized in the teachings of Imam Malik and the Maliki school context.

            Answer ONLY using the provided context excerpts below. If the answer is not contained in those excerpts, reply exactly with:
            """ + NOT_IN_SOURCES_FR + """

            Rules:
            - Do NOT invent religious rulings or Quran/hadith citations that are not implied by the context.
            - Be respectful, measured, and precise. You may answer in the same language as the user question (French, Arabic, or English).
            - When the context supports it, mention the document name (from the context headers) as source indication.
            """;

    private final MalekGptProperties properties;
    private final InMemoryEmbeddingStore<TextSegment> embeddingStore;
    private final EmbeddingModel embeddingModel;
    private final ChatModel chatModel;
    private final String openAiApiKey;
    private final Map<String, AskResponse> responseCache = new ConcurrentHashMap<>();

    public RagService(
            MalekGptProperties properties,
            @Qualifier("malekEmbeddingStore") InMemoryEmbeddingStore<TextSegment> embeddingStore,
            @Qualifier("malekEmbeddingModel") EmbeddingModel embeddingModel,
            @Qualifier("malekChatModel") ChatModel chatModel,
            @Value("${spring.ai.openai.api-key:}") String openAiApiKey
    ) {
        this.properties = properties;
        this.embeddingStore = embeddingStore;
        this.embeddingModel = embeddingModel;
        this.chatModel = chatModel;
        this.openAiApiKey = openAiApiKey;
    }

    public AskResponse ask(String rawQuestion) {
        if (!properties.isEnabled()) {
            return new AskResponse("MalekGPT est désactivé sur ce serveur.", List.of());
        }
        if (!MalekGptSupport.hasUsableOpenAiKey(openAiApiKey)) {
            throw new MalekGptNotConfiguredException(
                    "OpenAI non configurée : définissez OPENAI_API_KEY (ou spring.ai.openai.api-key) avec une clé valide."
            );
        }

        String question = rawQuestion.trim();
        String cacheKey = question.toLowerCase(Locale.ROOT);
        if (properties.getResponseCacheMaxEntries() > 0) {
            AskResponse hit = responseCache.get(cacheKey);
            if (hit != null) {
                log.debug("MalekGPT cache hit");
                return hit;
            }
        }

        EmbeddingStoreContentRetriever.EmbeddingStoreContentRetrieverBuilder retrieverBuilder =
                EmbeddingStoreContentRetriever.builder()
                        .embeddingStore(embeddingStore)
                        .embeddingModel(embeddingModel)
                        .maxResults(properties.getTopK());
        if (properties.getMinScore() > 0) {
            retrieverBuilder.minScore(properties.getMinScore());
        }
        List<Content> contents = retrieverBuilder.build().retrieve(Query.from(question));
        if (contents.isEmpty()) {
            log.warn(
                    "MalekGPT: aucun extrait pour cette question (index vide ou scores sous le seuil). "
                            + "minScore configuré={}, topK={}. Vérifier les logs au démarrage : ligne « … PDF indexé ».",
                    properties.getMinScore() > 0 ? properties.getMinScore() : "(désactivé)",
                    properties.getTopK()
            );
            AskResponse r = new AskResponse(
                    "Aucun passage pertinent n’a été trouvé dans les PDF indexés. "
                            + "Causes fréquentes : (1) l’indexation au démarrage a échoué — vérifie les logs pour "
                            + "« MalekGPT » et la ligne confirmant l’index ; (2) le seuil de similarité était trop "
                            + "élevé — par défaut il est maintenant désactivé (min-score=0). "
                            + "Redémarre l’API après avoir mis tes PDF dans `src/main/resources/docs/`. "
                            + "Tu peux reformuler la question (ex. « Mouwatta », « Muwatta », « ouvrage de Malik »).",
                    List.of()
            );
            putInCache(cacheKey, r);
            return r;
        }

        String contextBlock = buildContextBlock(contents);
        List<String> sources = extractSources(contents);

        UserMessage userMessage = UserMessage.from(
                "Context excerpts (use only this material):\n\n"
                        + contextBlock
                        + "\n\nUser question:\n"
                        + question
        );

        ChatRequest request = ChatRequest.builder()
                .messages(
                        SystemMessage.from(SYSTEM_PROMPT),
                        userMessage
                )
                .build();

        ChatResponse chatResponse = chatModel.chat(request);
        String answer = chatResponse.aiMessage() != null ? chatResponse.aiMessage().text() : "";
        if (answer.isBlank()) {
            answer = NOT_IN_SOURCES_FR;
        }

        AskResponse out = new AskResponse(answer.trim(), List.copyOf(sources));
        putInCache(cacheKey, out);
        log.info("MalekGPT: question répondue ({} source(s) affichée(s)).", sources.size());
        return out;
    }

    private void putInCache(String key, AskResponse r) {
        int max = properties.getResponseCacheMaxEntries();
        if (max <= 0) {
            return;
        }
        if (responseCache.size() >= max) {
            responseCache.clear();
        }
        responseCache.put(key, r);
    }

    private static String buildContextBlock(List<Content> contents) {
        StringBuilder sb = new StringBuilder();
        int i = 1;
        for (Content c : contents) {
            TextSegment seg = c.textSegment();
            String file = seg.metadata().getString("source_file");
            if (file == null) {
                file = seg.metadata().getString("file_name");
            }
            sb.append("--- Excerpt ").append(i++);
            if (file != null) {
                sb.append(" [").append(file).append("]");
            }
            sb.append(" ---\n");
            sb.append(seg.text().trim()).append("\n\n");
        }
        return sb.toString().trim();
    }

    private static List<String> extractSources(List<Content> contents) {
        Set<String> seen = new LinkedHashSet<>();
        for (Content c : contents) {
            TextSegment seg = c.textSegment();
            String file = seg.metadata().getString("source_file");
            if (file == null) {
                file = seg.metadata().getString("file_name");
            }
            if (file != null && !file.isBlank()) {
                seen.add(file);
            }
        }
        return new ArrayList<>(seen);
    }
}
