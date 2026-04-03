# Royaume de Sabaa / مملكة سبأ

Real-time multiplayer educational Islamic quiz (Kahoot-like), mobile-first.

## Stack

- Backend: Java 17, Spring Boot, Spring WebSocket (STOMP), Spring AI, in-memory storage
- Frontend: React + Vite, Bootstrap 5, STOMP WebSocket client

## Features implemented

- Narrator creates a temporary session (language + level)
- In the session lobby (before « start »), narrator configures timer (5–20s), scoring mode, and answer lock after chrono
- Players join with first name only (no authentication)
- Real-time lobby and leaderboard updates
- 10 questions per session
- Narrator controls:
  - next question
  - reveal correct answer
- Answer modes:
  - STANDARD
  - SPEED (first correct gets +200)
- Scoring:
  - correct: `1000 - (responseTimeSec * 50)` (clamped to >= 0)
  - wrong: `0`
  - combo bonus: `+300` from 3 consecutive correct answers
- Final ranking and top 3

## Backend architecture

- `config/`: WebSocket and CORS config
- `model/`: in-memory session/player/question/answer models + enums
- `store/`: concurrent in-memory session storage
- `service/`:
  - `AiQuestionService`: AI question generation + fallback questions
  - `QuizService`: game orchestration, scoring, event broadcasting
- `controller/`:
  - REST for create/join
  - STOMP message handlers for next/reveal/answer

## WebSocket channels

- Subscribe: `/topic/session/{sessionId}`
- Publish:
  - `/app/session.next`
  - `/app/session.reveal`
  - `/app/session.answer`

## Run

### 1) Backend

```bash
cd backend
mvn spring-boot:run
```

Optional AI:

- Set `OPENAI_API_KEY` to enable dynamic generation.
- Without key, app uses built-in fallback questions.

### 2) Frontend

```bash
cd frontend
npm install
npm run dev
```

Open: `http://localhost:5173`

Vite dev server proxies `/api` and `/ws` to `http://localhost:8080` (same default as `server.port` in `backend/application.yml`). If you run the API on another port, change `frontend/vite.config.js` or set `SERVER_PORT` accordingly.

## REST API

- `POST /api/sessions` create session (host)
- `POST /api/sessions/{sessionId}/join` join as player
- `GET /api/sessions/{sessionId}/lobby` lobby snapshot
- `POST /api/sessions/{sessionId}/preferences` narrator-only, while status is `WAITING` (partial update: `timerSeconds`, `useSpeedScoring`, `lockChoiceAfterTimerEnds`)

### Example create

```json
{
  "hostName": "Amina",
  "accountId": "amina",
  "language": "FRENCH",
  "level": "CHILD"
}
```

Optional `accountId` ties billing / daily session limits to a stable id; otherwise the host name is used.

## Git push (ready)

```bash
git init
git add .
git commit -m "feat: build real-time Royaume de Sabaa quiz app"
git branch -M main
git remote add origin <YOUR_GITHUB_REPO_URL>
git push -u origin main
```

## Direct hosting (Render)

This repo includes `render.yaml` for one-click deploy (API + Web app).

### Steps

1. Push this repository to GitHub.
2. In Render, choose **New > Blueprint** and select this repo.
3. Set `OPENAI_API_KEY` in the API service environment variables.
4. After the API URL is generated, confirm `VITE_API_BASE_URL` and `VITE_WS_BASE_URL` in the web service.
5. Redeploy the web service once.
