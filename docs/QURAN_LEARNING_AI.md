# Quran Learning AI — Architecture & Integration Guide

Module **Quran Learning AI** (menu: **حفظ**) intégré dans Sabaa Kingdom.

> Le frontend Sabaa utilise React + JavaScript + Bootstrap 5. Le code livré suit ces conventions.

Voir le README de ce fichier pour le diagramme, schéma DB, API, sécurité, déploiement et checklist complète.

## Démarrage rapide

```bash
export OPENAI_API_KEY=sk-...
cd backend && mvn spring-boot:run
cd frontend && npm run dev
# Ouvrir http://localhost:5173/hifz
```

## Endpoints principaux

- `POST /api/quran/start` — body `{ surahNumber, ayahNumber, removeHarakat? }`
- `POST /api/quran/analyze?sessionId=` — multipart `audio`
- `GET /api/quran/surahs`, `/progress`, `/history`, `/statistics`

## Configuration (`application.yml`)

```yaml
app:
  quran:
    enabled: true
    whisper-model: whisper-1
    max-audio-bytes: 10485760
    daily-limit-guest: 3
    daily-limit-simple-user: 30
```
