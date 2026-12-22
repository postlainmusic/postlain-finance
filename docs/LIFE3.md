# POSTLAIN Life 3 — release scope
- Preserve package, existing event schema and signing identity; Life records are added to existing shared/personal streams.
- Existing salary cycle, allocation, ledger, wallet, reconciliation, forecasts and update mechanism retained.
- Today, searchable spaces, create sheet, eleven structured life domains, shared/personal scope, assignees, recurring tasks, notes, goals, documents, calendar handoff.
- Deterministic advice and explicit-query aggregate-only Workers AI; reminders use WorkManager best-effort with quiet hours. Cloudflare R2 documents private by lane.
- Financial data does not move money or access bank accounts directly. Android notification reconciliation remains opt-in.
- Known limits: no real-time push/FCM or Health Connect; no device-wide location/archive collection; documents max 2 MiB; removed/replaced document blobs are retained; 8000 events cap remains; no independent per-domain databases; no full semantic memory or cross-app automation; Android installer confirmation may be needed. Physical device polish/performance not verified. Generic life records do not implement every specialization of a mature health/calendar/productivity app.
- Website serves only the latest release and indicates whether Life 3 is actually published. CI requires backend checks, compile, emulator, signing and upgrade before publication.
