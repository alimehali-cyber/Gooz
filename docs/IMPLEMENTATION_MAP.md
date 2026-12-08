# Implementation map — PDF to source

Status labels: **Implemented** = usable source exists; **Partial** = first vertical slice only; **Open** = still required before a store submission. The PDF's verification gates and four launch blockers remain binding. The PDF was supplied out-of-band and is the binding spec for this work; this map tracks where the repository stands against it and must not be read as a completion claim.

## Product/design

| Suite piece | Source | Status / notes |
|---|---|---|
| D01, D07, D08 | `app/.../MainActivity.kt`, Android resources | Partial: single-column Views, RTL, 4-step setup, birth → age 3 → age 5 → school entry, one choice per screen, profile/family/ledger/eulogy/settings/about. UI uses custom squircle paths, light/dark system palettes, and layered tonal surfaces rather than blur or shadow animation. A mirrored icon set and API 24/30/35 TalkBack/device proofs remain open. |
| D02, D03, D09 | `core/model`, `core/engine`, `core/content`, `app/src/main/assets/content` | Partial: storylet keys, authored factors, 2–3-choice events including multi-branch Konkur tiers (8/25/13/54 per R03, deterministic KONKUR stream), an ambient calendar pass (one line per year, no choices, ≤120 graphemes), family-mode suppression, maturity-tag vocabulary enforced at load, signed integer deltas, shared 480/240/300/60-character ceilings. The full writer rubric/banned-vocabulary/ZWNJ and reachability gates are not complete. |
| D04 | `ledger` table and eulogy flow | Partial: local lineage and eulogy are in place. Achievements, restore-purchase flow, monetization prices and the complete replay/legacy progression are not. |
| D05 | `WorldState`, `Fa`, `SimulationEngine` | Partial: Jalali display and integer WA are implemented. Eight calibrated dials, era transitions, verified yearly Toman rows, asset hedges and the full economic tick remain open. |
| D06 | `Npc`, `NpcMemory`, engine and SQLite tables | Partial: parents are persistent, **per-life named NPC records** (Persian given-name tables in `names-fa.json`, hashed into the content version; the lineage surname is drawn once and inherited by later lives), closest-eight update, opinion drift toward zero, age-shaped NPC death hazard, five-memory cap and ≤1-year-expiry recall exist. The engine emits `recall.family.positive`/`recall.family.negative` keys and the resolution screen renders them. Full family/partner/child/career census and authored recall prose per NPC remain open. |
| D10 | `SimulationEngine` | Partial: age-band×sex fixed-point per-million hazard table (traffic/drug/illness/other), addiction ×2.5 drug + ×1.5 traffic, imprisonment ×1.3 all causes, health-scaled illness bonus, world road-risk additive traffic hazard, deterministic DEATH stream, anti-repeat recency penalty and first-life age-12 floor exist. The table is an ESTIMATE, not a life table — OQ-R05-01 remains open, as do gate calibration, exploit guards, the 10,000-life report and aggregate CI. |

## Technical

| Suite piece | Source | Status / notes |
|---|---|---|
| T01 | Gradle modules, app manifest | Implemented as six modules, Views baseline, API 24 / target 35, three flavors, pure JVM engine. No internet permission or network SDK is in the graph. Gradle wrapper restored to the official v8.9.0 scripts/jar (distribution URL kept at gradle-8.9-bin.zip, `distributionSha256Sum` deliberately not pinned until a verified hash is approved; `gradle/verification-metadata.xml` is still absent — dependency verification is open, not faked). Release builds R8 with no blanket keeps and only environment-opt-in signing. APK size/startup are not yet measured on reference devices. |
| T02 | `core/data/AnanasDatabase.kt`, `tools/lint_database_schema.py` | Partial: twelve tables, WAL, one non-exclusive/IMMEDIATE yearly transaction, per-life logs, integer money, content-version block, local snapshot, SAF `.ananas` archive export/restore with bounded ZIP input, SQLite integrity/content checks, pre-import recovery copy gated on an existing save, structured `ImportFailed` result, `family_surname` on the character row for the family ledger, plus data deletion. The mismatch screen now offers export/restore/reset actions. The archive path still needs Android instrumentation/provider tests; full migration fixtures and 20 invariants remain open. |
| T03 | `core/engine/SimulationEngine.kt` | Partial deterministic tick with age-bucketed event index, named streams (incl. DEATH and AMBIENT), integer weighted selection, multi-branch outcome tables, an ambient calendar pass, pass/age-up years with replay-safe log records, and keyed output. Full ten-stage schedule, compiled pack index, RNG goldens and p99 device proof are open. |
| T04 | `core/content/ContentRules.kt`, `tools/lint_content.py` | Partial: JSON sample pack rather than the planned per-event YAML + deterministic binary compiler. Current linter checks keys, ages, integer effects, no emoji/Latin digits, event choices and the year budget; reachability, duplicate similarity and headless play tooling are open. |
| T05 | — | Open: no performance spikes have been run on REF-LOW-3/LOW-1/MID-1. |
| T06 | `app/OfflinePorts.kt`, manifest | Partial: no-op ports and no network permission. No sync/identity/remote config is shipped. |
| T07 | `app/OfflinePorts.kt`, settings | Partial: local-only no-op telemetry boundary and privacy copy. The v1 does not collect or transmit analytics. |
| T08 | `core/text/Fa.kt` | Partial: Persian digit normalization, WA formatting without unsourced Toman, number words, Jalali display, bidi isolation and grapheme count. Full Jalali conversion, grammar/classifier set and rendered API 24/30/35 bidi proof remain open. |
| T09 | Gradle flavors, `OfflinePorts.kt` | Open for release: flavors are placeholders only. Bazaar/Myket billing, Tapsell/Adivery, purchase restoration, listing, signing and rollout are not integrated. |
| T10 | JVM tests, content linter | Partial: determinism/effect/death-floor/money-split/pass-year/outcome-branch/ambient tests and Persian-format tests exist. Since Phase 0 (2026-12-07), the **authored** `edu.konkur.result` pack encodes 8/25/13/54 permille branches (46.0% admission) and `tools/lint_content.py` fails the build unless admission sits in 430–490 permille; a separate synthetic-fixture unit test (chancePermille = 460) pins KONKUR-stream determinism, not the pack calibration. The suite's 200 golden seeds, 400 unit tests, device matrix, instrumented tests and manual charters are not yet present. |

