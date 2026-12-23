# Mandatory POSTLAIN session bootstrap

Before the project map below, every ChatGPT/Antigravity/Claude/Copilot coding session MUST read:
1. `docs/POSTLAIN_AGENT_ARCHITECTURE.md`
2. this `AGENTS.md`
3. `docs/ARCHITECTURE.md` and exact component rules relevant to the task
4. current affected source and recent relevant history
5. `.agents/skills/postlain-governance/SKILL.md`, then only task-specific skills

This gate is mandatory. Never implement from chat memory alone. Shared governance adds root-cause/no-patchwork, context efficiency, evidence discipline and progressive skill loading. Finance privacy, money, migration and release invariants below remain authoritative.

# AGENTS.md — POSTLAIN Life (`postlain-finance`)

Concise project map, invariants, and skill routing for coding agents. Keep this file dense and up to date.

## 1. Project Identity
- **App:** POSTLAIN Life (Family Finance + Life Super-App for husband & wife).
- **Android:** Kotlin + Jetpack Compose + Material 3 (`minSdk=26`, `targetSdk=35`, `compileSdk=35`, Java 17). Package: `com.postlain.finance` (appId: `com.postlain.finance.family`).
- **Backend:** Cloudflare Worker (`backend/worker.mjs`) + D1 (SQLite) + R2 (`DOCUMENTS` binding) + optional rate-limit (`REGISTRATION`).
- **Language:** UI copy & user replies in **Vietnamese** with proper diacritics. Timezone: `Asia/Ho_Chi_Minh` (UTC+7). Currency: whole VND (`Long`, formatted via `cash()`).

## 2. Compact Repo Map (Read only what you need)
- **Android UI & Nav (`app/src/main/java/com/postlain/finance/`):**
  - `MainActivity.kt` — Activity, `BiometricPrompt`, `Login`, `Settings`, root `Scaffold`, tab routing, polling loop.
  - `Aura.kt` — Theme (`AuraLight`/`AuraDark`/AMOLED), typography, `AuraBottomBar`, shared primitives.
  - `Life.kt` — `spaces` list, `TodaySpace`, `UsSpace`, `SpaceIndex`, `CreateMenu`, `LifeModule`, `LifeEditor`.
  - `Overview.kt` — `Home` (Money overview), `Movement`, `Ledger` (search/filter/trash).
  - `Quick.kt` — Quick transaction entry, ML Kit OCR, speech input, phrase parsing.
  - `Screens.kt` — `Allocation` (salary cycle split & 2-person approval), `Editor`.
  - `Reports.kt` — `Assets` (wallets/assets/debt/goals/bills/shopping/favorites), `Reports` (charts/CSV).
  - `Services.kt` — `Actions`, `Explore`, `Outlook` (forecast), `Calculator`, legacy `Family`.
  - `Reminders.kt` — `WorkManager` periodic reminders, quiet hours, `ReminderSettings`.
  - `Exchange.kt` — XLSX & PDF export.
  - `Updates.kt` — Self-updater against `https://finance.postlain.com` (`/latest.json`, `/download`).
- **Android Core / OS:**
  - `Store.kt` — AES-GCM encrypted state store, PBKDF2 login proof, `HttpURLConnection` API client, `Upload` Worker, offline queue.
  - `Vault.kt` — SQLite `finance.db` single-BLOB encrypted envelope (`vault(id=1)`).
  - `AndroidTools.kt` — `QuickWidget`, `QuickTile`, `BankListener` (`NotificationListenerService`), `parseAmount()`, `categoryFor()`.
- **Backend (`backend/`):**
  - `worker.mjs` — Entire API (`/health`, `/login`, `/password`, `/logout`, `/revoke`, `/sync`, `/write`, `/document-upload`, `/document-read`), ledger math, `report()`, `lifeAdvice()`.
  - `schema.sql` — `users`, `households`, `events` (immutable log).
  - `accounts.sql` — `accounts` (`CHECK(login IN ('husband','wife'))`), `sessions`.
  - `qualify.mjs` — Backend test suite (runs locally & `--live`).
  - `scale.mjs` — Scale benchmark script.
