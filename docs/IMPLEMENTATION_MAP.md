# Implementation map — PDF to source

Status labels: **Implemented** = usable source exists; **Partial** = first vertical slice only; **Open** = still required before a store submission. The PDF's verification gates and four launch blockers remain binding. The source PDF itself is not present in this checkout or the connected Drive listing available in this session; this map preserves the scope notes carried into the repository and must be reconciled against the PDF before claiming completion.

## Product/design

| Suite piece | Source | Status / notes |
|---|---|---|
| D01, D07, D08 | `app/.../MainActivity.kt`, Android resources | Partial: single-column Views, RTL, 4-step setup, birth → age 3 → age 5 → school entry, one choice per screen, profile/family/ledger/eulogy/settings/about. UI uses custom squircle paths, light/dark system palettes, and layered tonal surfaces rather than blur or shadow animation. A mirrored icon set and API 24/30/35 TalkBack/device proofs remain open. |
| D02, D03, D09 | `core/model`, `core/engine`, `core/content`, `app/src/main/assets/content` | Partial: storylet keys, authored factors, 2-choice sample events, family-mode suppression, signed integer deltas and shared 480-character ceiling. The sample factor verifier and full writer rubric/banned-vocabulary/ZWNJ gate are not complete. |
| D04 | `ledger` table and eulogy flow | Partial: local lineage and eulogy are in place. Achievements, restore-purchase flow, monetization prices and the complete replay/legacy progression are not. |
| D05 | `WorldState`, `Fa`, `SimulationEngine` | Partial: Jalali display and integer WA are implemented. Eight calibrated dials, era transitions, verified yearly Toman rows, asset hedges and the full economic tick remain open. |
| D06 | `Npc`, `NpcMemory`, engine and SQLite tables | Partial: parents are persistent NPC records; closest-eight update, opinion drift and five-memory cap exist. Full family/partner/child/career model, authored recall clauses and validated hazards remain open. |
| D10 | `SimulationEngine` | Partial: age-shaped death check, deterministic stream, anti-repeat and first-life age-12 floor exist. Full gate calibration, exploit guards, 10,000-life report and aggregate CI are open. |

## Technical

| Suite piece | Source | Status / notes |
|---|---|---|
| T01 | Gradle modules, app manifest | Implemented as six modules, Views baseline, API 24 / target 35, three flavors, pure JVM engine. No internet permission or network SDK is in the graph. APK size/startup are not yet measured on reference devices. |
| T02 | `core/data/AnanasDatabase.kt`, `tools/lint_database_schema.py` | Partial: twelve tables, WAL, one non-exclusive/IMMEDIATE yearly transaction, per-life logs, integer money, content-version block, local snapshot, SAF `.ananas` archive export/restore with bounded ZIP input, SQLite integrity/content checks and pre-import recovery copy, plus data deletion. The archive path is syntax-reviewed but still needs Android instrumentation/provider tests; a recovery UI, full migration fixtures and 20 invariants remain open. |
| T03 | `core/engine/SimulationEngine.kt` | Partial deterministic tick with age-bucketed event index, named streams, integer weighted selection and keyed output. Full ten-stage schedule, outcomes/ambient events, compiled pack index, RNG goldens and p99 device proof are open. |
| T04 | `core/content/ContentRules.kt`, `tools/lint_content.py` | Partial: JSON sample pack rather than the planned per-event YAML + deterministic binary compiler. Current linter checks keys, ages, integer effects, no emoji/Latin digits, event choices and the year budget; reachability, duplicate similarity and headless play tooling are open. |
| T05 | — | Open: no performance spikes have been run on REF-LOW-3/LOW-1/MID-1. |
| T06 | `app/OfflinePorts.kt`, manifest | Partial: no-op ports and no network permission. No sync/identity/remote config is shipped. |
| T07 | `app/OfflinePorts.kt`, settings | Partial: local-only no-op telemetry boundary and privacy copy. The v1 does not collect or transmit analytics. |
| T08 | `core/text/Fa.kt` | Partial: Persian digit normalization, WA formatting without unsourced Toman, number words, Jalali display, bidi isolation and grapheme count. Full Jalali conversion, grammar/classifier set and rendered API 24/30/35 bidi proof remain open. |
| T09 | Gradle flavors, `OfflinePorts.kt` | Open for release: flavors are placeholders only. Bazaar/Myket billing, Tapsell/Adivery, purchase restoration, listing, signing and rollout are not integrated. |
| T10 | JVM tests, content linter | Partial: initial determinism/effect/death-floor and Persian-format tests. The suite's 200 golden seeds, 400 unit tests, device matrix, instrumented tests and manual charters are not yet present. |

## Content, verification and release blockers

- Current pack: 13 events and 85 Persian strings. Launch target in C02 is 700 primary + 120 ambient event records; that volume is **not** represented here.
- Content still needs writer/editor review and independent Persian rendering/proofreading; automated character checks are not linguistic sign-off.
- The suite's four launch blockers are not silently treated as resolved: store content policy/checklists, ESRA/licensing content scope, the open R05 statistical question, and content-production capacity/review.
- Wage, education, household, mortality, and employment mechanics are design placeholders unless a source row is explicitly carried with the game. No unsourced Toman amounts are displayed.
- This repository is a startable codebase, not a signed or store-ready APK. Do not ship it before the suite's verification gates pass.
