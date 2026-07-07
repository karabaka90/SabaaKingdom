package com.sabaa.quiz.quran;

import com.sabaa.quiz.auth.AppUserEntity;
import com.sabaa.quiz.quran.dto.QuranStatisticsDto;
import com.sabaa.quiz.quran.dto.UserProgressDto;
import com.sabaa.quiz.quran.dto.VerseProgressDto;
import com.sabaa.quiz.quran.entity.QuranVerseEntity;
import com.sabaa.quiz.quran.entity.UserQuranProgressEntity;
import com.sabaa.quiz.quran.entity.VerseProgressEntity;
import com.sabaa.quiz.quran.repository.ReadingResultEntityRepository;
import com.sabaa.quiz.quran.repository.UserQuranProgressRepository;
import com.sabaa.quiz.quran.repository.VerseProgressRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class QuranProgressService {

    private static final double MASTERY_THRESHOLD = 0.90;
    private static final ZoneId ZONE = ZoneId.systemDefault();

    private final QuranQuotaService quotaService;
    private final UserQuranProgressRepository userProgressRepository;
    private final VerseProgressRepository verseProgressRepository;
    private final ReadingResultEntityRepository resultRepository;

    public QuranProgressService(
            QuranQuotaService quotaService,
            UserQuranProgressRepository userProgressRepository,
            VerseProgressRepository verseProgressRepository,
            ReadingResultEntityRepository resultRepository
    ) {
        this.quotaService = quotaService;
        this.userProgressRepository = userProgressRepository;
        this.verseProgressRepository = verseProgressRepository;
        this.resultRepository = resultRepository;
    }

    @Transactional
    public void recordRangeAttempt(AppUserEntity user, List<QuranVerseEntity> verses, double score) {
        if (verses == null || verses.isEmpty()) {
            return;
        }
        Instant now = Instant.now();
        for (QuranVerseEntity verse : verses) {
            upsertVerseProgress(user, verse, score, now);
        }
        updateUserAggregate(user, score, now);
    }

    private void upsertVerseProgress(AppUserEntity user, QuranVerseEntity verse, double score, Instant now) {
        VerseProgressEntity verseProgress = verseProgressRepository
                .findByUser_IdAndVerse_Id(user.getId(), verse.getId())
                .orElse(VerseProgressEntity.builder()
                        .user(user)
                        .verse(verse)
                        .bestScore(0)
                        .attemptCount(0)
                        .mastered(false)
                        .updatedAt(now)
                        .build());

        verseProgress.setAttemptCount(verseProgress.getAttemptCount() + 1);
        verseProgress.setLastScore(score);
        verseProgress.setLastAttemptAt(now);
        if (score > verseProgress.getBestScore()) {
            verseProgress.setBestScore(score);
        }
        if (score >= MASTERY_THRESHOLD) {
            verseProgress.setMastered(true);
        }
        verseProgress.setUpdatedAt(now);
        verseProgressRepository.save(verseProgress);
    }

    private void updateUserAggregate(AppUserEntity user, double score, Instant now) {
        String today = LocalDate.now(ZONE).toString();

        UserQuranProgressEntity userProgress = userProgressRepository.findByUser_Id(user.getId())
                .orElse(UserQuranProgressEntity.builder()
                        .user(user)
                        .totalSessions(0)
                        .totalVersesPracticed(0)
                        .versesMastered(0)
                        .averageScore(0)
                        .currentStreakDays(0)
                        .updatedAt(now)
                        .build());

        userProgress.setTotalSessions(userProgress.getTotalSessions() + 1);
        userProgress.setTotalVersesPracticed((int) verseProgressRepository.findAllByUserId(user.getId()).size());
        userProgress.setVersesMastered((int) verseProgressRepository.findAllByUserId(user.getId()).stream()
                .filter(VerseProgressEntity::isMastered)
                .count());

        double prevAvg = userProgress.getAverageScore();
        int n = userProgress.getTotalSessions();
        userProgress.setAverageScore(n <= 1 ? score : ((prevAvg * (n - 1)) + score) / n);

        if (userProgress.getLastPracticeDate() == null) {
            userProgress.setCurrentStreakDays(1);
        } else {
            LocalDate last = LocalDate.parse(userProgress.getLastPracticeDate());
            LocalDate current = LocalDate.parse(today);
            long days = ChronoUnit.DAYS.between(last, current);
            if (days == 1) {
                userProgress.setCurrentStreakDays(userProgress.getCurrentStreakDays() + 1);
            } else if (days > 1) {
                userProgress.setCurrentStreakDays(1);
            }
        }
        userProgress.setLastPracticeDate(today);
        userProgress.setUpdatedAt(now);
        userProgressRepository.save(userProgress);
    }

    @Transactional
    public void recordAttempt(AppUserEntity user, QuranVerseEntity verse, double score) {
        Instant now = Instant.now();
        upsertVerseProgress(user, verse, score, now);
        updateUserAggregate(user, score, now);
    }

    @Transactional(readOnly = true)
    public UserProgressDto getProgress(Authentication authentication) {
        AppUserEntity user = requireUser(authentication);
        UserQuranProgressEntity agg = userProgressRepository.findByUser_Id(user.getId()).orElse(null);
        List<VerseProgressDto> verses = verseProgressRepository.findAllByUserId(user.getId()).stream()
                .map(p -> new VerseProgressDto(
                        p.getVerse().getSurah().getSurahNumber(),
                        p.getVerse().getAyahNumber(),
                        p.getBestScore(),
                        p.getLastScore() != null ? p.getLastScore() : 0,
                        p.getAttemptCount(),
                        p.isMastered(),
                        p.getLastAttemptAt()
                ))
                .toList();

        if (agg == null) {
            return new UserProgressDto(0, 0, 0, 0, 0, verses);
        }
        return new UserProgressDto(
                agg.getTotalSessions(),
                agg.getTotalVersesPracticed(),
                agg.getVersesMastered(),
                agg.getAverageScore(),
                agg.getCurrentStreakDays(),
                verses
        );
    }

    @Transactional(readOnly = true)
    public QuranStatisticsDto getStatistics(Authentication authentication) {
        AppUserEntity user = requireUser(authentication);
        UserQuranProgressEntity agg = userProgressRepository.findByUser_Id(user.getId()).orElse(null);
        List<com.sabaa.quiz.quran.entity.ReadingResultEntity> history = resultRepository.findHistoryByUserId(user.getId());

        double best = history.stream()
                .mapToDouble(com.sabaa.quiz.quran.entity.ReadingResultEntity::getRecognitionScore)
                .max()
                .orElse(0);

        Instant weekAgo = Instant.now().minus(7, ChronoUnit.DAYS);
        int sessionsThisWeek = (int) history.stream()
                .filter(r -> r.getCreatedAt().isAfter(weekAgo))
                .count();

        if (agg == null) {
            return new QuranStatisticsDto(0, 0, 0, 0, best, 0, sessionsThisWeek);
        }
        return new QuranStatisticsDto(
                agg.getTotalSessions(),
                agg.getTotalVersesPracticed(),
                agg.getVersesMastered(),
                agg.getAverageScore(),
                best,
                agg.getCurrentStreakDays(),
                sessionsThisWeek
        );
    }

    private AppUserEntity requireUser(Authentication authentication) {
        return quotaService.resolveUser(authentication)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Connexion requise."));
    }
}
