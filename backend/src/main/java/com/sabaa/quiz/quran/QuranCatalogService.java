package com.sabaa.quiz.quran;

import com.sabaa.quiz.quran.dto.SurahDto;
import com.sabaa.quiz.quran.dto.VerseDto;
import com.sabaa.quiz.quran.entity.QuranSurahEntity;
import com.sabaa.quiz.quran.entity.QuranVerseEntity;
import com.sabaa.quiz.quran.repository.QuranSurahRepository;
import com.sabaa.quiz.quran.repository.QuranVerseRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

@Service
public class QuranCatalogService {

    private final QuranSurahRepository surahRepository;
    private final QuranVerseRepository verseRepository;
    private final QuranSettingsService settingsService;

    public QuranCatalogService(
            QuranSurahRepository surahRepository,
            QuranVerseRepository verseRepository,
            QuranSettingsService settingsService
    ) {
        this.surahRepository = surahRepository;
        this.verseRepository = verseRepository;
        this.settingsService = settingsService;
    }

    public List<SurahDto> listSurahs(String riwayaRaw) {
        String riwaya = QuranRiwaya.normalize(riwayaRaw);
        ensureRiwayaLoaded(riwaya);
        return surahRepository.findAllByRiwayaOrderBySurahNumberAsc(riwaya).stream()
                .map(this::toSurahDto)
                .toList();
    }

    public List<VerseDto> listVerses(int surahNumber, String riwayaRaw) {
        String riwaya = QuranRiwaya.normalize(riwayaRaw);
        ensureSurahExists(surahNumber, riwaya);
        return verseRepository.findBySurahNumberAndRiwayaOrderByAyah(surahNumber, riwaya).stream()
                .map(this::toVerseDto)
                .toList();
    }

    public VerseDto getVerse(int surahNumber, int ayahNumber, String riwayaRaw) {
        String riwaya = QuranRiwaya.normalize(riwayaRaw);
        return verseRepository.findBySurahNumberAndAyahAndRiwaya(surahNumber, ayahNumber, riwaya)
                .map(this::toVerseDto)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Verset introuvable."));
    }

    public QuranVerseEntity requireVerse(int surahNumber, int ayahNumber, String riwayaRaw) {
        String riwaya = QuranRiwaya.normalize(riwayaRaw);
        return verseRepository.findBySurahNumberAndAyahAndRiwaya(surahNumber, ayahNumber, riwaya)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Verset introuvable."));
    }

    public VerseRange requireVerseRange(int surahNumber, int fromAyah, int toAyah, String riwayaRaw) {
        String riwaya = QuranRiwaya.normalize(riwayaRaw);
        if (fromAyah > toAyah) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le verset de début doit être ≤ au verset de fin.");
        }
        int span = toAyah - fromAyah + 1;
        if (span > settingsService.getMaxVersesPerSession()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Maximum " + settingsService.getMaxVersesPerSession() + " versets par session."
            );
        }

        List<QuranVerseEntity> all = verseRepository.findBySurahNumberAndRiwayaOrderByAyah(surahNumber, riwaya);
        if (all.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Sourate introuvable.");
        }

        List<QuranVerseEntity> selected = new ArrayList<>();
        for (QuranVerseEntity v : all) {
            if (v.getAyahNumber() >= fromAyah && v.getAyahNumber() <= toAyah) {
                selected.add(v);
            }
        }
        if (selected.isEmpty() || selected.get(0).getAyahNumber() != fromAyah
                || selected.get(selected.size() - 1).getAyahNumber() != toAyah) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Plage de versets invalide pour cette sourate.");
        }

        String combined = selected.stream()
                .map(QuranVerseEntity::getTextUthmani)
                .reduce((a, b) -> a + " " + b)
                .orElse("");

        return new VerseRange(selected.get(0), List.copyOf(selected), fromAyah, toAyah, combined);
    }

    private void ensureRiwayaLoaded(String riwaya) {
        if (surahRepository.countByRiwaya(riwaya) == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Riwaya " + riwaya + " non disponible.");
        }
    }

    private void ensureSurahExists(int surahNumber, String riwaya) {
        surahRepository.findBySurahNumberAndRiwaya(surahNumber, riwaya)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sourate introuvable."));
    }

    private SurahDto toSurahDto(QuranSurahEntity s) {
        return new SurahDto(
                s.getSurahNumber(),
                s.getNameAr(),
                s.getNameEn(),
                s.getNameFr(),
                s.getVerseCount(),
                s.getRevelationType(),
                s.getRiwaya()
        );
    }

    private VerseDto toVerseDto(QuranVerseEntity v) {
        return new VerseDto(
                v.getSurah().getSurahNumber(),
                v.getAyahNumber(),
                v.getTextUthmani(),
                v.getTextSimple()
        );
    }
}