- **QA & CI:**
  - `qa/OfflineTest.kt` — Instrumentation test (amount parser, quiet hours, `spaces.size`, offline queue, vault migration, privacy isolation).
  - `qa/server.mjs` & `qa/test.sh` — Local mock backend for emulator tests.
  - `.github/workflows/android.yml` — OIDC-gated pipeline: `changes → build → device → qualify → sign → upgrade → publish → cleanup`. **Do NOT break this chain.**
  - `release/` — `sign.sh`, `upgrade.sh`, `publish.py`, `gate.mjs`, `gate_client.py`.

## 3. Non-Negotiable Invariants
1. **Privacy isolation:** `personal` lane (`uid`) MUST never leak to the partner; `shared` lane is household-visible. OTP/PIN/password notifications MUST always be dropped in `BankListener`.
2. **Backward compatibility:** Preserve existing `events` table, v1 API routes, `husband`/`wife` logins, and `Vault` v1 (`vault(id=1)`) upgrade migration. All D1 migrations MUST be additive (`CREATE TABLE IF NOT EXISTS`, no destructive drops).
3. **Whole-VND integer math:** Never use floats for money calculations. Rounding rules in `worker.mjs` (`portion`, `ratio`) round down consistently.
4. **Release safety:** Never commit secrets/tokens/keystores. Never bypass `release/sign.sh` or `release/upgrade.sh`. Note: `android.yml` ignores `docs/**` and `**.md`.

## 4. Known Debt & Traps (Check before editing)
- `MainActivity.kt`: `if (busy) return` silently drops taps; `tab` uses overlapping integer ranges (`selectedTab in 20..31` double-highlights tab `25`); `onStop()` locks immediately with no grace period; `BiometricPrompt` lacks error/failed callbacks.
- `Life.kt`: `spaces` includes `finance` (`tab=19`) causing duplicate entry in Life index. Updating `spaces.size` requires updating `qa/OfflineTest.kt` line 29.
- `Store.kt`: single `synchronized(lock)` blocks both disk AES-GCM and network calls; only new inserts without `id` are queued offline; API URL is hardcoded (patched by `sed -i` in `android.yml` line 79).
- `Vault.kt`: single encrypted BLOB re-serializes full app state on every read/write.
- `worker.mjs`: replays all events in batches of 100 on every `/sync` & `/write`; enforces `version <= 8000` (`archive_required`); `remove` permanently deletes records (no trash for `life_items`).
- `AndroidTools.kt`: `BankListener` only supports 5 apps and ignores `android.bigText`.

## 5. Verification Commands
- Backend tests: `node backend/qualify.mjs`
- Backend scale: `node backend/scale.mjs`
- Android debug/release build: `./gradlew :app:assembleRelease` (or `gradle :app:assembleRelease` in CI with `FINANCE_CODE`)
- Check repo state: `git status --short --branch`

## 6. Skill Routing (Load ONLY what matches the task)
Use `.agents/skills/<name>/SKILL.md` (progressive disclosure — do NOT preload all skills):
- **UI/UX design, Liquid Glass, anti-AI-slop:** `ui-ux-pro-max` *(has `data/stacks/jetpack-compose.csv`)*, `impeccable`, `hallmark`, `apple-design`, `motion-design`, `taste-skill`, `frontend-design`
- **Android Compose & State:** `modern-jetpack-compose`, `compose`, `android-ux`, `android-architecture`, `kotlin-flows`, `kotlin-coroutines`
- **Android Data / Offline & Tests:** `android-data-layer`, `android-testing`
- **Backend / API / Migration / Perf / Security:** `api-and-interface-design`, `deprecation-and-migration`, `performance-optimization`, `accessibility-engineering`, `security-and-hardening`, `security-audit`
- **Built-in Cloudflare skills:** `workers-best-practices`, `durable-objects`, `workers-development`, `workers-profiling`, `wrangler`, `cf-cli`

## 7. Working Rules
- Commit & push verified changes directly without asking for confirmation.
- Keep edits scoped and modular; avoid giant monolith edits and generic AI-slop UI.
- Verify with real commands (`qualify.mjs`, compile/build checks, `git status`) before claiming completion.
