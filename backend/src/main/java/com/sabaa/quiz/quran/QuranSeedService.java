package com.sabaa.quiz.quran;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sabaa.quiz.quran.entity.QuranSurahEntity;
import com.sabaa.quiz.quran.entity.QuranVerseEntity;
import com.sabaa.quiz.quran.repository.QuranSurahRepository;
import com.sabaa.quiz.quran.repository.QuranVerseRepository;
import com.sabaa.quiz.quran.repository.ReadingResultEntityRepository;
import com.sabaa.quiz.quran.repository.ReadingSessionRepository;
import com.sabaa.quiz.quran.repository.UserQuranProgressRepository;
import com.sabaa.quiz.quran.repository.VerseProgressRepository;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Order(0)
public class QuranSeedService implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(QuranSeedService.class);
    private static final int EXPECTED_SURAHS = 114;

    private static final List<String> SEED_RESOURCES = List.of(
            "quran/hafs-full.json",
            "quran/qaloon-full.json",
            "quran/warsh-full.json"
    );

    private final QuranProperties properties;
    private final QuranSurahRepository surahRepository;
    private final QuranVerseRepository verseRepository;
    private final ReadingSessionRepository sessionRepository;
    private final ReadingResultEntityRepository resultRepository;
    private final VerseProgressRepository verseProgressRepository;
    private final UserQuranProgressRepository userProgressRepository;
    private final ObjectMapper objectMapper;
    private final EntityManager entityManager;

    public QuranSeedService(
            QuranProperties properties,
            QuranSurahRepository surahRepository,
            QuranVerseRepository verseRepository,
            ReadingSessionRepository sessionRepository,
            ReadingResultEntityRepository resultRepository,
            VerseProgressRepository verseProgressRepository,
            UserQuranProgressRepository userProgressRepository,
            ObjectMapper objectMapper,
            EntityManager entityManager
    ) {
        this.properties = properties;
        this.surahRepository = surahRepository;
        this.verseRepository = verseRepository;
        this.sessionRepository = sessionRepository;
        this.resultRepository = resultRepository;
        this.verseProgressRepository = verseProgressRepository;
        this.userProgressRepository = userProgressRepository;
        this.objectMapper = objectMapper;
        this.entityManager = entityManager;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!properties.isEnabled() || !properties.isSeedOnStartup()) {
            return;
        }
        log.info("Quran seed: checking riwayas HAFS, QALUN, WARSH");
        relaxLegacySurahUniqueConstraint();
        for (String resourcePath : SEED_RESOURCES) {
            try {
                seedResourceIfNeeded(resourcePath, false);
            } catch (Exception e) {
                log.error("Failed to load Quran seed {}", resourcePath, e);
            }
        }
    }

    private void relaxLegacySurahUniqueConstraint() {
        try {
            @SuppressWarnings("unchecked")
            List<String> names = entityManager.createNativeQuery("""
                    SELECT CONSTRAINT_NAME FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS
                    WHERE TABLE_NAME = 'QURAN_SURAHS' AND CONSTRAINT_TYPE = 'UNIQUE'
                    """).getResultList();
            for (String name : names) {
                if (name == null || name.toUpperCase().contains("NUMBER_RIWAYA")) {
                    continue;
                }
                try {
                    entityManager.createNativeQuery(
                            "ALTER TABLE quran_surahs DROP CONSTRAINT " + name
                    ).executeUpdate();
                    log.info("Dropped legacy quran_surahs constraint {}", name);
                } catch (Exception ex) {
                    log.debug("Could not drop constraint {}: {}", name, ex.getMessage());
                }
            }
        } catch (Exception ex) {
            log.debug("Constraint inspection skipped: {}", ex.getMessage());
        }
        try {
            entityManager.createNativeQuery(
                    "CREATE UNIQUE INDEX IF NOT EXISTS uq_quran_surahs_number_riwaya ON quran_surahs (surah_number, riwaya)"
            ).executeUpdate();
        } catch (Exception ignored) {
        }
    }

    private void seedResourceIfNeeded(String resourcePath, boolean afterFullReset) throws Exception {
        ClassPathResource resource = new ClassPathResource(resourcePath);
        if (!resource.exists()) {
            log.warn("Quran seed resource missing: {}", resourcePath);
            return;
        }

        JsonNode root = objectMapper.readTree(resource.getInputStream());
        String riwaya = QuranRiwaya.normalize(root.path("riwaya").asText(
                inferRiwayaFromPath(resourcePath)
        ));

        long existing = surahRepository.countByRiwaya(riwaya);
        if (existing >= EXPECTED_SURAHS) {
            return;
        }
        if (existing > 0) {
            log.info("Quran riwaya {} incomplete ({} surahs) — reseed", riwaya, existing);
        } else {
            log.info("Quran riwaya {} missing — seed from {}", riwaya, resourcePath);
        }

        clearRiwaya(riwaya);
        try {
            loadRoot(root, riwaya);
        } catch (DataIntegrityViolationException ex) {
            if (afterFullReset || !looksLikeLegacySingleRiwayaSchema(ex)) {
                throw ex;
            }
            log.warn("Legacy Quran schema detected — full catalog reset for multi-riwaya support");
            resetEntireCatalog();
            relaxLegacySurahUniqueConstraint();
            seedAllResourcesFresh();
            return;
        }
        log.info("Quran seed loaded: riwaya={}, surahs={}", riwaya, surahRepository.countByRiwaya(riwaya));
    }

    private void seedAllResourcesFresh() throws Exception {
        for (String resourcePath : SEED_RESOURCES) {
            seedResourceIfNeeded(resourcePath, true);
        }
    }

    private void resetEntireCatalog() {
        resultRepository.deleteAll();
        sessionRepository.deleteAll();
        verseProgressRepository.deleteAll();
        userProgressRepository.deleteAll();
        verseRepository.deleteAll();
        surahRepository.deleteAll();
        entityManager.flush();
        log.info("Quran catalog fully reset");
    }

    private static boolean looksLikeLegacySingleRiwayaSchema(DataIntegrityViolationException ex) {
        String msg = ex.getMostSpecificCause() != null
                ? ex.getMostSpecificCause().getMessage()
                : ex.getMessage();
        if (msg == null) {
            return false;
        }
        String lower = msg.toLowerCase();
        return lower.contains("surah_number") || lower.contains("quran_surahs");
    }

    private void loadRoot(JsonNode root, String riwaya) {
        for (JsonNode surahNode : root.get("surahs")) {
            QuranSurahEntity surah = surahRepository.save(QuranSurahEntity.builder()
                    .surahNumber(surahNode.get("number").asInt())
                    .nameAr(surahNode.get("nameAr").asText())
                    .nameEn(surahNode.path("nameEn").asText(null))
                    .nameFr(surahNode.path("nameFr").asText(null))
                    .verseCount(surahNode.get("verses").size())
                    .revelationType(surahNode.path("revelationType").asText("Meccan"))
                    .riwaya(riwaya)
                    .build());
            for (JsonNode verseNode : surahNode.get("verses")) {
                String text = verseNode.get("text").asText().replace("\uFEFF", "");
                verseRepository.save(QuranVerseEntity.builder()
                        .surah(surah)
                        .ayahNumber(verseNode.get("ayah").asInt())
                        .textUthmani(text)
                        .textSimple(text)
                        .build());
            }
        }
    }

    private void clearRiwaya(String riwaya) {
        surahRepository.deleteVersesByRiwaya(riwaya);
        surahRepository.deleteSurahsByRiwaya(riwaya);
        entityManager.flush();
    }

    private static String inferRiwayaFromPath(String resourcePath) {
        if (resourcePath.contains("hafs")) {
            return QuranRiwaya.HAFS;
        }
        if (resourcePath.contains("warsh")) {
            return QuranRiwaya.WARSH;
        }
        return QuranRiwaya.QALUN;
    }
}
