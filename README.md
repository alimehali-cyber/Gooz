# Ananas (آناناس)

A Persian, offline, yearly-turn life-simulation for Android. This repository is the first playable vertical slice of the supplied **Ananas Complete Suite**. The PDF remains the product and verification source of truth; implementation choices are documented in [`docs/IMPLEMENTATION_MAP.md`](docs/IMPLEMENTATION_MAP.md).

## What is here

- Native Android Views, one-column RTL layout, 16sp Persian text, generous leading, accessible 48dp+ choices, local Vazirmatn fonts (OFL), and custom n=4 superellipse (squircle) surfaces.
- Minimal spatial hierarchy: a persistent year bar, inset paper surfaces, a lightly offset summary/event plate for depth, and instant pressed-state material. It uses color, spacing, and overlap rather than blur, heavy shadows, or motion, honoring the PDF's low-end-device and reduced-motion constraints.
- Four-step character creation, a compressed birth-to-school opening, a year/event/choice/causal-trace loop, a character sheet, family relationships, family ledger, eulogy/share sheet, settings, and about/licensing screen.
- Pure JVM model, deterministic named RNG streams, age-indexed event selection, integer centi-WA money, authored causal factors, first-life death floor, a basic NPC memory model, and a deliberately small sample event pack.
- Hand-written SQLite/WAL persistence with the suite's twelve-table layout, a transactional yearly write, persisted choice replay log, forward-only migration policy, and SAF-based `.ananas` backup/restore with integrity and content-version checks.
- No `INTERNET` permission, account, analytics SDK, ad SDK, billing SDK, or runtime network call. The Bazaar/Myket/FOSS Gradle flavors are seams, not store integrations yet.

The shipped pack currently contains **13 authored sample events**, not the 700 primaries + 120 ambient events in the suite's launch plan. The product cannot be treated as release-ready until the remaining content, calibration, independent Persian proofing, ESRA/store/legal checks, device spikes, and release integrations are completed. See the implementation map for the explicit gaps.

## Project layout

```text
app/                 Android Views app, Persian UI, assets, flavors
core/model/          Pure Kotlin save, character, event, NPC and result contracts
core/engine/         Pure Kotlin deterministic yearly simulation
core/text/           Persian numerals, WA formatting, Jalali display, normalization
core/content/        Content schema and 480-character gate
core/data/           SQLite/WAL storage and local replay history
tools/lint_*.py       Offline content and SQLite schema/backup smoke checks
```

`core-engine` has no Android dependency. UI strings live in Android resources; authored event text and event definitions live in `app/src/main/assets/content/`. The local backup container and import safeguards are documented in [`docs/BACKUP_FORMAT.md`](docs/BACKUP_FORMAT.md).

## Build and verify

Requirements: JDK 17 and Android SDK 35. The repository includes the Gradle 8.9 wrapper. First build requires the normal Gradle/Android plugin artifacts to be available to Gradle.

```sh
./gradlew test
python3 tools/lint_content.py
python3 tools/lint_database_schema.py
./gradlew assembleFossDebug
```

Other local build variants are `assembleBazaarDebug` and `assembleMyketDebug`. They currently use the same SDK-free implementation and do **not** contain Poolakey, Myket IAB, Tapsell, or Adivery.

No GitHub Actions/workflow files are present. These commands run locally only; no workflow is needed to work on the current branch.

## Design guardrails

- One visible choice per year; no timer and no online dependency.
- A result carries event/string keys and integer deltas; the engine never constructs Persian prose.
- Player-facing money is centi-WA and rendered as WA unless a verified conversion row is added. The current pack has no verified Toman conversion table, so the app does not show Toman figures.
- Replay depends on the local 32-byte salt, life index, content version, and ordered choice log. A content-version mismatch blocks opening instead of silently replaying against changed content.
- No emoji in player copy. Text and content budgets are checked by the offline linter and again when the pack is loaded.
- Font assets: Vazirmatn Regular, SemiBold and ExtraBold are distributed under the SIL Open Font License; see `app/src/main/assets/fonts/OFL.txt`.
