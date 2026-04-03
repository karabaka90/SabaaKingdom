package com.sabaa.quiz.malekgpt;

import dev.langchain4j.data.document.BlankDocumentException;
import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiTokenCountEstimator;
import dev.langchain4j.store.embedding.EmbeddingStoreIngestor;
import dev.langchain4j.store.embedding.IngestionResult;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.document.parser.apache.pdfbox.ApachePdfBoxDocumentParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Indexation au démarrage : PDF dans {@code classpath:docs/} → découpage → embeddings → magasin en mémoire.
 */
@Service
public class DocumentIngestService implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DocumentIngestService.class);

    private final MalekGptProperties properties;
    private final InMemoryEmbeddingStore<TextSegment> embeddingStore;
    private final EmbeddingModel embeddingModel;
    private final String openAiApiKey;

    public DocumentIngestService(
            MalekGptProperties properties,
            @Qualifier("malekEmbeddingStore") InMemoryEmbeddingStore<TextSegment> embeddingStore,
            @Qualifier("malekEmbeddingModel") EmbeddingModel embeddingModel,
            @Value("${spring.ai.openai.api-key:}") String openAiApiKey
    ) {
        this.properties = properties;
        this.embeddingStore = embeddingStore;
        this.embeddingModel = embeddingModel;
        this.openAiApiKey = openAiApiKey;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.isEnabled() || !properties.isIngestOnStartup()) {
            log.info("MalekGPT: indexation désactivée (enabled={}, ingestOnStartup={}).",
                    properties.isEnabled(), properties.isIngestOnStartup());
            return;
        }
        if (!MalekGptSupport.hasUsableOpenAiKey(openAiApiKey)) {
            log.warn("MalekGPT: pas de clé OpenAI utilisable — indexation PDF ignorée.");
            return;
        }
        try {
            List<Document> documents = loadPdfDocumentsFromClasspath();
            if (documents.isEmpty()) {
                log.warn("MalekGPT: aucun PDF dans classpath:docs/ — ajoutez des sources (ex. al-Muwatta) puis redémarrez.");
                return;
            }
            EmbeddingStoreIngestor ingestor = EmbeddingStoreIngestor.builder()
                    .embeddingModel(embeddingModel)
                    .embeddingStore(embeddingStore)
                    .documentSplitter(DocumentSplitters.recursive(
                            900,
                            120,
                            new OpenAiTokenCountEstimator(properties.getChatModel())
                    ))
                    .build();
            IngestionResult ingestionResult = ingestor.ingest(documents);
            log.info("MalekGPT: {} document(s) PDF indexé(s). Usage embeddings: {}.",
                    documents.size(),
                    ingestionResult.tokenUsage() != null ? ingestionResult.tokenUsage() : "non rapporté");
        } catch (Exception e) {
            log.error("MalekGPT: échec indexation PDF: {}", e.getMessage(), e);
        }
    }

    private List<Document> loadPdfDocumentsFromClasspath() throws Exception {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] resources = resolver.getResources("classpath:docs/**/*.pdf");
        log.info("MalekGPT: {} entrée(s) classpath pour docs/**/*.pdf.", resources.length);
        List<Document> out = new ArrayList<>();
        Set<String> seenNames = new LinkedHashSet<>();
        ApachePdfBoxDocumentParser parser = new ApachePdfBoxDocumentParser();
        for (Resource res : resources) {
            if (!res.exists() || !res.isReadable()) {
                continue;
            }
            String name = res.getFilename() != null ? res.getFilename() : res.getDescription();
            if (!name.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
                continue;
            }
            if (!seenNames.add(name)) {
                log.info("MalekGPT: doublon ignoré pour « {} » (même nom sur plusieurs classpath).", name);
                continue;
            }
            try (InputStream in = res.getInputStream()) {
                byte[] raw = in.readAllBytes();
                String text = extractPdfText(parser, raw, name);
                if (text == null || text.isBlank()) {
                    log.warn("MalekGPT: texte vide après extraction pour « {} » — fichier ignoré.", name);
                    continue;
                }
                Metadata meta = Metadata.from(Map.of("source_file", name));
                Document doc = Document.from(text, meta);
                out.add(doc);
                log.info("MalekGPT: chargé « {} » ({} caractères).", name, doc.text().length());
            }
        }
        return out;
    }

    private static String extractPdfText(ApachePdfBoxDocumentParser parser, byte[] raw, String name) throws IOException {
        try (InputStream in = new ByteArrayInputStream(raw)) {
            Document parsed = parser.parse(in);
            return parsed.text();
        } catch (BlankDocumentException e) {
            log.warn("MalekGPT: parseur LangChain4j sans texte pour « {} » — repli PDFTextStripper.", name);
            try (PDDocument pdf = PDDocument.load(new ByteArrayInputStream(raw))) {
                PDFTextStripper stripper = new PDFTextStripper();
                return stripper.getText(pdf);
            }
        }
    }
}