## Content, verification and release blockers

- Current pack: 62 events (52 primary + 10 ambient) and 301 Persian strings. Launch target in C02 is 700 primary + 120 ambient event records; that volume is **not** represented here.
- Content still needs writer/editor review and independent Persian rendering/proofreading; automated character checks are not linguistic sign-off.
- The suite's four launch blockers are not silently treated as resolved: store content policy/checklists, ESRA/licensing content scope, the open R05 statistical question, and content-production capacity/review.
- Wage, education, household, mortality, and employment mechanics are design placeholders unless a source row is explicitly carried with the game. No unsourced Toman amounts are displayed.
- This repository is a startable codebase, not a signed or store-ready APK. Do not ship it before the suite's verification gates pass.

## Phase 0 record (2026-12-07, branch `arena/c8d27ea0-gooz`)

Phase 0 of `docs/PDF_GAP_AUDIT_AND_PLAN.md` executed. Findings and decisions:

- **G-009 fixed**: the authored `edu.konkur.result` outcome branches were 80/170/130/620 permille (38.0% admission, below the D10 gate). Now 80/250/130/540 permille (46.0%). `tools/lint_content.py` rejects the build if admission drifts outside 430–490 permille.
- **"Orphan" middle_exam strings were not orphans**: the live event is `edu.middle.exam` (age 12, `mehr` calendar). Deleting them broke the content gate; all five were restored from HEAD and the audit note was corrected (G-007 closed as a false positive).
- **G-011 accepted**: `DeterministicRng` is now a SplitMix64-family generator whose seed formula matches T03 (`splitmix64(FNV-1a(salt) ⊕ mix(life) ⊕ mix(year) ⊕ mix(hash(domain)) ⊕ mix(hash(event_id)))`); a reference-vector unit test pins the contract (370…/995… first and second draws at 1e6 bound).
- **G-034 fixed**: `save_meta.pack_set` is now `core` (the only pack that ships), previously `core,teen,family`.
- **G-070 accepted (deviation recorded)**: the shipped pack remains a single JSON asset pair (`events.json` + `strings-fa.json` + `names-fa.json`) rather than per-event YAML + a binary pack. The decision was owner-approved on 2026-12-07; the pack SHA-256 remains the content version and is verified at load; a future binary pack would be a compiler-only change.
- **G-082 (#14)**: the three flavors are declared via a shared loop so they cannot drift silently.
- **G-063 fixed**: the branch workflow now has an observed green run, `48026968303` for `389ae33` (2026-12-07): offline Python gates, JVM tests (including the authored-Konkur 1,000-salt admission check), `:app:compileFossDebugKotlin`, `assembleFossDebug` and the artifact upload all passed. APK artifact `ananas-foss-debug-apk` is 1,210,130 bytes, SHA-256 `8f8cd86f3057242c8355a6de98a156b863ac2128116e9780b858b35292cb6232`. This is debug-build evidence only, not a release/device/store result. Earlier CI failures fixed en route: test-construction drift, an inexhaustive `SaveLoadResult` branch, and CI diagnostics that hid the nested cause.
- **G-079**: `distributionSha256Sum` remains unpinned; a verified hash is not obtainable from this sandbox (only GitHub/npm/PyPI hosts are reachable). It stays documented, not faked.
- Still open after Phase 0: everything in the plan's Phases 1–9 — unemployment dial, expenses, era dials, R04 mechanics, content volume (62/820 events), release engineering, device verification, and the four launch blockers. **The Konkur calibration fix does not make the game calibrated; it makes one gate honest.**
