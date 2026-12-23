# POSTLAIN Agent Operating Architecture

Version: 1.0
Owner mandate: 2026-12-23

## 0. Mandatory bootstrap gate
Every AI coding session (ChatGPT, Antigravity, Claude, Copilot or another agent) MUST complete this gate before editing code, configuration, infrastructure, workflows, data, design, or public copy.

1. Read root `AGENTS.md`.
2. Read this file.
3. Read the repository-specific sources named by `AGENTS.md`: current architecture/blueprint, current rules, PHD/PLOG or equivalent, and only the component rules relevant to the task.
4. Inspect the real current source and recent relevant history. Never implement from chat memory alone.
5. State internally the current truth, requested outcome, affected boundaries, acceptance evidence, and forbidden changes.
6. Load only task-relevant skills. Never preload a skill zoo.
7. Reconcile conflicts before writing. Precedence: owner instruction in current task > current repository product/architecture truth > this operating architecture > repository agent rules > component rules > historical documents > optional skill advice.
8. If a lower-priority document conflicts with a higher-priority source, do not average them. Follow the higher-priority source and update stale documentation when authorized.

Skipping the bootstrap gate invalidates the work. A later successful build does not retroactively make skipped context acceptable.

## 1. Smart execution doctrine
- Optimize for final verified outcome, not number of edits, commits, messages, tool calls, or visible activity.
- Prefer root-cause fixes and coherent architecture over patches, compatibility hacks, duplicated logic, temporary shims, and CSS/code accretion.
- Before adding a new abstraction, dependency, service, state store, renderer, workflow, design primitive, or utility, search for an existing owner and extend it when that preserves boundaries.
- Delete or consolidate obsolete paths when safe instead of layering a second implementation beside them.
- Temporary work is allowed only when the task itself is explicitly temporary, diagnostic, migration-scoped, or rollback-scoped. Temporary code must be clearly bounded and removed when its purpose ends.
- Do not create placeholders that masquerade as finished product behavior.
- Do not turn a local symptom into a global rewrite unless evidence shows the architecture is the cause.
- Prefer reversible, observable changes with clear ownership.

## 2. Token and context efficiency
- Read indexes/maps first, then targeted source. Do not repeatedly reread giant files.
- Search before opening full files. Batch independent reads and checks.
- Keep a compact internal task ledger: objective, constraints, files, decisions, evidence, blockers.
- Do not restate unchanged context in every progress update.
- Reuse verified facts from the current session; refresh only when source may have changed.
- Load specialized skills progressively and only when their domain is active.
- Prefer one coherent implementation pass plus focused repair passes over dozens of micro-edits.

## 3. Architecture-first change protocol
For any non-trivial change:
1. Identify the owning layer/component.
2. Identify public contracts and invariants.
3. Trace callers, data/state ownership, lifecycle, failure paths, security/privacy and platform boundaries.
4. Choose the smallest coherent design that solves the full approved problem.
5. Define acceptance evidence before implementation.
6. Implement end-to-end.
7. Run the narrowest sufficient verification first, then broader gates required by risk/repo rules.
8. Audit for duplicated paths, stale docs, dead code, regressions, performance and accessibility.
9. Repair until acceptance passes or a verified external blocker remains.
10. Update durable documentation and PLOG/PHD when required.

## 4. No patchwork rule
A change is rejected as patchwork when it:
- duplicates an existing source of truth;
- adds special cases instead of fixing a broken model;
- leaves two competing implementations active without a migration reason;
- hardcodes data/configuration that already has an owner;
- fixes visuals per breakpoint with arbitrary offsets instead of correcting composition/layout logic;
- hides errors or failing tests;
- introduces a temporary bypass with no removal condition;
- changes generated output instead of its source;
- couples independent domains for convenience;
- optimizes a benchmark while degrading real behavior.

When patchwork is detected, stop extending it and repair the underlying model.

## 5. Design and experience rule
For user-facing work, design is a system, not decoration.
- Start from product truth, user intent and narrative/content, then information architecture, interaction, composition, motion and visual treatment.
- Mobile is recomposed for its context, not a shrunk desktop.
- Accessibility, reduced motion, keyboard/touch behavior, responsive layout, loading/error/empty/offline states and performance are part of design acceptance.
- Avoid generic AI visual grammar, repeated hero/card templates, meaningless glass/gradients/blobs, decorative 3D, and animation without semantic purpose.
- Use existing POSTLAIN creative directives where present.
- Public copy must be factual, intentional and SEO-aware. Where the owner requires copy approval, exact user-facing copy is reviewed before publication.

## 6. Skill routing
Skills are advisory expertise, not authority over product truth.
Load only what the task needs:
- product/architecture: repository architecture + domain rules first;
- web/UI: frontend design, interaction/motion, accessibility, performance, SEO as relevant;
- Android: Compose/Android architecture/data/testing as relevant;
- Cloudflare: official Cloudflare skill for the specific product plus Wrangler/Workers guidance when relevant;
- security: threat/security audit only for affected boundaries;
- Figma: use the required Figma prerequisite skills before Figma tool calls.
Never let a design skill overwrite product semantics or an engineering skill silently change owner-approved UX.

## 7. Evidence and truth
Separate: implemented, built, tested, verified, device-validated, deployed, accepted.
Never infer one from another.
Never fabricate measurements, support, live state, screenshots, deployment, device results or completion.
For external/live systems, verify current state before destructive or production-impacting actions.

## 8. Git and change hygiene
- Respect repository-specific branch/workflow rules.
- Keep coherent changes together.
- Do not rewrite history unless explicitly authorized.
- Do not mutate backup/archive repositories as part of active product work.
- Preserve secrets and private data boundaries.
- Documentation must describe current truth, not desired future state as if already shipped.

## 9. Completion gate
Before finalizing, answer internally:
- Did the requested outcome actually ship in the authorized scope?
- Is the architecture cleaner or at least not worse?
- Did we avoid duplicate/temporary paths?
- Are relevant tests/checks/evidence real?
- Are docs/rules consistent?
- Is any blocker genuinely external?
If further authorized work can resolve an unmet criterion, continue instead of reporting a partial result as complete.
