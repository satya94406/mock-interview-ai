# MockInterview AI: voice mock interview

An AI mock-interview experience. The app reads each question aloud, listens to the candidate's spoken answer, stores everything in a database, and produces an evaluated report (scores, feedback, strengths, improvements).

Built for the Get Set Skilled Full Stack Developer Intern assignment.

**Stack:** React (Vite) · Spring Boot 3 (Java 17+) · PostgreSQL (H2 for local) · Google Gemini · Web Speech API

---

## 1. Run it locally (VS Code)

### Prerequisites
- JDK 17 or newer
- Maven 3.9+ (`mvn -v`)
- Node 18+ and npm
- Chrome or Edge (needed for voice input)
- A free Gemini API key: https://aistudio.google.com/apikey

### Steps
1. Open this folder in VS Code and accept the recommended extensions (Java pack, Spring Boot tools).
2. Create the backend config:
   ```bash
   cp .env.example backend/.env      # Windows: copy .env.example backend\.env
   ```
   Open `backend/.env` and set `GEMINI_API_KEY`. Leave the DB variables commented out to use the built-in H2 database.
3. Start the backend (terminal 1):
   ```bash
   cd backend
   mvn spring-boot:run
   ```
   API on http://localhost:8080
4. Start the frontend (terminal 2):
   ```bash
   cd frontend
   npm install
   npm run dev
   ```
   App on http://localhost:5173 (the dev server proxies `/api` to the backend).

Shortcut: **Terminal → Run Task → "Run everything"** starts both (run "Frontend: install" once first).

Run the backend tests: `cd backend && mvn test`

---

## 2. Why this stack

| Choice | Reason |
|---|---|
| **Spring Boot + JPA** | Clear controller → service → repository layering, strong validation and transaction support, and the stack I can explain in depth. |
| **PostgreSQL** (H2 locally) | Interview data is relational (session → questions → answer → evaluation). H2 in PostgreSQL mode means zero setup locally; the same code runs on Postgres by setting `DB_URL`. |
| **React + Vite** | Fast component-based UI; the interview screen is a small state machine. |
| **Web Speech API** (STT + TTS) | Free, no keys in the browser, and `speechSynthesis` events drive the Speaking state exactly. |
| **Gemini (server-side)** | Cheap/free tier, JSON output mode. The key never reaches the browser. |
| **No login** | Authentication is optional in the brief; an anonymous per-browser id (`X-Anon-User-Id`) is enough for "recent interviews" and keeps focus on the core flow. |

### Provider trade-offs
- **STT (Web Speech API):** zero cost and zero backend load, but Chrome/Edge only and Chrome streams audio to Google's service, so it needs internet and can mis-hear technical terms. Mitigation: the transcript is always editable and typing is a first-class fallback. A production version could record audio and send it to a server-side STT (Whisper/Deepgram) for consistency.
- **TTS (`speechSynthesis`):** free and offline, but voice quality varies by OS. Could be swapped for a neural TTS API.
- **LLM scoring (Gemini):** quality is good for rubric scoring but not deterministic; see "Evaluation approach" for how that is contained.

---

## 3. Architecture

```
React (Vite)  ──/api──▶  Spring Boot  ──▶  PostgreSQL / H2
 setup · interview · report     │
                                ├─▶ QuestionProvider  (interface)
                                │     └─ MockQuestionProvider  (questions.json, 50 questions)
                                └─▶ LlmClient (interface)
                                      └─ GeminiClient  (timeout + retry)
```

```
backend/src/main/java/com/margdarshak/mockinterview
├── web/         controllers + global exception handler (one error shape)
├── service/     SessionService, EvaluationService, ReportService
├── provider/    QuestionProvider interface + MockQuestionProvider   ← integration boundary
├── llm/         LlmClient, GeminiClient, AnswerEvaluator (prompt + validation)
├── domain/      JPA entities + enums
├── repository/  Spring Data repositories
├── dto/         request/response records (entities never leave the API)
└── config/      CORS
frontend/src
├── pages/       SetupPage, InterviewPage, ReportPage
├── hooks/       useSpeechRecognition
├── components/  StatusBadge, Notice
├── api.js       every backend call (timeouts, error mapping)
└── speech.js    text-to-speech wrapper
```

### Question source (MargdarshakAI integration)
The interview engine depends only on the `QuestionProvider` interface. No documented MargdarshakAI API was available, so it is backed by `MockQuestionProvider` with a local dataset (`questions.json`: category, difficulty, topic, text, reference points). I deliberately did not reverse-engineer private endpoints. A real adapter is one new class implementing `QuestionProvider` (mark it `@Primary`); nothing else changes.

