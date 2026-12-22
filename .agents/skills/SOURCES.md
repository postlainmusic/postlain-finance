# Installed Project Skills (`.agents/skills/`)

Installed directly into the repository so every Antigravity session (mobile, web, or desktop) automatically discovers and prioritizes these skills.

## UX/UI Anti-AI-Slop & High-Craft Design
| Skill | Upstream Repository | Focus |
| :--- | :--- | :--- |
| `ui-ux-pro-max` | `nextlevelbuilder/ui-ux-pro-max-skill` | Cross-platform design intelligence, palettes, typography & layout systems |
| `impeccable` | `pbakaus/impeccable` | Design critique, audit, polish & catching AI slop before it ships |
| `hallmark` | `Nutlope/hallmark` | Anti-AI-slop visual craft rules |
| `apple-design` | `dickwu/apple-design-skill` | Apple HIG cross-platform UI/UX review (ideal for Liquid Glass) |
| `motion-design` | `LottieFiles/motion-design-skill` | Timing, easing, choreography & UI motion principles |
| `frontend-design` | `anthropics/skills` | High-craft visual design & intentional typography/spacing |
| `taste-skill` (`design-taste-frontend`) | `Leonxlnx/taste-skill` | Art direction & anti-generic UI craft *(note: `assets/` demo media trimmed to keep repo lean)* |

## Android, Jetpack Compose & Architecture
| Skill | Upstream Repository | Focus |
| :--- | :--- | :--- |
| `modern-jetpack-compose` | `anhvt52/jetpack-compose-skills` | Jetpack Compose best practices, code generation & review |
| `compose` | `rcosteira79/android-skills` | Compose patterns, state, recomposition & layout |
| `android-ux` | `rcosteira79/android-skills` | Android UX standards, navigation, touch targets & polish |
| `android-data-layer` | `rcosteira79/android-skills` | Offline-first repositories, local storage & sync layers |
| `kotlin-coroutines` | `rcosteira79/android-skills` | Structured concurrency, dispatchers & cancellation |
| `kotlin-flows` | `rcosteira79/android-skills` | `StateFlow`/`SharedFlow` reactive state modeling |
| `android-architecture` | `lennonpetrick/android-engineering-skills` | Clean Android architecture & UDF |
| `android-testing` | `lennonpetrick/android-engineering-skills` | Unit, instrumentation & UI testing standards |

## Backend, API, Migration, Performance & Security
| Skill | Upstream Repository | Focus |
| :--- | :--- | :--- |
| `api-and-interface-design` | `addyosmani/agent-skills` | Clean REST/versioned API & contract design |
| `deprecation-and-migration` | `addyosmani/agent-skills` | Safe backward-compatible schema & API migrations |
| `performance-optimization` | `addyosmani/agent-skills` | Bottleneck profiling & runtime optimization |
| `accessibility-engineering` | `addyosmani/agent-skills` | Contrast, screen reader & touch-target accessibility |
| `security-and-hardening` | `addyosmani/agent-skills` | App/API security hardening |
| `security-audit` | `cloudflare/security-audit-skill` | Multi-phase security audits for Cloudflare/Workers apps |

## Notes
- Installed on 2026-12-22 via shallow sparse checkout (`--depth=1`).
- Also pair with built-in Cloudflare skills already available in the environment (`workers-best-practices`, `durable-objects`, `workers-development`, `workers-profiling`, `wrangler`, `cf-cli`).