### Database schema
| Table | Purpose |
|---|---|
| `interview_sessions` | id, anon_user_id, role, difficulty, question_count, **status** (`CREATED/IN_PROGRESS/COMPLETED/ENDED_EARLY`), **current_index**, created/completed/evaluated timestamps, overall_score snapshot |
| `interview_session_topics` | selected topics per session |
| `session_questions` | questions frozen into the session with `order_index`, text, category, difficulty, topic, reference points |
| `answers` | transcript, status (`ANSWERED/SKIPPED`), duration, **unique `idempotency_key`**, **unique `session_question_id`** |
| `evaluations` | per-criterion scores, overall, feedback, improvement tip, status (`EVALUATED/UNRELIABLE/FAILED`), note |

The report is derived from these tables on every read, so there is one source of truth.

### API
| Method | Path | Purpose |
|---|---|---|
| GET | `/api/topics` | topics with per-difficulty counts |
| POST | `/api/sessions` | create session, pick/shuffle questions, persist |
| GET | `/api/sessions` | recent sessions for this browser |
| GET | `/api/sessions/{id}` | state (used to resume after refresh) |
| POST | `/api/sessions/{id}/answers` | save an answer or a skip (idempotent) |
| POST | `/api/sessions/{id}/end` | end early |
| POST | `/api/sessions/{id}/evaluate` | score all unscored answers (safe to repeat) and return the report |
| GET | `/api/sessions/{id}/report` | report from stored data |

All inputs are validated (Bean Validation) and errors share one JSON shape: `{ error, message, timestamp }`.

---

## 4. Interview flow and state handling

`Ready → Speaking → Listening → Processing → Ready`, announced to screen readers through an `aria-live` status.

- **Repeat / Start / Stop / Submit / Skip / End** are all available; buttons are disabled while Processing, and a ref guard blocks double submits.
- **Resume:** the server stores `current_index`; reloading the page returns to the same question. An unsent answer draft is kept in `localStorage`.
- **Idempotency:** each question gets one client-generated key reused on retries; the DB also enforces one answer per question, so a repeated request cannot create duplicates.
- **Finishing:** the last answer completes the session and opens the report; ending early marks remaining questions "not attempted".

## 5. Error handling

| Situation | Behaviour |
|---|---|
| Mic permission denied / no device | Specific message with how to fix it; answer can be typed instead |
| Voice unsupported (Firefox) | Notice + typed answer |
| Speech service/network error | Message; text captured so far is kept |
| Server unreachable / timeout | Clear error; answer stays in the box and draft storage; Submit can be retried safely |
| Offline | Global banner |
| Empty answer | Blocked on both client and server |
| LLM down / invalid output | Answer is marked `FAILED` (never a made-up score); **Retry evaluation** re-scores only the failed answers |

## 6. Evaluation approach

Five criteria, each 0–10: accuracy, depth, clarity, relevance, communication. The model gets the question, reference points and transcript, and must reply with strict JSON.

- Output is **validated**: every score must be a number from 0 to 10, otherwise it is rejected and asked once more, then marked failed.
- **Overall scores are computed by the server** (average of criteria → /100; average across scored answers), not written by the LLM.
- **Low-confidence handling:** answers under 10 words are never sent to the model and are shown as "Not scored", and the model can itself flag an answer as unreliable. Unreliable answers are excluded from the overall score and the report says so.
- Few scored answers → the summary warns that the score is only a rough indication.
- The transcript is delimited and treated as untrusted data in the prompt (basic prompt-injection resistance).
- LLM calls happen outside DB transactions, with a timeout and retry; each answer's result is saved immediately so a late failure loses nothing.

---

## 7. Deployment

- **Frontend:** Vercel/Netlify. Root `frontend`, build `npm run build`, output `dist`. Set `VITE_API_BASE_URL=https://<backend-host>/api`. (`vercel.json` handles SPA routing.)
- **Backend:** Render/Railway/Fly (Java 17+). Build `mvn -DskipTests package`, start `java -jar target/mock-interview-backend-1.0.0.jar`. Set `GEMINI_API_KEY`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `CORS_ALLOWED_ORIGINS=<frontend url>`.
- **Database:** Neon/Supabase/Render PostgreSQL.

## 8. Known limitations and next steps
- Web Speech API needs Chrome/Edge and internet; next step is server-side STT for consistent transcripts and audio retention.
- `ddl-auto: update` is used for speed; production should use Flyway migrations.
- The per-session evaluation lock is in-memory (single instance). Scaling out needs a DB lock or a job queue.
- No authentication or rate limiting; the anonymous id is not a security boundary.
- Questions come from a mock dataset until a documented MargdarshakAI API is available.
- Frontend component tests and Playwright end-to-end tests are not included.
