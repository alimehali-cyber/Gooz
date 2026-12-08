# Ananas — PDF-vs-repository audit and multi-phase implementation plan

- Date: 2026-12-07
- Branch: `arena/c8d27ea0-gooz` (branched from `b1db47e475bfe9f26b88164feebe4d5558c1c678`)
- Source of truth: `Ananas_Complete_Suite.pdf` (166 pages, 36 pieces + appendix, dated 1405-09-16)
- Repository audit compared against: every piece S01–S04, R01–R05, D01–D10, T01–T10, C01–C02, V01–V05, the front matter (standing constraints L1–L6) and the appendix (suite plan, standing protocol).
- Status legend: **Implemented** (usable source exists) · **Partial** (first slice only) · **Missing** (nothing exists) · **Process** (not code; requires people/law/store action) · **External** (needs something outside the repo/sandbox: devices, legal, hiring, research data).

This document is an audit, not a completion claim. It supersedes nothing in `docs/IMPLEMENTATION_MAP.md` except where explicitly noted; both documents must remain honest about what is verified and what is not.

---

## 0. Executive summary

**The repository is a credible, honest vertical slice of the suite — not an implementation of it.** Rough content scale: 62 of 820 targeted events (7.6%), 301 of an estimated 6,000+ required Persian strings, a deterministic engine and linters that genuinely pass, a persistence layer close to the spec, and zero release engineering. At the audit snapshot it had never compiled and CI had never run; Phase 0 later observed CI run `48026968303` green and produced a FOSS debug APK artifact. The four pre-launch blockers named by the suite (store policy, licensing scope, life-table calibration, a second writer) remain open.

What is genuinely good: the six-module layout, the pure-JVM deterministic engine, named RNG streams, authored causal factors with multi-branch Konkur outcomes, the ambient calendar pass, the hand-written SQLite/WAL layer with a twelve-table layout mirroring T02, the backup/restore path with integrity checks, the family-mode switch enforced at load time, linters that enforce the 480-character year budget and Persian-digit/zero-emoji rules, and the repo's habit of labelling estimates instead of fabricating numbers. The suite's hardest constraints (L1, L2, L5, L6) are structurally honoured in the code that exists.

What is missing, in size order:

1. **Content volume and quality machinery (C01/C02/T04).** 62 events vs 700 primary + 120 ambient launch scope; ambient events carry no `calendar_tag`; no reachability solver, no duplicate-similarity gate, no silent-year measurement; no independent Persian proofread; no writer pipeline (YAML/binary or a formally accepted JSON deviation).
2. **Release engineering (T09/S04/V05).** No SDKs, no store listings, no ESRA filing, no signing, no rollout plan, no legal read. Flavors are identical placeholders.
3. **Verification infrastructure (T10/T05/D10).** ~18 JVM test methods vs the suite's ~400 unit tests + 200 golden seeds + device matrix + 12 manual charters + failure injection. All five performance spikes unrun. No device has ever been attached to this code.
4. **Simulation conformance (D02/D03/D05/D06/D10).** Economy subtracts no expenses at all; the rent ratchet and unemployment dial are write-only; era dials e1–e4 do not exist; the Konkur authored branch now encodes 46.0% admission, but the broader simulation conformance work remains open; trait modifiers, ±12/year stat caps, once-per-life events and per-event cooldowns are absent; marriage/divorce/fertility mechanics (R04) and children-as-persistent-NPCs (DEC-R04-04) do not exist; achievements table is never written.
5. **Onboarding and telemetry closure (D08/T07/V04).** No age gate (S04-B3), no session-two opt-in sheet, no local event store, six of nine whitelisted telemetry events are never emitted and `record()` discards everything.

The plan in §4 walks from a truthful baseline to a shippable build across nine phases, then a post-launch phase. Every gap found in the audit (G-001…G-090, §2–§3) is assigned to exactly one phase. Phase 0 can start immediately; content production (Phase 5) is the schedule's critical path and should be staffed in parallel from week 1; the release phase cannot finish before the four V05 launch blockers close.

Read-this-first caveat: **no number in this document or in the repo is "done" until the CI workflow passes at least once and, for anything perf- or device-related, a reference device has measured it.** Until then every estimate stays labelled an estimate.

---

## 1. Method

1. Read all 166 PDF pages, including front matter (L1–L6, V05's four blockers), strategy (S01–S04), research (R01–R05), design (D01–D10), technical (T01–T10), content (C01–C02), verification records (V01–V05) and the appendix (suite plan + project memory).
2. Read the repository exhaustively: build files, CI workflow, all five core modules, the app module (`MainActivity.kt` ~1,150 lines, `GameContent.kt`, `OfflinePorts.kt`, `SquircleDrawable.kt`), assets (`events.json`, `strings-fa.json`, `names-fa.json`), persistence, linters, tests, docs.
3. Cross-checked the suite's own verification pieces (V03: 5 corrections; V04: 6 corrections incl. the INTERNET-permission conflict and the rewarded-reroll reward; V05: readiness verdict) — these remain binding and are carried into the plan.
4. Counted what exists: 62 events (52 primary + 10 ambient), 301 Persian strings, 72 name-table entries (24/24/24), 177 UI strings, ~18 JVM test methods across 2 test files at the Phase 0 checkpoint, an observed green FOSS-debug CI run and APK artifact at `389ae33`, and 0 devices measured.

---

## 2. Piece-by-piece gap audit

Each row: what the PDF requires → what the repo has → status. Gap IDs `G-nnn` cross-reference §4's phases.

### 2.0 Standing constraints L1–L6 (PDF front matter)

| ID | Requirement | Repository reality | Status |
|---|---|---|---|
| L1 | Yearly turn only | One year per turn; pass-year affordance «این سال را گذراندم» records a `pass` choice for replay safety | **Implemented** |
| L2 | Offline-first v1 | No `INTERNET` permission in the manifest; no network code; no SDK | **Implemented** (with V04-C3 caveat: SDKs may later force the permission; claim must then be amended honestly, not silently) |
| L3 | API 24+, 2 GB floor, ≤25 MB, ≤2.5 s cold start, ≤150 MB heap, ≤100 ms tick | API 24 ✓, targetSdk 35 ✓, Views ✓, skeleton frame ✓ — none of the budgets measured; size unknown; tick p99 unproven | **Missing (unverified)** → G-063, G-066 |
| L4 | Reference devices REF-LOW-3/LOW-1/MID-1 | None of the spikes T05-S1…S5 have ever run; no `perf/` directory | **Missing** → G-066 |
| L5 | Persian primary, RTL | `supportsRtl`, RTL layout, Vazirmatn from `assets/fonts`, Persian digits via `Fa`, RTL tests for text (`FaTest`) | **Partial** (unproven on API 24/Chinese-locale devices, bidi audit open) → G-041, G-045 |
| L6 | Zero emoji anywhere (product/docs/store) | Enforced in `ContentRules`, `lint_content.py`; `hasNoNonPersianDigits`, pictograph scan, docs lint-clean by convention | **Implemented** |

### 2.1 S01 — Market, devices, distribution (research, no code deliverable)

Binding outputs: reference device matrix (T05), store order Bazaar→Myket (T09), >80% of phones < USD 300 device-floor framing, G-066/G-053. **Process/External** — the research itself is done in the PDF; the *consequences* (spikes, flavors, listings) are open. TAM numbers are evidence, not code; nothing to port.

### 2.2 S02 — Retention and session targets

| Requirement | Reality | Status |
|---|---|---|
| D1 ≥32%, D7 ≥11%, D28 ≥5%, 3–6 years/session, ≤90 s/year (PARAM-S02-001..007) | No telemetry is stored or transmitted; `LocalOnlyTelemetry.record()` drops every event silently; D1/D7/D28 uncomputable on device | **Missing** → G-008 (boundary), G-062, T07 work in §4 Phase 6/8 |
| No ads inside a year; ads only between lives; rewarded opt-in & capped (DEC-S02-02) | No ads exist (FOSS flavor) | **Partial** (safe, but the between-lives placement and rewarded cap are unbuilt) → G-054 |
| Causal transparency as the competence lever (DEC-S02-03) | Authored factors shown «چون…» on the resolution screen; trace truth unverified; no CI golden test | **Partial** → G-012 (verifier), Phase 1/8 |
| Relatedness via NPC memory, family persistence, shareable eulogy | Parents are named NPCs with a 5-slot memory and one recall line; spouse/children NPCs never created; eulogy shareable via `ACTION_SEND` ✓; lineage surname persists ✓ | **Partial** → G-027, G-028 |

### 2.3 S03 — Persian language and orthography standard

| Requirement | Reality | Status |
|---|---|---|
| Vazirmatn, subset, 400/600/800 weights for screen density budgets | Three static weights ship (Regular/SemiBold/ExtraBold), OFL text present; **not subsetted**; full font cost unknown (likely ~0.5–1 MB each); ≤25 MB unverified | **Partial** → G-059 |
| Persian digits only; `٬`/`٫`; word-abbreviated big money; no «تریلیون» | `Fa.digits/groupedDigits/wa` implemented; thousands/decimal separators correct; money shows only `واحد` (no Toman rows — correct by the no-unsourced-numbers rule) | **Implemented** (minus verified rows) → G-039 |
| ZWNJ everywhere the Academy standard applies | `Fa.normalize` repairs a couple of cases only; **no `zwnjCheck` rule engine**; neither linter rejects missing/extra ZWNJ | **Missing** → G-036 |
| 480-char year budget (body ≤300/≤240, choices ≤60, trace ≤60, preview ≤40) | `ContentRules`, `lint_content.py` enforce body/choice/preview/480; ambient ≤120 enforced; per-key counting ✓ | **Implemented** |
| Grapheme measurement | `Fa.measure` (BreakIterator, locale "fa") — reasonable, but the Python linter has its own `graphemes()`; the two disagree on edge cases (noted non-blocking before) | **Partial** → G-040 |
| Persian/RTL typography: 16 sp, 1.75 leading, 34–42 chars/line, mirrored icons, right scrollbars | Views implementation is single-column RTL; 16 sp body ✓; 1.75 line height ✓ (`text()` lineSpacingMultiplier — audit); icons: no directional icon set exists to mirror; scrollbar edge unverified | **Partial** → G-045 |

### 2.4 S04 — Cultural, legal, store-policy constraints (binding for content and release)

| Requirement | Reality | Status |
|---|---|---|
| Target ESRA 15+; family mode hides crime/addiction entirely (DEC-S04-01) | `familyMode` flag; ContentRules suppresses tagged events; toggle in settings ✓ | **Implemented** |
| First-launch birth-year confirmation age gate; stores nothing; defaults 15+ (S04-B3) | **Absent** — creation starts directly at sex; no age gate anywhere | **Missing** → G-047 |
| No sexual/alcohol/gambling/religious-stat/political content, no real persons/brands | Content currently contains no such content (linter bans emoji/digits only — the **banned vocabulary list is not enforced**) | **Partial** (content OK today; gate absent) → G-005/Phase 5 linter v2 |
| Store billing only; off-store exchange is a grade-1 violation (DEC-S04-03, FACT-S04-012) | No payment path exists; flavors are placeholders | **Missing** → G-053, G-055 |
| Content frozen at licensed scope; post-launch packs need formal amendment (DEC-S04-04) | A process/release-plan constraint; no document in repo records the freeze | **Missing (recorded nowhere)** → G-057, Phase 7 |
| Official stores only in v1; rating after release ≤7 working days (S04-B3) | Release plan absent; flavors unused | **Missing** → G-056, G-057 |
| 15+ ESRA pictograms on listing | Listing absent | **Missing** → G-056 |

### 2.5 R01 — Life stages and the Jalali calendar

| Requirement | Reality | Status |
|---|---|---|
| Year opens at Nowruz; Mehr school-opening cost shock; 19–27 largest weight; draft 14–24 months; marriage anchors | Engine: generic year tick, fixed birth year 1405, era e5; **no Nowruz/Mehrand semantics in simulation** — Mehr spike exists nowhere; calendar_tag field parsed but unused | **Missing/Partial** → G-006, G-018 (Mehr), G-087 |
| Jalali display only (never Gregorian internals) | Years are plain integers (1405…); no Gregorian conversion anywhere ✓ (correct); `Fa.jDate` formats Jalali y/m/d but **no Jalali↔Gregorian algorithm exists** | **Partial** → G-035 |
| Friday weekend; Iranian week | Not modelled (no days at all — acceptable for annual turns; must be documented) | **Documented deviation** (§6) |
| Elderly care on children; Mourning sequence on parent death | Parent-death event exists (content); no mourning cost mechanics | **Partial** → G-018 |

### 2.6 R02 — The economy in wage units (WA)

| Requirement | Reality | Status |
|---|---|---|
| 1 WA = statutory minimum wage of that game-year; centi-WA integer money | ✓ `money.wa` is integer centi-WA throughout engine/DB/linters | **Implemented** |
| 1404 anchor: 10,399,000 Toman; ~629 WA for 60 m² Tehran flat; food 0.36 WA/person/month; rent 37.6% YoY ratchet | **None of the anchors is wired into the simulation.** No expenses are subtracted anywhere (`applyAnnualEconomy` adds flat 180 centi-WA… actually flat income 1.8 WA for employed and decays cash otherwise — zero expenses). Rent ratchet writes `world.rentPressure` (+2/year, unbounded effect) but nothing reads it. `schoolQuality`/`unemployment` dials are inert. | **Missing** → G-016, G-018, G-020, G-021, G-084 |
| Cash decays 30–50%/year; gold/property/currency hedge | Cash decays 35%/year for non-employed — correct order of magnitude, wrong plumbing (not era-dialled, applies to employed differently, unparameterized) | **Partial** → G-020, G-084 |
| Verified Toman display only for years with a verified row (DEC-R02-02) | `Fa.money()` shows `«N واحد»` always; `verifiedTomanRows` empty — honest, but the 1404 e5 anchor row is missing; should show Toman for e5 only | **Partial** → G-039 |
| Youth unemployment 20.3% gates job events (R02, D10-C) | Dial exists (`unemployment`), always 0, never read | **Missing** → G-021 |
| House price 629 WA, gold, debt, informal family lending with social cost | `asset.gold.wa`/`asset.property.wa` quality constants exist; nothing reads/writes them; no family-lending mechanism | **Missing** → G-018, G-020 |
| e5 only at launch; earlier eras have no verified dials → estimate-flagged presets, Toman figures suppressed | Era system: `eraId` fixed `e5`; no e1–e4 presets; no suppression logic (nothing ever shows Toman, which is accidentally safe) | **Partial** → G-019 |

### 2.7 R03 — The Konkur machine

| Requirement | Reality | Status |
|---|---|---|
| 1405: 1,070,241 applicants; ~46% admitted; 60/40 record/exam; tier split 8/25/67→mass | `edu.konkur.result` implements 4-branch outcomes on a dedicated `KONKUR` stream ✓, school-record/exam effects ✓. Phase 0 changed the authored permille to 80/250/130/540 (46.0% admission) and added the content gate plus an authored-pack 1,000-salt engine test. | **Fixed (authored distribution + gates); simulation calibration remains open** → G-009, G-065 |
| IMPORTATION_MAP claims "≈46% verified at 239/500" | The 239/500 refers to a **synthetic test fixture** (`chancePermille = 460` in a unit test), not the authored pack. Phase 0 corrected the claim and added an authored-pack 1,000-salt gate | **Fixed docs** → G-080 |
| Capacity mix Payam Noor 34 / day 30 / nonprofit 24 | Not represented (design input for tier-3 mass behaviour; low priority, note only) | Noted → Phase 5 content |

### 2.8 R04 — Family, marriage, relationship norms

| Requirement | Reality | Status |
|---|---|---|
| Marriage = three-term negotiation (dower, housing, co-residence; DEC-R04-01) | **Absent.** Marriage events exist as prose-ish events with simple effects; no structured negotiation, no dower variable, no housing expectation | **Missing** → G-017 |
| Divorce = economic settlement; 41/100 marriages; hazard peaks years 3–12 of marriage, modified by money stress, family, addiction, incompatibility; dower = settlement (DEC-R04-02) | One divorce-tagged event (`family.divorce`); no hazard curve; no economic settlement mechanics | **Missing** → G-017 |
| Fertility <2.1 since 1397; first child at ~28–32; 4–4.5 year marriage→child gap; 1.5 median children | No fertility model; **children NPCs are never created** anywhere in code or content | **Missing** → G-017 |
| Singleness is a full life path with 60+ years of content (DEC-R04-03) | Event pool past 30 is ~12 primary events (see G-005) — the single-life path collapses; the design's own warning (B4) is unmet | **Missing** → G-005, Phase 5 |
| Family = NPC backbone (parents/siblings/spouse/children/in-laws) | Only two parents exist; no siblings/spouse/children creation; in-laws nonexistent (PDF allows in-laws as opinion modifiers only) | **Missing** → G-027 |
| 18M unmarried adults; 32,196 marriages >50 (late remarriage normal) | No late-marriage/remarriage mechanics | **Missing** → G-017 |

### 2.9 R05 — Health, addiction, death

| Requirement | Reality | Status |
|---|---|---|
| Death hazard by age/sex/cause; traffic 18–24 peak; 80% men; Shahrivar ×1.4; addiction ×2.5; imprisonment ×1.3; illness after 45 rising; first-life floor 12 | Fixed-point per-million hazard table ✓; sex rows ✓; traffic peak shape ✓; addiction ×2.5 ✓ (+×1.5 traffic addition — engine adds traffic too, defensible); imprisonment ×1.3 ✓; health-illness bonus ✓; first-life floor 12 ✓; **Shahrivar seasonality absent** (years have no months); table is ESTIMATE (OQ-R05-01 open) | **Partial** → G-022, G-023 |
| 19,540 road deaths/1404 = traffic-signature of young adulthood; 378,729 injured → injury state | No injury state | **Missing** → Phase 1/5 (injury archetype) |
| Addiction: state with entry/treatment/relapse; never a reward; labourers >22%, women 0.6% prevalence; treatment via Article-15 centres exists at scale | `status.addicted` flag ✓; exactly one addiction-tagged event; no treatment/relapse loop; no employment-class prevalence weighting | **Missing** → G-016/1, G-017-adjacent; content Phase 5 |
| Eulogy screen = shareable artifact (age, cause, 3 headline events, survivors) | Eulogy screen ✓ shareable ✓; content lacks "who survived"/three headline events | **Partial** → G-051 |
| Life tables [NOT-FOUND] → ESTIMATE + validation path | Table is ESTIMATE; OQ-R05-01 never closed | **Open external** → G-073 |

### 2.10 D01 — Vision, pillars, core loop, MDA

| Requirement | Reality | Status |
|---|---|---|
| ~90 s/year; loop summary→event→choice→trace→deltas→preview; life loop with eulogy→next life; family ledger as replay engine | Loop exists on screen; pass-year exists; next-life with ledger inheritance (one trait, estate 0–20%? — engine/UI: new life inherits lineage surname and ledger is written on death; **estate inheritance of 0–20% is NOT applied**) | **Partial** → G-028 |
| Success bar: D1/D7/D28 targets | Not measurable (no telemetry, see S02) | **Missing** → Phase 6/8 |
| No power carryover; anti-frustration | Stats don't carry ✓ (new life resets); ledger inheritance = 1 trait + surname + estate miss → add estate term | **Partial** → G-028 |

### 2.11 D02 — Content and event schema

| Requirement | Reality | Status |
|---|---|---|
| Storylet + qualities + weights + calendar + maturity + money + causal trace | Model implements event/choices/conditions/maturity/calendar field/causal keys/outcome tables/ambient audience ✓ | **Implemented (schema shape)** |
| `cooldown_years` per event | **Absent from JSON; engine hardcodes 5 years**; no per-event cooldown anywhere | **Missing** → G-010 |
| `once_per_life` | Absent | **Missing** → G-010 |
| WeightExpr = base × age_curve × state_mult × recency × pack_mult (integer %) | Flat integer weight; recency penalty implemented (0.15/0.35/1.0) ✓; no age curves, no state multipliers, no pack multiplier | **Partial** → G-011 |
| Bucketed index age×sex×calendar (T03-C) | Bucket by exact age only (`Array(101)`); pack filter hardcodes `core|teen|family`; **calendar ignored** | **Partial** → G-012 |
| Money rule: 64-bit integer centi-WA; REAL banned | Int arithmetic everywhere (Int overflow risk at ~21M WA — acceptable, but PDF says 64-bit; **Int is not 64-bit**) | **Partial** → G-018 (widen to Long in model — breaking change, do in Phase 1) |
| 2–3 causal factors declared ≠ inferred | ✓ enforced at load | **Implemented** |
| Effect ops add/sub/set/clamp/roll | add/sub/set/clamp ✓; `roll` absent | **Partial** (roll used nowhere; note) |
| Versioning + content_version hash blocks mismatch open | ✓ SHA-256 of pack bytes → `sha256:…`; mismatch screen blocks open ✓ | **Implemented** |

### 2.12 D03 — Causal transparency

| Requirement | Reality | Status |
|---|---|---|
| Trace = 2–3 authored factors from 5 kinds (stat band/trait/prior choice/money/world) | Keys authored ✓; factor kinds not typed (no `kind` in JSON) | **Partial** → G-011/Phase 5 linter v2 |
| «چون» lead, ≤60 chars, ≤40/factor | Keys exist; **no trace-length check on the composed string**; ContentRules checks each factor ≤40 ✓ | **Partial** → Phase 1/5 |
| "Luck" named when chance decided; Konkur 10% luck explicitly traced | `cause.luck` key used in Konkur branches ✓; no automatic «شانس» fallback when factors are exhausted | **Partial** → Phase 1 |
| Build-time verifier: declared factor had non-zero weight & crossed its band, else build fails | **Absent** — nothing verifies factors are real | **Missing** → G-013-adjacent; Phase 1 (verifier) + Phase 5 (reachability) |
| Trace contradicts delta → CI assertion (D03-F) | **Absent** | **Missing** → Phase 8 gate |
| Golden test: 1,000 seeded lives, all traces truthful & in budget | Absent | **Missing** → Phase 8/G-065 |
| Next-year preview is a title only; never reveal probabilities/axes/NPC numbers | ✓ no probabilities shown; hidden axes ✓; NPC numbers never shown ✓ | **Implemented** |

### 2.13 D04 — Progression, legacy, achievements, monetization

| Requirement | Reality | Status |
|---|---|---|
| ~60 local achievements; milestone/rare-path/ironic/generational; local only, no accounts/leaderboards | `achievements` table exists in SQLite; **no achievement is ever written; no UI; no definitions** | **Missing** → G-028, Phase 6 |
| Family ledger with ~1 inherited trait + 1 inherited flag + estate 0–20% + 1–3 ancestor-ghost events; 5 lives → family arc view | Ledger table written on death ✓; surname inherited ✓; starting trait inherited? (new life uses player-*chosen* trait — **not** ancestor-inherited); ghosts absent; after-5-lives arc absent; estate 0–20% not applied | **Partial** → G-028 |
| Monetization surfaces: free core; ad removal 99,000; «دفتر خاطرات» 79,000; story packs post-launch; rewarded ≤1/life reroll, never money; interstitial ≤1 per 2 lives, only between lives | **None** (FOSS only; no SDK; no placements) | **Missing** → G-053, G-054, G-055 |
| Revenue sanity model (~337M Toman net, catalogue-not-machine) | A planning input, not code | **Process** (recorded in docs) |
| Eulogy is the only share mechanism; no backend | ✓ share sheet, no network | **Implemented** |

### 2.14 D05 — World state, era clock, economy model

| Requirement | Reality | Status |
|---|---|---|
| `WorldState`: year + era_id + 8 dials; no background simulation | Exists ✓ (year, eraId, inflation, unemployment, rentPressure, schoolQuality, healthAccess, familyNorms, roadRisk, opportunity); no background sim ✓ | **Implemented (structure)** |
| Five eras with presets; e5 verified anchors; earlier eras ESTIMATE-flagged; unverified eras suppress Toman | Only e5 label exists; **no era presets at all; no suppression flag** | **Missing** → G-019 |
| Era reaches player via exactly 3 channels: event availability (year_between), prices, ambient tone | 0 of 3 wired (no `year_between()` conditions, no price table, no tone key) | **Missing** → G-019 |
| Economy: income by track × modifiers; expenses (food 0.36, rent ratchet, Mehr school spike, debt service, ceremony) | Income: flat 1.8 WA/yr employed only (no track variation, no modifiers from education/city/era/health); **expenses: none** | **Missing** → G-018 |
| Assets: cash decay; gold/currency/property hedges; debt two kinds (formal fixed claim; informal family loan with social cost) | Cash decay ✓ (flat 35%); hedges ✗; debt: money-claim only (no interest, no family-loan social cost) | **Partial/Missing** → G-018, G-020 |
| Data honesty: no invented numbers; dials authored, labelled | Repo is disciplined here ✓ (no Toman shown; ESTIMATE labels) | **Implemented** |

### 2.15 D06 — The NPC model

| Requirement | Reality | Status |
|---|---|---|
| Max ~30 NPCs; 8 closest updated yearly; others lazy with 5-iteration catch-up | Parents only (2 NPCs); closest-8 selection ✓ (by |opinion|); **no lazily-updated others; no siblings/friends/colleagues/spouse/children NPCs ever** | **Partial (severely thin census)** → G-027 |
| 5-slot memory; recall clauses authored per valence×kind; max 1 recall/year | Memory list ✓ (cap 5, 15-year expiry ✓); recall surfaced as two fixed keys (`recall.family.positive/negative`); **no authored per-family/valence clause set** (D06-E asks for «هنوز آن سال را فراموش نکرده‌ام…» style variants tied to trait "forgiving/resentful") | **Partial** → G-027 |
| Names: curated Persian, frequency-weighted, ~1,100 entries (400m/400f/300 surnames), unique per life, no famous/political names | `names-fa.json`: 24 male / 24 female / 24 surnames — 72/1,100 (6.5%); uniqueness per life ✓; untracked in git → **not even versioned** | **Missing (scale) + hygiene** → G-003, G-081 |
| Name selection is part of the deterministic model (name_seed) | UI uses `SecureRandom()` for name/surname picks — outside the RNG contract; replay tuple does not cover names (they persist in save, so functionally OK, but impure and untestable) | **Partial (impurity)** → G-090 |
| In-laws = opinion modifiers on spouse, not NPCs; spouse death → remarriage offers after 1–2 years; children become ledger-eligible at 18 | None of this exists | **Missing** → G-017, G-027 |
| NPC vs player opinion drift toward 0 by 1–2/yr unless memory intervenes | ✓ (elapsed 1–2/yr, relationshipDelta overrides) | **Implemented** |

### 2.16 D07 — UI, UX, information architecture, RTL system

| Requirement | Reality | Status |
|---|---|---|
| Seven screens, single column, no drawer/tabs, bottom back always returns to year | Eight enum entries (YEAR, PROFILE, FAMILY, LEDGER, SETTINGS, ABOUT, EULOGY, CREATE) ✓ single column ✓ no drawer ✓ | **Implemented (IA)** |
| Year screen order: top bar (Jalali/age) → summary ≤3 lines → body → choices 2–3 → «چون» resolution → delta chips → next-year preview; choices never move | Order implemented ✓; preview line ✓; 44dp top strip «۱۴۰۵ · ۵ سالگی» ✓ | **Implemented** |
| Delta chips: Persian digits, sign+word not colour-only | ✓ label + signed amount + no colour encoding | **Implemented** |
| One decision per screen; no timers; no modals except destructive confirm; 48dp targets | ✓ mostly; confirm dialogs only for destructive ops ✓ | **Implemented** |
| TalkBack labels + consequence band spoken on choices | Buttons carry `accessibleLabel`; consequence band («پیامد: متوسط») **not spoken**; ad-removal/rewarded buttons N/A | **Partial** → G-042 |
| 1.3× text scaling must not clip; wrap-content everywhere | `textScale` exists and is applied in creation; global clipping/overlap proof absent | **Partial** → G-043 |
| RTL: right scrollbars, mirrored `-ldrtl` icons, numbers never at line edges, bidi isolation for Latin | Bidi isolation via `Fa.isolate` implemented but **not audited at render sites**; no directional icons exist at all (nothing to mirror); scrollbars default | **Partial** → G-041, G-045 |
| Contrast ≥4.5:1; no colour-only meaning; reduced motion ≤150 ms | Palette is dark-on-light (+ night variant); no measured contrast audit; reduced motion n/a (no animations) ✓ | **Partial** → G-044 |
| Edge states: corrupt save → restore autosave + plain message; storage full → refuse new life; ads SDK absent → rewarded hidden; missing pack → suppress + notice | Corrupt: reset/export screens exist but **auto-restore is not automatic**; storage-full: unhandled (crash on write); ads: no integration; missing pack: load-time `ContentRules` failure → crash path, no graceful notice | **Missing/Partial** → G-029, G-049 |
| Skeleton before content parses; first frame ≤1.35 s | `renderLoadingSkeleton` ✓; unmeasured | **Partial** → G-063 |

### 2.17 D08 — Onboarding and first session

| Requirement | Reality | Status |
|---|---|---|
| 4-tap creation: sex / city tier / family band / 1 of 3 traits + optional name + era link (e5 default; older eras behind «زندگی در سال‌های دیگر») | Creation: sex ✓, city ✓, family band ✓, trait ✓ (3 offered), name ✓, **era link absent** (e5 fixed by C02, acceptable, but the locked «دهه‌های دیگر» forthcoming entry from C02-E is also absent) | **Partial** → G-047, G-087 |
| Ages 0–6 compressed to ~90 s; micro-choice at 5; full event at school entry (6/7); explicit preview of next 4 years | Intro stages exist (introStage 0..3), micro-choice at 5 ✓ (`flag.played_outside`), school-entry event at 6/7 ✓; «next 4 years» preview at school entry — content-dependent, unverified | **Partial** → Phase 4 audit |
| Teaching causality: 1-factor (y5) → 2-factor (y7) → honest 3-factor with «شانس» (y12) | Content supports factors generically; **no audit that ages 5/7/12 carry the ladder** | **Partial** → Phase 4/5 |
| First-life: no death before 12; low band is most eventful not most punishing; first choice <60 s | First-life floor ✓ (lifeIndex==1 only — matches «a character's first life» reading; note gap: later lives of the same save allow earlier death, per D08 wording «first life» — OK); low-band eventfulness unaudited; 60 s unmeasured | **Partial** → G-048 |
| Age gate at first launch (S04-B3) | Absent (see S04) | **Missing** → G-047 |
| Instrumented: app_open, life_created, year_advanced(age), first_choice_made, session_end(years) | `life_created`, `year_advanced`, `life_ended` recorded — but to a black hole (no store); `first_choice_made`, `session_end`, `app_open` never emitted | **Missing** → G-062/Phase 6 |

### 2.18 D09 — Writer bible (voice, tone, rules of the sentence)

| Requirement | Reality | Status |
|---|---|---|
| Register table (3rd-person past narration; شما chrome; تُو only in trace; warm restrained eulogy) | Enforced by nothing; convention in authored strings looks right; no linter rule; no review rubric in PR (no PRs) | **Missing (enforcement)** → Phase 5 linter v2 + Phase 8 proofread |
| Banned: politics, real brands/persons, slang, gaming jargon, mockery of groups | **Not enforced anywhere** (would pass today) | **Missing** → Phase 5 |
| Hard subjects table (death narrated; addiction costed never euphoric/method/high; divorce no villain; poverty arithmetic; prison no glamour; no suicide depiction) | Content today complies (very little hard content exists); **unenforced for the 758 events to come** | **Missing (enforcement)** → Phase 5 |
| Persian craft: ZWNJ, digits, no kasra, split compound verbs, 8–14-word sentences, one idea/sentence | Not enforced (no zwnjCheck) | **Missing** → G-036 |
| Eight-criterion review rubric; six to pass; glossary spreadsheet; monthly read-aloud | **None of it exists** | **Missing** → Phase 5/8 |
| Humour from specificity, never mocking | Content today: small doses of dry humour ✓; no test | **Partial** |

### 2.19 D10 — Balance, difficulty, the shape of a life

| Requirement | Reality | Status |
|---|---|---|
| Stats 0–100; growth caps (health −0.5/yr after 30, −1.5/yr after 50; education_capital −2/yr unstudied; intelligence/education soft caps 85/100; soft cap 90/95) | **None of the decay curves exist.** Nothing degrades health/mood; education never decays; no soft caps except a flat 0–100 clamp | **Missing** → G-014 (curves in Phase 1) |
| +12/year cap; ≤3 stats per choice | Absent | **Missing** → G-014 |
| Traits: 3 slots; ±8–12% weight/slope; product capped ±20% (e.g. سخت‌کوش +10% education growth, −5% free-time mood; کنجکاو?? no: شجاع/محتاط inverse pairs; خوشحال? «خوش‌شانس» +5% favourable rolls) | Traits stored ✓ (5 traits, 3 creation choices); **zero mechanical effect anywhere**; no event-weight modification; no stacking rule | **Missing** → G-015 |
| Four gates: Konkur (46%, tiers 8/25/13/54 — done mechanically, miscalibrated); Draft (auto, after education end + ≤1 yr, 14–24 mo block); Marriage (peak 22–30w/25–33m); Job (youth unemployment 20.3%) | Konkur ✓/=38% (G-009); Draft: service events exist? (`status.serving`, 14–24 month block absent — serving is a counter but no auto-trigger at 18/M); Marriage: no offer-rate mechanic; Job: no unemployment use | **Partial/Missing** → G-016 |
| Death hazard: see 2.9 | Partial ✓ | **Partial** → G-022 |
| Honest dice: Konkur 10% luck (explicitly in factors ✓), job 20%, chemistry 30%, death 100%; actions never overridden | Konkur ✓; others implicit | **Partial** → G-024 |
| Exploit guards: recency fired_ids ✓; rewarded reroll ≤1/life (n/a, no ads); save-scum (gate roll at year-end atomic write — plausible ✓ unverified); +12/yr cap ✗; three-stat cap ✗; no purchasable immunity ✓ | | **Partial** → Phase 1/8 |
| Tuning protocol: all balance numbers in one data file (not code); 10,000-life CI report (median death age 68–74, Konkur 43–49%, married-by-35 ≈60–70%, median education 12–14); ±3-point tolerance; balance change ships with report | Numbers live inline in `SimulationEngine.kt` (hazards), mixed into events.json (Konkur), and the 10,000-life harness does not exist | **Missing** → G-061, G-065, Phase 8 |

### 2.20 T01 — Technology stack and architecture

| Requirement | Reality | Status |
|---|---|---|
| Kotlin, minSdk 24, target 35, R8 full mode + shrinking, arm64+armeabi-v7a, no NDK, min RAM 2 GB floor, six modules, zero Android deps in core-engine/model | ✓ all six modules; engine/model/text/content are pure JVM ✓; flavors exist; R8 release configured with no blanket keeps ✓ (honest); unsigned release without env key ✓; `:ui` and `:platform` modules folded into `:app`/`:core:data` (deviation) | **Implemented (structure)** (deviation §6) |
| Views+RecyclerView baseline; Compose only if T05-S1 spike wins | Views ✓; **spike never run; decision unproven** | **Missing** → G-066 |
| No DI; service locator | No DI at all ✓ (superset of the decision) | **Implemented** |
| Hand-written SQLite; no Room | ✓ | **Implemented** |
| Startup ≤1.35 s to first frame; SDKs init after frame | Skeleton first ✓; **unmeasured; ads/IAP init N/A yet** | **Partial** → G-063 |
| ≤25 MB; measured component budget 9–14 MB | Unobservable until a build exists | **Missing** → G-059 |

### 2.21 T02 — Data model, save format, migrations

| Requirement | Reality | Status |
|---|---|---|
| 12 tables, exact layout in spec | 12 tables ✓ (schema-lint verified); column positions differ (allowed); `family_surname` added ✓ (superset) | **Implemented** |
| One year = one IMMEDIATE transaction; autosave = the transaction; no save button; destructive ops snapshot first | `commitYear` uses `beginTransactionNonExclusive()` (close to deferred, not IMMEDIATE) — minor fidelity gap; autosave-as-transaction ✓; destructive ops snapshot (`snapshotToAutosave`) ✓ — **but import/delete call sites verify snapshot success before proceeding ✓ (good)** | **Partial (begin-mode)** → G-031 |
| Determinism inputs stored (salt, life_index, fired_events, yarn_log choice history); replay tuple; content-version mismatch blocks open | ✓ salt, lifeIndex, choice history via year_log; mismatch screen blocks ✓ | **Implemented** |
| Three version counters (schema/content/app); content must match exactly | ✓; `app_version` stored but never read — fine | **Implemented** |
| Forward-only migrations; numbered SQL file + checksum; test creates vN−1 fixture → migrates → asserts 20 invariants; `migrations` row last | `onUpgrade` throws (forward-only ✓ honest) but **no migration file framework, no fixtures, no 20 invariants — nothing has ever been migrated** | **Missing** → G-030 |
| Corruption: integrity fail → auto-restore + plain message; both corrupt → keep `save.corrupt.<ts>`; disk full → rollback; migration throws → read-only legacy eulogy export | Integrity checks exist on import ✓; rollback on disk-full ✓ (transaction); **auto-restore on open is not wired**; no legacy read-only eulogy mode | **Partial** → G-029 |
| Pack removal: suppress events, keep flags, notice in S2; never delete history | Missing-pack load path = hard crash today | **Missing** → G-049 |
| Export single `.ananas` (SQLite + manifest + replay tuple); works offline | ✓ ZIP + manifest, bounded entries, validated before swap, pre-import snapshot, structured `ImportFailed` — genuinely strong | **Implemented (best-in-repo code)** |
| year_log retention (~70 rows/life) | Unbounded in DB (100 in-memory cap only) | **Missing** → G-032 |

### 2.22 T03 — The simulation engine

| Requirement | Reality | Status |
|---|---|---|
| Ten ordered stages with published budgets (~93 ms); engine returns keys+ints, never strings | Stage order loosely followed; **no instrumentation, no budgets, no `tick_ms` anywhere** (`tick_ms_bucket` hardcoded 0 in telemetry) | **Partial** → G-013, Phase 1 |
| RNG: SplitMix64 over (salt, life, year, domain, event); **every draw names a stream; unstreamed draw doesn't compile**; integer-only maths | Phase 0 rewrote the generator to a SplitMix64-family core (FNV-1a string hashing + SplitMix64 mixing), kept named streams and integer-only maths, and pinned a reference vector; type-level enforcement of unstreamed draws is still open | **Core algorithm fixed; type system remains open** → G-011 residual, Phase 1/8 |
| Bucketed index by age×sex×calendar; alias or cumulative pick; priority pass (school, Konkur, draft, marriage eligibility, NPC-death reaction, retirement); ≤1 priority; ambient pass ≤2 from separate stream | Age bucket ✓; sex/calendar ✗; priority: max-priority event wins ✓ (gate-ish) but no ordered gate list; ambient ≤1 (PDF wants up to 2 — OQ-T03-02); no pack multiplier; no age curve | **Partial** → G-006, G-012 |
| NPC lazy catch-up capped at 5 iterations | Absent (non-closest NPCs never update — a silent inconsistency: their health would freeze forever) | **Missing** → G-027 |
| Economy tick: income×modifiers; expenses; cash×(1−inflation) integer | Cash decay ✓; expense subtraction ✗; modifiers ✗ | **Missing** → G-018 |
| Death: fixed-point hazard; death decided by one roll on `death` stream; engine decides class; eulogy text authored | ✓ exactly this | **Implemented** |
| Silent year: generic-year pool ~40 events; <2% rate; logged | Fallback `core.quiet.year` ✓ (1 event, not ~40); rate never measured; content_gap logger absent | **Partial** → G-013, G-007/Phase 5 |
| Output: `YearResult` keys+ints | ✓ | **Implemented** |

### 2.23 T04 — Content pipeline and authoring tooling

| Requirement | Reality | Status |
|---|---|---|
| One YAML per event; strings keyed separately; per-key char counting | **Single `events.json` + `strings-fa.json`** — documented deviation; per-key counting ✓ | **Deviation (accepted) — §6**; or Phase 5 decision point (G-070) |
| 13 linter rules (body/choice/trace/preview limits; emoji; Persian digits; ZWNJ; Latin-token position; dash/ellipsis style; maturity tags; family-mode parity; banned vocabulary; causal factors 2–3 & band-reachable; centi-WA integers; key resolution; classifier sanity) | Implemented: budgets ✓, emoji ✓, digits ✓, choices/factors/maturity-vocab ✓, key resolution ✓, integer effects ✓, family-mode suppressibility ✓. **Missing: ZWNJ, banned vocab, Latin position, dash/ellipsis, classifier sanity, causal band-reachability** | **Partial (~6 of 13)** → Phase 5 linter v2 |
| Compiler to byte-identical binary pack with age/sex/calendar index; strings in pack, not resources | None; content parsed by `org.json` at startup (works at 62 events; **O(n) parse per event at 820+ events; no dedup; no index**); strings are assets, not resources ✓ (by accident of implementation, matching T04-C) | **Missing** → G-070 |
| Reachability solver (bounded state search; unreachable = build failure) | Absent | **Missing** → G-064 |
| Duplicate detection: trigram Jaccard; 0.82 warn / 0.92 error unless whitelisted | Absent | **Missing** → G-064 |
| Dead-weight report; silent-year report <2% | Absent | **Missing** → G-064 |
| Headless `ananas simulate` / `ananas play --seed N` on JVM | Absent (engine is JVM-clean → feasible in Phase 5) | **Missing** → Phase 5 |
| CI green = lint + compiler determinism double-run + reachability + similarity + 1,000-life golden + D10 balance report | Current CI = the 2 python gates, JVM tests and FOSS debug assemble; it is not the expanded Phase 8 gate set | **Partial; expanded gates missing** → Phase 8 |

### 2.24 T05 — Performance spikes

Nothing measured. Five spikes defined (S1 UI framework; S2 cold start; S3 tick p99 ≤100 ms REF-LOW-1 / ≤250 ms REF-LOW-3; S4 size ≤25 MB / footprint ≤60 MB; S5 memory ≤150 MB PSS, no >5 MB growth/30 min, no thermal throttle). **Missing entirely; blocked on physical devices (external).** → G-066

### 2.25 T06 — Dormant online seams

| Requirement | Reality | Status |
|---|---|---|
| Five ports in `:platform`: Identity / Sync / Leaderboard / RemoteConfig / Telemetry — no-op in v1, injected via locator | **Three** exist (`AdsPort`, `BillingPort`, `TelemetryPort`) folded into `:app/OfflinePorts.kt`; **IdentityPort and SyncPort missing; no allocator/locator** | **Partial** → G-086 |
| No HTTP client outside `:platform-net`; `:platform-net` not a dependency of release; lint-enforced | No `:platform-net` module; **no such lint/check** | **Missing** → G-086 |
| No `INTERNET` in release manifest; testable assertion; app works in airplane mode | ✓ manifest has no INTERNET today; **no CI assertion guards regressions** | **Partial** → G-086 |
| Released game playable with all SDKs removed (FOSS variant) | FOSS = literally everything removed ✓ trivially true | **Implemented** |
| Sync design (whole-save blobs, device authority, LWW, conflict.<ts>); leaderboard replay validation | Design-only, not built — correct for v1; not recorded in repo docs | **Missing (docs)** → Phase 2 |
| Identity: install UUID in save_meta; never transmitted; separable from save forever | Not present; telemetry is a no-op black hole | **Partial** → G-086 |

### 2.26 T07 — Telemetry, privacy-first

| Requirement | Reality | Status |
|---|---|---|
| Local SQLite event table; closed typed schema; whitelisted props only; salted-SHA256 truncated install_id_hash; nothing leaves without opt-in; opt-in asked at session **two**; 200 KB/day batched gzip upload, ≤3 retries then drop | `record()` discards; **no local table; no hash; no opt-in; no upload path (correctly — v1 ships none)** | **Missing** → Phase 6 |
| Nine events: app_open, life_created, year_advanced, session_end, life_ended, purchase, ad_shown, error, content_gap | `allowed` set names six (app_open, life_created, year_advanced, session_end, life_ended, content_gap) — missing purchase/ad_shown/error; **none of the six is ever persisted** | **Missing** → G-062 |
| On-device D1/D7/D28 from local history; hidden developer screen; cohorts ≥50 rule if upload ever exists | Absent | **Missing** → Phase 6 |
| One-tap «delete all local data» in Persian, no dark patterns; settings shows what is stored, what would be sent | Delete-all-data ✓ exists (save + autosave + ledger); wording/settings copy minimal; no "what is stored" section | **Partial** → G-052 |
| No third-party analytics SDK; no advertising ID | ✓ | **Implemented** |
| Iran-specific obligations [NOT-FOUND] → conservative defaults + legal read before upload | Conservative ✓; no upload exists ✓; legal read still required before any opt-in ships → OQ-T07-01 → G-071 | **Process** |

### 2.27 T08 — Persian text engine

| Requirement | Reality | Status |
|---|---|---|
| `Fa` API: digits, money, wa, age, countWords, jDate, isolate, measure — pure, unit-tested, engine never calls it | ✓ all present; FaTest covers digits/wa/measure/numberToWords basics; engine doesn't call Fa ✓ | **Implemented (partial tests)** → G-062 |
| Jalali conversion (33-year arithmetic, Borkowski) or table; no locale libs | **Absent** — internal dates are Jalali-shaped integers; no Gregorian conversion exists (nothing needs it at annual granularity; needed for export timestamps/manifest) | **Missing** → G-035 |
| numberToWords with «و» connector, special forms (نهصد/سیصد/یکصد); round-trip tests 0–10,000 + millions; no output may contain a digit | Implementation exists (incl. special hundreds); **no round-trip tests** | **Partial** → G-037 |
| countWords classifier table: نفر/تا بچه/سال/تومان/عدد | ✓ four units + ITEMS | **Implemented** |
| Classifiers sanity warning in linter (number never directly followed by bare noun) | Absent | **Missing** → Phase 5 |
| Bidi: Latin tokens wrapped FSI…PDI at render; numbers never at line edges; punctuation never hand-mirrored | `isolate()` ✓; **no call sites audited**; no API 24/30/35 render test | **Partial** → G-041 |
| ZWNJ utilities: normalize() full; zwnjCheck() rule engine (می، ها، هم، هیچ، همین/همان، این/آن، چه) used by linter | `normalize` partial; zwnjCheck absent | **Missing** → G-036 |
| Money: verified row → Toman + WA hint; else WA only; magnitudes abbreviated (هزار/میلیون/میلیارد/هزار میلیارد); never «تریلیون» | WA-only ✓; magnitudes only to thousands grouping, not word-abbreviated for millions («۳٫۶ میلیون تومان» style unsupported); no تریلیون ✓ | **Partial** → G-039 (abbreviate in Phase 3) |

### 2.28 T09 — Release: stores, assets, ads, billing

All of it is open: no Poolakey/Myket IAB behind a `BillingPort`; no Tapsell/Adivery behind `AdsPort` (one SDK per artifact; FOSS proves decoupling); SKUs (adremoval 99,000 / ledger_skin 79,000 / pack_migration 199,000 post-launch) unimplemented; restore-purchase (trust-critical, S01 cites BitLife complaints) unimplemented; store listings (Persian, no emoji, no unprovable superlatives, ESRA 15+ pictograms, 5 screenshots captured at 360 dp) absent; Bazaar-first/Myket-second order; no direct APK; Play for diaspora later; staged rollout 10→50→100 over 10 days; R8 mapping archived per release; versionCode monotonic; unsigned release default (honest); INTERNET-permission question for SDKs must be resolved and T06's claim amended honestly (V04-C3). **Missing entirely → G-053…G-060, Phase 7.** ESRA filing and store accounts are **Process, week 1** → G-057, G-071/G-072.

### 2.29 T10 — QA and test plan

~18 test methods vs pyramid target ~400 unit; determinism 200 golden seeds (JVM + device) — absent; 60 integration tests — absent (Room-less manual DB layer untestable off-device without Robolectric; instrumented tests absent); 25 on-device tests — absent; 12 manual charters — absent; device matrix (REF-LOW-3 API 24/30, REF-LOW-1 API 13/14, REF-MID-1, API-24 emulator, 800 dp tablet) — absent; failure injection suite — absent; release gates 1–8 — unmet (nothing on this list is close). **Missing → G-061, G-062, G-067, G-068, Phase 8.**

### 2.30 C01 — Content production plan

Process pieces with binding effects on the repo: 2 writers + 1 reviewer-editor + 1 part-time researcher (one writer cannot hit launch scope); 6 events/day/writer; reviewer 25/day, never also a writer; milestones M1 (wk 4, 60 events, 0–18) → M2 (wk 10, 250, 0–45 + Konkur/draft) → M3 (wk 20, 700+120) → M4 (wk 24 proofread+glossary lock+family-mode parity) → M5 (wk 26 submission); name table & glossary are **prerequisites**; slippage absorbed by cutting bands from the fixed cut order (80+ → 0–5 → ambient-in-50–64), never 18–34. **Process/External → G-071…G-074; the repo's content scale (G-001..G-005) is the direct casualty.**

### 2.31 C02 — Content volume, pack calendar, launch scope

700 primary + 120 ambient; distribution: 0–5: 20 · 6–11: 50 · 12–17: 78 · 18–24: 119 · 25–34: 154 · 35–49: 126 · 50–64: 84 · 65–79: 49 · 80+: 20; 18–34 = 39% of content. Launch = e5 only; one complete era, locked «دهه‌های دیگر» entry; post-launch packs need scope amendment (e4 needs OQ-R02-01 CPI research; e1–e3 too; migration arc ~60 events new scope; family-mode expansion ~40). Text ≈378k chars ≈1.7 MB compiled — inside the 2–4 MB pack budget. **Repo: 62 events at 7.6% of target, distribution skewed to ages 0–19, ambient 10 with no calendar tags, no silent-year report. → G-001…G-008, Phase 5.**

### 2.32 V01–V05 — Verification records

V03's five corrections (D08 first-session floor vs D01 median; Konkur denominator separation; era labels neutralised; money to one decimal of WA; trace register exception) and V04's six (Compose decision scope; first-frame vs fully-drawn; INTERNET conflict resolved by weakening the claim; rewarded reward = reroll never money; binary pack only; opt-in = transient sheet session two) are **accepted and carried into this plan**; V05's readiness verdict = **RED until the four blockers close**: OQ-S04-01 (store content policies), OQ-S04-03 (post-licence scope), OQ-R05-01 (life tables), OQ-C01-01 (second writer). V05's unresolved tension (2 GB target vs 3 GB ﬂoor device, no Iranian RAM distribution found) must appear in the store listing and S01's PARAM-S01-013 when measured.

### 2.33 Appendix — Suite plan and project memory

Standing protocol R-1…R-14 (checklist → search log → facts register with confidence labels → triangulation → FACT vs DESIGN split → adversarial re-check → handoff block) applies to any research artifacts this project emits. Six carried constraints L1–L6 + R-6 (no invented numbers) are enforced in this repo's docs by convention; the plan keeps that discipline (e.g., balance numbers stay ESTIMATE-labelled until OQ-R05-01 closes).

---

## 3. Cross-cutting defects found in the audit (numbered for the phases)

| ID | Defect | Fix / destination |
|---|---|---|
| G-001 | **Content volume: 62 events vs 820 launch scope (7.6%)** | Phase 5 |
| G-002 | Strings ≈301 vs ≈6,000+ needed (≈8–9 keys per primary event + chrome + causes) | Phase 5 |
| G-003 | Name table 72/1,100 entries (C01-D) | Phase 5 (with redistribution-licence check, OQ-C01-03) |
| G-004 | No glossary file; ten writers would produce ten texts | Phase 5 (start with the S03/D09 seed list; reviewer owns it) |
| G-005 | Event distribution skewed to ages 0–19; ≈12 primary events cover ages 30–90; C02 split unmet; singleness path (R04-B4) broken | Phase 5 |
| G-006 | Ambient events carry no `calendar_tag`; engine ignores calendar entirely; no Mehr/Nowruz/Yalda gating; ambient weight firing not calendar-aware; max 1 ambient (PDF: ≤2) | Phase 1 (mechanics) + Phase 5 (content) |
| G-007 | The five `middle_exam` strings are not orphans: live `edu.middle.exam` uses them. Phase 0 restored them after a false-positive delete; audit note corrected | **Fixed (false positive)** → Phase 0 |
| G-008 | No Persian proofread by a second native writer (T10-H/C01-F) | Phase 8 |
| G-009 | **Fixed in Phase 0**: authored permille are 80/250/130/540 = 46.0% admission; `tools/lint_content.py` enforces 430–490 permille, and a 1,000-salt engine test reads the shipped pack | **Fixed** → Phase 0 |
| G-010 | No per-event `cooldown_years`; no `once_per_life` flag; engine hardcodes 5-year cooldown | Phase 1 |
| G-011 | Weight formula and factor typing remain open; the SplitMix64 contract mismatch was **fixed in Phase 0** (FNV-1a string hashing + SplitMix64 mixing is in the engine and reference-tested). Compile-time enforcement of named streams remains open | Phase 1 (formula + types); SplitMix64-compatible rewrite completed in Phase 0 |
| G-012 | Selection bucketed by age only (no sex/calendar buckets); no compiled pack index; priority gate list not ordered per T03-C; ambient ≤1 | Phase 1 |
| G-013 | `core.quiet.year` single fallback (PDF: ~40 generic-year pool); silent-year rate never measured (<2% CI gate absent) | Phase 1 + Phase 5 |
| G-014 | No stat decay curves (health −0.5/yr after 30, −1.5/yr after 50; education −2/yr idle; mood drift-to-50; intelligence/education soft caps) and no +12/year growth cap, no ≤3 stats per choice | Phase 1 |
| G-015 | Traits are inert: no ±8–12% event-weight or slope modifiers, no ±20% product cap, no «خوش‌شانس» +5% favourite-roll term, no inverse pairs (شجاع/محتاط) | Phase 1 |
| G-016 | Gates: marriage offer-rate mechanic absent (peak 22–30w/25–33m); draft auto-trigger + 14–24 month block absent (serving exists only as a manual counter); job availability doesn't use unemployment/city/education/reputation | Phase 1 |
| G-017 | R04 mechanics absent: three-term marriage negotiation (dower/housing/co-residence), dower as divorce settlement, divorce hazard peaking years 3–12 with stress/addiction/incompatibility modifiers, fertility & 4–4.5 year gap, children as persistent NPCs, late remarriage, brother/sister NPCs, inheritance of estate 0–20% | Phase 1 (mechanics+effects) + Phase 5 (events) |
| G-018 | Economy subtracts **zero expenses**: no food 0.36 WA/person, rent ratchet inert (`rentPressure` write-only), no Mehr school spike, no debt service on informal loans, no ceremony costs; income is one flat 1.8 WA/yr employed-only with no track/era/city/education/health multipliers; money stored in 32-bit `Int` not 64-bit | Phase 1 |
| G-019 | Era system absent: no e1–e4 ESTIMATE presets, no year_between conditions, no era tone key, no Toman suppression flag, era = hardcoded `e5` | Phase 1 |
| G-020 | Asset hedges unmodelled (gold/currency/property qualities exist but nothing reads/writes them); no shopping/convert behaviour mechanic (30–50% inflation "behaviour" of D05-E) | Phase 1 |
| G-021 | Youth unemployment 20.3% (R02) and era unemployment dial never wired into job events | Phase 1 |
| G-022 | Death-hazard table is ESTIMATE-derived; no life-table cross-check (OQ-R05-01, 2-day researcher task) | Phase 8 (research) |
| G-023 | Shahrivar ×1.4 traffic seasonality unmodelled (no months exist) | Phase 1 decision: keep annual clock; apply Shahrivar multiplier to nothing; document deviation **or** introduce a month component (not recommended for an 90-second turn) |
| G-024 | Luck fractions explicit only for Konkur (10% via `cause.luck`); job 20% / chemistry 30% / death 100% implicit | Phase 1 (document as authored-factor design; no new mechanics) |
| G-025 | Save-scum guard unverified: gate rolls must happen at year-end and persist atomically | Phase 2 (injection test in Phase 8) |
| G-026 | Money-printing loop guard absent at mechanic level (no "inﬁnite" event values today — safe — but unenforced) | Phase 1 (lint rule: single-year income effects ≤ 6 WA) |
| G-027 | NPC census is 2 parents; no siblings/spouse/children/friends/colleagues; no in-law modifiers (PDF allows modifiers only); lazy catch-up (5-iteration cap) for non-closest NPCs absent; authored recall prose per valence×family absent (two fixed keys only) | Phase 1 (mechanics) + Phase 5 (authored recall set + family events) |
| G-028 | Family ledger incomplete: estate 0–20% inheritance at new-life start absent; ancestor-ghost events absent (1–3 per later life); starting trait not ancestor-informed; achievements never written (~60, kinds milestone/rare/ironic/generational); 5-life arc view absent; `achievements` table is write-only-schema | Phase 1 (estate+inheritance) + Phase 5 (ghost/achievement wiring content) + Phase 6 (achievement engine + UI) |
| G-029 | Corruption path not automatic: integrity failure must restore autosave with a plain message; today it lands on reset/export screens only | Phase 2 |
| G-030 | Migration framework absent: no numbered SQL files, no checksums protocol beyond a hardcoded insert, no v(N−1)→vN fixture tests, no 20 invariants, nothing has ever migrated | Phase 2 |
| G-031 | `commitYear` uses `beginTransactionNonExclusive()`; spec says `BEGIN IMMEDIATE` | Phase 2 (one-line change + comment; verify WAL semantics on device) |
| G-032 | `year_log` grows unbounded in SQLite (in-memory cap 100 rows only) | Phase 2 (retention policy: keep per-life rows; they are replay data — keep ALL years actually; PDF's concern is export size; document) |
| G-033 | Backup/restore device-side path (SAF URIs, real files) never instrumented | Phase 8 (instrumented test) |
| G-034 | pack_set written as `core,teen,family` while only `core` assets ship — misleading ledger row | Phase 2/0 (one-line fix) |
| G-035 | Jalali↔Gregorian conversion (Borkowski 33-year) absent; needed for export filenames/manifest timestamps; no tests | Phase 3 |
| G-036 | `zwnjCheck` rule engine absent; linter enforces nothing for ZWNJ/می/ها/هم/هیچ/همین/این/آن/چه; `normalize()` partial | Phase 3 |
| G-037 | `numberToWords` has no 0–10,000 round-trip tests; millions/میلیارد path untested; «نهصد/سیصد/یکصد» special forms untested | Phase 3 |
| G-038 | Classifier sanity lint (number never directly before bare noun) absent; `CountUnit` fine | Phase 5 (linter v2) |
| G-039 | `Fa.money()` shows `واحد` only; e5 verified anchor row (10,399,000 Toman, 1404; ~629 WA/60 m²) should be added tagged VERIFIED-SECONDARY for e5 only; big-number word abbreviation («۳٫۶ میلیون تومان») unsupported | Phase 3 |
| G-040 | Two grapheme implementations (Kotlin BreakIterator vs Python regex) disagree on edge clusters | Phase 3/5 (make python linter shell out to a golden fixture list shared with FaTest; or accept + document) |
| G-041 | `Fa.isolate()` never audited at render call sites; Latin tokens (store names, codes) would leak bidi flips; API 24/30/35 bidi render test absent | Phase 6 |
| G-042 | TalkBack consequence band («گزینه: ادامه تحصیل. پیامد: متوسط») not spoken on choice buttons | Phase 6 |
| G-043 | No 1.3×/1.15×/1.0 text-scaling sweep; clipping risk in fixed-height rows (e.g., `messаge` rows, creation options) | Phase 6 |
| G-044 | No measured contrast audit (body ≥4.5:1) for light/dark palettes | Phase 6 |
| G-045 | No directional icon set (nothing to mirror — policy needed); scrollbar edge; no RTL snapshot sweep on API 24/30/35 | Phase 6 |
| G-046 | Delta chips: sign chars «+»/«−» are ASCII/U+2212 — fine, but WA amounts should read «۱٫۲ واحد» (currently bare number + label); legibility of 15 sp bold vs 16 sp body; no sign+word problem (labels are words ✓) | Phase 6 (polish) |
| G-047 | **No age gate at first launch (S04-B3); no ESRA 15+ declaration; no «دهه‌های دیگر» locked forthcoming entry; no birth-year confirm storing nothing** | Phase 4 |
| G-048 | 60-second-to-first-choice script absent; intro causality ladder (1→2→3 factors incl. honest «شانس») unaudited at ages 5/7/12 | Phase 4 |
| G-049 | Failure paths crash instead of degrading: storage-full write; content-pack load failure; ads-SDK absent (hidden button required); missing pack → suppress events + S2 notice (never delete history) | Phase 1 (load-path resilience) + Phase 6 (UX) |
| G-050 | No achievements engine/UI/toast; ledger ghosts invisible; eulogy lacks «who survived» and three headline events | Phase 6 (+ Phase 5 content) |
| G-051 | Eulogy copy unreviewed against D09 (warm, restrained) and R05-B6 (age, cause, 3 headline events, survivors) | Phase 5/6 |
| G-052 | Settings: no «what is stored / what would be sent» section (T07-G); delete-all-data exists ✓ but not plainly explained in Persian | Phase 6 |
| G-053 | Bazaar artifact: no Poolakey wiring, no billing module behind `BillingPort`; Myket: no Myket IAB; FOSS: keep SDK-free ✓ | Phase 7 |
| G-054 | No placements: interstitial only between lives (≤1 per 2 lives); rewarded button on death screen + reroll, capped 1/life; **reroll reward only, never money (V04-C4)** | Phase 7 |
| G-055 | SKUs unregistered: `adremoval` 99,000; `ledger_skin` «دفتر خاطرات» 79,000; `pack_migration` 199,000 (post-launch); restore purchase = trust-critical (S01 BitLife complaints) — must work offline-if-possible | Phase 7 |
| G-056 | No store listings: Persian copy (~600 chars, no emoji, no superlatives, no online promises), 5 screenshots captured at 360 dp on a LOW-class device, ESRA 15+ pictograms, Bazaar then Myket | Phase 7/8 |
| G-057 | Release-scope freeze not documented: v1 = full licensed scope; post-launch packs need formal amendment; **nobody has filed anything with ESRA yet** | Phase 7 (week-1 producer track) |
| G-058 | Release signing: env-gated ✓ unsigned-by-default; key custody, R8 mapping archive per release, versionCode monotonicity, staged rollout 10→50→100/10 days — none recorded | Phase 7 |
| G-059 | Size unverified: ≤25 MB universal APK, ≤60 MB footprint, no asset >2 MB; fonts not subsetted (likely 3–4 MB savings available) | Phase 7 (T05-S4) |
| G-060 | INTERNET permission: SDKs may force it; if so, amend T06 claim honestly in README/listing («no network use by the game itself; permission exists solely for ads/billing SDKs; play identical with it revoked») | Phase 7 |
| G-061 | No golden-master suite: 200 seeds, SHA-256 of concatenated YearResult payloads, run JVM + on-device per release | Phase 8 |
| G-062 | ~18 test methods vs ~400 target; missing purchase/ad_shown/error telemetry events; missing first_choice_made/session_end/app_open emissions | Phase 6 (add instrumentation) + Phase 8 (test count via new modules in Phases 1–3) |
| G-063 | **Fixed in Phase 0**: CI run `48026968303` green for `389ae33`; FOSS debug APK artifact produced. Release build, physical devices and stores remain unverified | Phase 0 evidence; later verification → Phases 7–8 |
| G-064 | Reachability solver; trigram-Jaccard similarity (0.82 warn / 0.92 error); silent-year <2% report; dead-weight report | Phase 5 |
| G-065 | 10,000-life balance report in CI: median death age 68–74; Konkur 43–49%; married-by-35 ≈60–70%; median education 12–14; fail on >2-point drift from R01–R03 aggregates | Phases 1/5/8 |
| G-066 | Five T05 spikes unrun; REF-LOW-3 class, REF-LOW-1 class, REF-MID-1; 70%-full storage condition; reports committed to `perf/` | Phase 8 (needs physical devices — external) |
| G-067 | Failure-injection suite (kill mid-tick → previous-year save; corrupt header → autosave; missing pack → suppress+notice; billing throws → no phantom entitlement; ad hangs → year unaffected; clock change → no effect; locale→en-US → Persian unchanged) | Phase 8 |
| G-068 | 12 manual charters unrun (mandatory: #1 first session, #7 family mode, #10 storage failure, #11 SDK-free; #2 full life; #3 Konkur fairness; #4 draft; #5 marriage/divorce; #6 poverty; #8 ancestry; #9 ads/purchase; #12 non-gamer) | Phase 8 |
| G-069 | A11y/RTL/text-scale/TalkBack sweeps formalized as a checklist executed per release | Phase 6/8 |
| G-070 | Compiler decision unmade: full YAML+binary (T04) vs documented JSON deviation (current) | **Decision point — Phase 5.** Recommended: accept JSON deviation formally in `docs/IMPLEMENTATION_MAP.md` + build the headless tools + deterministic hash gate; do **not** fork the content format mid-production |
| G-071 | Week-1 external tracks absent: OQ-S04-01 (Bazaar/Myket written content policies), OQ-S04-03 (licence scope amendment path), OQ-T07-01 (legal read before opt-in upload), OQ-T09-02 (ESRA turnaround/cost) | Process — Phase 0 week-1 parallel tracks |
| G-072 | Licence-scope composition undocumented: exactly which content ships in v1 (e5 only) and the amendment procedure for e4/migration/family-expansion packs | Phase 7 (docs) |
| G-073 | OQ-R05-01 life tables (2 researcher-days) — blocks honest death-table calibration | Process — Phase 8 gate for launch |
| G-074 | OQ-C01-01 second Persian writer — content is the critical path; one writer ≈ 6 weeks late by M3 | Process — Phase 0 week-1 hiring track |
| G-075 | OQ-R02-01 CPI/wage series 1350–1405 (3–5 researcher-days) — unlocks e1–e4 era packs | Phase 9 (post-launch) |
| G-076 | ESRA submission package + pictogram set + 7-working-day post-release rating path (S04-A2); listing copy audit vs S04 list (no politics, no real brands, no superlatives, 15+ shown) | Phase 7/8 |
| G-077 | Release gate 7 unmet: second native Persian writer proofread per release | Phase 8 |
| G-078 | Crash-free sessions ≥99.5% over a 500-install internal test; ≤3 S2 bugs with workarounds; zero S1 | Phase 8/9 |
| G-079 | `distributionSha256Sum` unpinned; `gradle/verification-metadata.xml` absent; Gradle dist unverifiable from this sandbox (only allowlisted hosts reachable; services.gradle.org unreachable) | Phase 0 (document; pin when a verified hash is supplied) |
| G-080 | **Fixed in Phase 0**: the synthetic fixture is labelled as such, the authored pack now carries 46.0% admission, and a 1,000-salt test reads the shipped `edu.konkur.result` permille | Phase 0 |
| G-081 | **Fixed in Phase 0**: the content/data/engine/docs work is committed and pushed in user-authorized phase commits | Phase 0 |
| G-082 | Phase 0 fixed #14 (shared flavor declaration) and added distributional Konkur coverage; #22 remains assigned to Phase 2; #25 remains a Phase 8 sweep | Phase 0 partial → Phase 2 / Phase 8 |
| G-083 | `.ananas` import device path untested with SAF; `ImportFailed` surfaced? (UI toast exists — verify) | Phase 8 |
| G-084 | Cash-decay tuned flat (35%) instead of era-dialled 30–50% (R02-E, D05-E) | Phase 1 |
| G-085 | No ESRA 15+/birth-year confirm at first launch (see G-047); creation Screen rendered before any consent/age question | Phase 4 |
| G-086 | T06: missing IdentityPort/SyncPort; no `:platform-net`; no lint forbidding HTTP outside it; no manifest INTERNET assertion in CI; install-UUID absent; telemetry port is a black hole | Phase 2 (ports+UUID) + Phase 6 (store) + Phase 7 (INTERNET audit) |
| G-087 | Birth year hardcoded 1405; era start not selectable; matches C02 launch cope (e5 only) but the locked «دهه‌های دیگر» forthcoming entry is absent | Phase 4 |
| G-088 | Release build never produced (`assembleRelease` unrun; R8 rules untested with org.json/model classes) | Phase 7 |
| G-089 | No `perf/` directory; no committed measurement reports of any kind | Phase 8 |
| G-090 | Name/surname picks use `SecureRandom()` outside the deterministic RNG contract; should derive from the life's salt stream (D06 `name_seed`) | Phase 1 |

---

## 4. The multiple-phase implementation plan

### How the phases are ordered

The PDF's own dependency graph, honoured deliberately:

- **Engineering can start today** (V05: "Ready to build now: T02/T03/T08 …"). So Phases 0–3 are code-first and parallelisable.
- **Content is the critical path** (V05: "Blocked on hiring: the second writer"). Phase 5 is staffed from week 1 alongside code, not after it.
- **Legal/policy is week-1 work, not week-24** (V05). The week-1 process tracks (§4.0) run in parallel with Phase 0.
- **Nothing ships before the four V05 blockers close** — the plan flips the readiness verdict only at the end of Phase 8.
- **Cut order is fixed** (C02-G): if Phase 5 slips, cut 80+ (20 events) → 0–5 compression (20) → 50–64 ambience — never 18–34, never era scope, never review quality.
- **Exactly one engine exists** (V04-§5.1): every tool, linter and CI gate calls `:core:engine`; no Python reimplementation ever.
- **No number is rounded into compliance** (T05-D): failed measurements stay recorded as failed.

Effort figures assume the suite's own team model (2 writers + reviewer-editor + part-time researcher + 1–2 engineers). They are planning figures, not commitments; C01's milestone calendar in §5 is the binding one.

### 4.0 — Phase 0 · Truth baseline, honesty fixes, green CI (week 1) · gap IDs G-060? no — G-007, G-009, G-063, G-071, G-074, G-079, G-080, G-081, G-082, G-034, G-023 (decision)

**Goal:** the repository tells the truth about itself: it compiles, CI passes, the Konkur is 46%, docs match reality.

Tasks:
1. Apply the known Konkur calibration fix in `events.json`: tier-2 permille 170→**250**, no-admission 620→**540** (arrival 46.0%); add a **content-level** CI test asserting the authored `edu.konkur.result` branch sum and an admission share ∈ [43%, 49%] across ≥1,000 seeded salts (the existing 239/500 test exercised only a synthetic fixture — keep it, fix the IMPLEMENTATION_MAP claim to say so).
2. Fix `middle_exam` orphans (G-007); drop or wire them. Fix `pack_set` written as `core,teen,family` while only `core` ships (G-034).
3. Decide the RNG-contract question (G-011): rewrite `DeterministicRng` to a SplitMix64-equivalent (recommended, ~30 lines) so the T03 contract and the 200-golden-seed guarantee are real, or amend the PDF claims in writing. Either way, `INTERNAL: NAMEDSTREAMS` stays compile-time-enforced by constructor discipline + a unit test that reflection finds no `kotlin.random.Random` usage in `core:engine`.
4. Run the CI workflow; capture the first green build; archive the APK artifact; fix whatever the compiler finds (the codebase has never been compiled — expect a long error list). Pin `distributionSha256Sum` only when a verified hash is obtainable outside this sandbox (services.gradle.org is unreachable from here; leave unpinned with the note, do not fake it — G-079).
5. Commit the working tree (24 changed files + `names-fa.json`) — user decides commit granularity; recommended: 3 commits (content+model, engine+data, docs+CI).
6. IMPLEMENTATION_MAP corrections (G-080): Konkur claim reworded; the ≈46% figure attributed to the content fix + CI gate; "has not run for this revision" removed once CI is green.
7. Week-1 **process tracks** (no code, owner = producer/user): open the licensing thread and store developer accounts (OQ-S04-01); confirm the post-licence scope path (OQ-S04-03); instruct the researcher to open OQ-R02-01 (CPI series) and OQ-R05-01 (life tables); start second-writer search (OQ-C01-01); check Tapsell/Adivery/Poolakey/Myket IAB availability for a 1405 submission (OQ-T09-02/03).
8. Cheap hygiene (G-082): deduplicate the three flavor configs (#14) unless insertion points differ; record the `writeState` full-rewrite issue (#22) in the Phase 2 scope.

**Exit gate:** CI green on `arena/c8d27ea0-gooz` with the APK artifact; Konkur content test green; numbers in README/IMPLEMENTATION_MAP/docs match the code exactly. Nothing in Phase 0 may add features.

**Phase 0 status (2026-12-07): code and CI gates are green; producer-side week-1 tracks remain owner-side.** CI run `48026968303` passed on `389ae33`. The authored Konkur gate passed together with the debug build and artifact upload. No feature work for Phase 1 has started.

**Effort:** 3–5 days engineering + the week-1 producer/researcher tracks.

### 4.1 — Phase 1 · Simulation core conformance (weeks 1–3) · gap IDs G-010, G-011, G-012, G-013, G-014, G-015, G-016, G-017, G-018, G-019, G-020, G-021, G-024, G-026, G-027 (mechanics), G-028 (estate half), G-084, G-090, G-006 (mechanics half), G-049 (load-path resilience), G-023 (decision)

**Goal:** the year tick honours D02/D05/D06/D10 contracts and R02's economy, so later content authoring lands on a calibrated machine.

Tasks (each with unit tests):
1. **Stat model (D10-A):** annual decay curves (health −0.5/yr after 30, −1.5/yr after 50, addiction multiplier; education_capital −2/yr when not studying; mood drift toward 50; soft caps intelligence 85 / education 100; health soft cap 90; energy 95; +12/year absolute cap; ≤3 stats touched per choice — enforce in `ContentRules` (author-time) **and** engine (runtime double-check)).
2. **Traits (D10-B):** event-weight modifiers (سخت‌کوش +10% education-path weights, −5% free-time mood-recovery; شجاع +15% risk weights / −10% cautious success; محتاط inverse; خوش‌شانس +5% favourable outcome rolls; کنجکاو +small discovery weight); stacking multiplies, product capped ±20%; traits gainable/losable via events (events carry `gain_trait`/`lose_trait` effect ops — extend `EffectOp`).
3. **Gates (D10-C):** Konkur stays the 4-branch table (80/250/130/540 after Phase 0); draft auto-trigger for males after education ends, +≤1 year delay, 14–24 month block (`status.serving` pre-set by events; service counter exists — make the trigger real); marriage offer-rate curve peak 22–30 (F) / 25–33 (M) × city × income × trait × compatibility(30% luck); job availability = f(youth unemployment 20.3%, education band, city tier, reputation).
4. **Marriage/divorce/fertility (R04 — the absent heart):** three-term negotiation as an authored event family with structured effects (dower term = `money.wa` liability written to `money.dower.wa`; housing term = household flag; co-residence = opinion modifiers on in-law-proxy spouse); divorce as an **economic settlement** = dower + asset split + alimony-ish drain for a fixed year count; divorce hazard peaking years 3–12 of marriage modified by money stress / family interference / addiction / incompatibility; fertility: marriage→first-child delay 4–4.5 years, 1.5 median, both parents must be alive; children are **persistent NPCs** created at birth with 20-year cost profile; spouse death → remarriage offers after 1–2 years (R04-A1: 32,196 marriages >50); siblings/parents/spouse/children census; in-laws as spouse-opinion modifiers only (D06-C); singlenes path stays fully playable.
5. **Economy (R02/D05-D):** monthly income/expense model in centi-WA: income by track (student 0–0.3 / unemployed 0 / informal 0.3–0.8 / minimum-wage 1.0–1.6 / skilled 2–6 / business 6–20) × modifiers (education, city, era unemployment, health, addiction, prison); expenses: food 0.36 WA/person (verified), rent as ratcheted share of income (37.6% YoY — the write-only `rentPressure` becomes functional), Mehr school spike (education-band-indexed), medical, ceremony costs (R04/R01), debt service (formal loan = fixed monthly claim; informal family loan = cheaper rate + social cost + relationship risk); **every income effect is a monthly rate** (D10-G"money printing" guard); negative cash becomes debt with explicit event-not-silent consequence (exists ✓ — keep, plus surfacing in UI).
6. **Cash and assets (D05-E):** era-dialled cash decay 30–50% (e5 = 35% placeholder until OQ-R02-01); gold/currency/property hedge at 0% decay (property accrued at house-price-index drift); a «convert to gold» generic decision available yearly (the signature "mechanic-is-culture" lesson); property purchase event (629 WA/60 m² Tehran anchor for e5).
7. **Era system (D05-A/B):** `WorldState` gains `e1…e5` presets; **only e5 numeric dials are VERIFIED (R02)**; e1–e4 dials ship ESTIMATE-labelled, every derived Toman figure suppressed for years without a verified row (C02/DEC-R02-02); three era channels only (year_between event gating; prices; ambient tone key); birth-year selection stays e5-only at launch (C02-E).
8. **NPC completeness (D06):** create siblings at birth, spouse via negotiation events, children at birth events; lazy catch-up for NPCs outside the closest-8 (5-iteration cap, decay-only); authored recall clause set (≥6 variants keyed valence×kind, D06-E) replacing the two fixed keys — content lands with Phase 5 but the key space is defined here; «opinon drift ±1–2 toward 0 unless memory» already ✓.
9. **Luck (D03/D10-E):** Konkur 10% luck is authored ✓; job 20% and marriage-chemistry 30% are expressed as authored-factor presence in those event families (document the mapping in the content spec, not as hidden code); death = 100% dice ✓; actions never overridden (verify: no code path may force an action — test).
10. **Stat-touch cap enforcement** in `ContentRules` and engine (see 1); **money 64-bit**: widen `money`/`debt` targets in the model to `Long`-valued effects (or document Int headroom — actual MaxInt ≈ 21.5M WA ≈ 2.4× the 629 WA flat price ×90… wait, verify headroom: 2.1e9 centi-WA = 21M WA; a 629-WA flat costs 62,900 centi-WA — Int is *ample*; **decision: keep Int, document headroom, close the "64-bit" claim by amending T02/D02 wording instead of breaking the world** — recommended; record in docs).
11. **Output/purity invariants:** engine contains zero Persian prose (test via reflection for non-ASCII in engine strings except identifiers); `YearResult` carries keys only (✓); tick timing exposed as `tick_ms` on the result for telemetry (Phase 6 consumes; Phase 0 CI prints it).
12. **SplitMix64** (from Phase 0.3): golden stream self-test — same salt+life+year+stream+event → same draw on JVM and (later) device.
13. Load-path resilience (G-049): `GameContent.load` failure (corrupt/truncated JSON or unknown enum value) must surface a controlled Persian error screen, not crash; events referencing missing enum values rejected at lint time with line numbers.

**Exit gate:** `:core:engine` unit tests green; new economy/marriage/trait tests ≥30; Konkur content test green; a scripted 80-year harness run (10k lives, JVM) prints the D10 report (median death age, Konkur admission, married-by-35, median education) — numbers recorded, not yet CI-gated (Phase 5/8 gates).

**Effort:** 2–3 weeks one engineer (or 1 engineer + engine pairing).

### 4.2 — Phase 2 · Persistence hardening and save integrity (weeks 1–3, parallel) · gap IDs G-029, G-030, G-031, G-032, G-034 (fix in P0), G-049 (UX half), G-086 (ports+UUID half), G-025, G-082 (#22), G-083 (proc. part)

**Goal:** the save can never silently lose or corrupt a life (T02), and the dormant online seams are structurally honest (T06).

Tasks:
1. **Autosave restore:** on open, `PRAGMA quick_check`; on failure restore `filesDir/autosave.db` automatically, show a plain Persian message («آخرین نسخهٔ سالم بازگردانده شد» class), log locally; both corrupt → keep `save.corrupt.<ts>` aside, offer new-life + export, never silently reset.
2. **Migration framework:** `migrations/NNNN_description.sql` + checksum table; `onUpgrade` applies numbered files in a transaction, writes `migrations` row last; ships `migration_1_to_2_test` (creates a v1 fixture from a scripted save, migrates, asserts ~20 invariants: age bounds, money sign, NPC count, fired-events count, zero orphan memory rows, world year monotonicity, ledger integrity); forward-only; failure → transaction rollback → read-only legacy eulogy export mode.
3. **`BEGIN IMMEDIATE`** for the yearly write (or document why non-exclusive WAL snapshot+write is equivalent on this schema — but simplest: match spec).
4. **year_log retention:** document that replay requires the full choice log → rows are kept for the life's duration and deleted only via delete-all-data; export size noted (~70 rows/life — commute: fine); add `PRAGMA journal_mode=WAL` assertion + `synchronous=NORMAL` verification on device.
5. **Write-path rewrite (#22):** replace delete-all/reinsert-all per year for `npcs`/`npc_memory`/`qualities` with upserts scoped to dirty rows (kills O(n²) churn, keeps one transaction).
6. **Ports (T06):** add `IdentityPort` (install UUID generated at first run, stored in `save_meta`, never leaves device) and `SyncPort` (always `Result.success(Unit)`, no upload path); a `:app` service registry wires no-op implementations; **no** `:platform-net` module exists and none may be added without a licence-amendment review.
7. **INTERNET assertion (CI + unit):** a gradle/aapt check dumps the release merged manifest and fails if any permission other than none is present; the store listing then claims exactly what the manifest proves (V04-C3).
8. **Sync design doc:** one page in `docs/SYNC_DESIGN.md` capturing T06-D (whole-save blobs, device authority, last-writer-wins, `conflict.<ts>.ananas`, leaderboard = replay validation; never enabled in v1).
9. **Import/instrumented prep:** SAF round-trip instrumented test (export → delete → import → identical state hash) deferred to Phase 8 (needs device).

**Exit gate:** corruption-injection unit tests green (header corruption, FK breakage, disk-full simulation via injected open helper); migration fixture test green; manifest-assertion green; no schema change ships without a numbered migration + fixture.

**Effort:** 1 week.

### 4.3 — Phase 3 · Persian text engine completion (weeks 2–3, parallel) · gap IDs G-035, G-036, G-037, G-039, G-040, G-041 (partial), G-082 (#17 partially via distributional tests later)

**Goal:** T08's API is complete and both linters are honest about Persian.

Tasks:
1. `Fa.jalaliToGregorian` / `gregorianToJalali` (33-year arithmetic, Borkowski; fixed tests for 1403 leap, 1375/1379 boundaries, 1394…1420 table cross-checks).
2. `Fa.zwnjCheck(text)`: rule engine for می/ها/هم/هیچ/همین/همان/این/آن/چه → positions + suggested fix; wired into `lint_content.py` (new error class) and `ContentRules` (load-time); `normalize()` extended (Arabic ي/ك, Arabic-Indic digits, «می » → «می‌», double spaces, Tatweel).
3. Number-to-words round-trip tests 0–10,000 + selected millions; no output contains a digit; tens/teens/hundreds/«و» connector; isValidated for accessibility strings.
4. `Fa.money()`: e5-verified Toman row (10,399,000 تومان, 1404, VERIFIED-SECONDARY, cited R02/FACT-R02 register — carry the tag **into the code comment**); word-abbreviated magnitudes («۳٫۶ میلیون تومان» / «۴۵۰ میلیارد تومان»); `wa()` one-decimal rendering kept; Toman tooltip only for years with a verified row (e5 only).
5. Classifier table + linter warning (bare noun after number → warning); «۱٫۲ واحد» sign rendering review for delta chips (Phase 6 polish).
6. Grapheme parity (G-040): shared golden fixture (~50 tricky strings) asserted by both `FaTest` and `lint_content.py` (python side reads the fixture file); mismatch = CI failure until ICU behaviour is understood; document the known delta.
7. bidi call-site audit: every `TextView` rendering a Latin token (e.g., export filenames, «Android» store mentions) routes through `Fa.isolate()`; no hand-mirrored punctuation anywhere (search: none exist — keep it that way).

**Exit gate:** FaTest ≥60 cases green; python/Kotlin grapheme parity green on the fixture; lint rejects a deliberately bad ZWNJ fixture; Toman shows for e5 only, with the source comment in place.

**Effort:** 1 week.

### 4.4 — Phase 4 · Onboarding and the first session (week 3–4) · gap IDs G-047, G-048, G-085, G-087, G-049 (UX half)

**Goal:** D08 conformance — the first session is engineered, not hoped for.

Tasks:
1. **15+ age gate at first launch** (S04-B3): birth-year entry (stores nothing personal, defaults 15+), plain Persian ESRA declaration, «بازی برای ۱۵ سال به بالا» copy; family mode offered on the same screen (not forced); gate is skippable only via correct adult birth year — no account, no permissions (DEC-D08-01).
2. **Era link**: creation keeps e5 default; renders the locked «دهه‌های دیگر (به‌زودی)» entry as a clear forthcoming label, not a greyed promise (C02-E).
3. **Creation polish**: four taps preserved; back never loses progress ✓ (verify); no prompt before year 1 ✓ (verify: no notifications/permissions anywhere); low family band stays *most eventful, not most punishing* (audit event table weights for LOW band; add low-band-weighted events in Phase 5).
4. **Causality ladder audit/fix**: year 5 micro-choice with one-factor «چون بیرون بازی کردی»; year 7 school entry with two-factor trace; year 12 first failure with honest three-factor trace including «شانس» — verify existing authored strings satisfy the ladder; else write them (small content task, Phase 5 picks it up).
5. **First-session metric**: scripted instrumentation — time-to-first-choice hook in `onCreate→year screen`; a debug-only overlay prints it; target <60 s; `first_choice_made` telemetry event (Phase 6 sink).
6. **Opening decade QA**: ages 0/3/5/6-7 beats match D08-C text exactly; age 6/7 school entry ends with «سال بعد: کلاس دوم؛ معلم سخت‌گیر»-style preview + stage counter; stats named in Persian with one-line meaning on S2 (exists ✓ — verify wording).
7. **First-life death floor**: lifeIndex==1 → no death before 12 ✓ exists; document the neighbouring edge (NPC death still allowed before 12 — that is correct: the floor is the player's).

**Exit gate:** charter-1 dry run (cold start → year 3) passes with a human stopwatch; ESRA gate screenshot committed to `docs/`; creation flow has no hidden permission prompts; era screen matches C02-E copy.

**Effort:** 4–5 days.

### 4.5 — Phase 5 · Content production to launch scope (weeks 4–20) · gap IDs G-001…G-008, G-013 (pool), G-038, G-040 (fixture), G-064, G-065, G-070, G-074 (hiring reality), G-051 (eulogy copy), G-027/G-028 (content halves), G-006 (calendar content)

**Goal:** 700 primary + 120 ambient events per C02's derived distribution, authored to D09, verified by T04 — the launch-blocking, schedule-critical phase.

Sub-milestones (C01-C week mapping — slippage absorbed by the fixed cut order, never by skipping review):

| Sub-milestone | Weeks | Deliverable | Gate |
|---|---|---|---|
| CP-0 | wk 4 | **M1**: validate & extend the existing 62 (ages 0–18 coverage, Konkur/draft intact) → 60 events verified end-to-end | Charter 1 passes; tick p99 met on JVM harness |
| CP-1 | wk 10 | **M2**: 250 events, ages 0–45, Konkur + draft complete, marriage negotiation family authored | Charters 1–4 pass; balance report within ±3 |
| CP-2 | wk 16 | 500 events; 12–34 bands at full density | Reachability + similarity clean |
| CP-3 | wk 20 | **M3**: 700 + 120 ambient; all bands; ambient ≤120 chars | Silent-year <2% over 10,000 simulated years; similarity clean; pack ≤4 MB |
| CP-4 | wk 24 | **M4**: proofread (second native writer), glossary locked, family-mode parity sweep | Second-writer sign-off; parity = 0 untagged hard events |

Tasks:
1. **Authoring system**: one JSON event per line conventions documented in `docs/CONTENT_SPEC.md` (keys `ev.*`, `ch.*`, `cause.*`, `recall.*`; per-key ≤300/240/60/40/120 limits; 2–3 factors from the five kinds; maturity tags; calendar tags from the R01 set: nowruz, yalda, ramadan, moharram, mehr + none). **Decision G-070**: formally accept the JSON-pack deviation (recommended — engine stays single-source) OR fund the YAML+binary compiler; either way, pack hash stays the content version.
2. **Linter v2** (`lint_content.py` + `ContentRules`): add ZWNJ (G-036), banned vocabulary list (politics/brands/slang/gaming jargon/ethnic-or-religious mockery — the S04/D09 table), classifier sanity warning, Latin-token position warning, dash/ellipsis style, causal band-reachability (factor's declared band must be satisfiable by some reachable state — cheap sampling check), family-mode alternative-or-suppressible per mature event, **causal trace truthfulness** (declared factor must be non-zero-weight & in declared band on at least one passing sample — the D03-F verifier, seeded, deterministic).
3. **Reachability solver** (bounded state search over age/sex/status/flags/quality-bands): unreachable event = build failure; dead-weight report for never-selected events (needs 10,000-life run).
4. **Similarity gate**: trigram Jaccard; 0.82 warning / 0.92 error; whitelist for family-mode twins.
5. **Silent-year machinery**: harness `tools/simulate_lives.py` drives the JVM engine via a thin CLI wrapper (or a `:tools` Gradle module) to run N seeded lives headlessly; prints the D10 report; CI gate wired in Phase 8. The engine gains a `simulate --seed --age --event` mode for writers (V04/T04-F) — same JVM code, zero reimplementation.
6. **Ambient calendar (120)**: Nowruz 8, Sizdah Bedar 3, Chaharshanbe Suri 3, Yalda 5, Ramadan 10, Moharram/Safar 8, Arbaeen 4, Mehr school opening 6, birthdays, relatives' weddings, acquaintances' funerals, weather/economy moods, blackouts, inversion (real Tehran texture) — all ≤120 chars, `calendar_tag` mandatory, zero choices, tiny effects.
7. **Band distribution** (exact C02-B targets): 0–5: 20 (3%), 6–11: 50 (7%), 12–17: 78 (11%), 18–24: 119 (17%), 25–34: 154 (22%), 35–49: 126 (18%), 50–64: 84 (12%), 65–79: 49 (7%), 80+: 20 (3%); cross-band variants (sex/city/family/status) count inside the 700. 18–34 = 39% — protected.
8. **Marriage/divorce/children content** (R04): the negotiation event family, wedding/ceremony costs (WA multiples, not Toman), dowry pressure, co-residence friction, divorce settlement events (dower-as-settlement), fertility timing, child-raising milestones (ages 0–18 NPC echo), widowhood/remarriage, elderly care of parents — flagged events carry maturity tags and family-mode twins where the topic appears.
9. **NPC cast**: names-fa.json expansion to ~1,100 entries (frequency-weighted; license check OQ-C01-03 — **no famous/political names**; surname derives per lineage ✓); recall-clause set (≥6 authored variants keyed valence×relationship, e.g. «هنوز آن سال را فراموش نکرده‌ام») — wired in Phase 1/6; «canon of recurring places» (fictional school/neighbourhood/hospital/workplace) to build familiarity at zero content cost.
10. **Glossary** (`docs/GLOSSARY.md`): one spelling per recurring term (هم‌کلاسی not همکلاسی, کنکور, سربازی, جهیزیه, مهریه, اجاره, قسط, …) seeded from S03/D09; enforced in review, not lint (yet).
11. **Content freeze bookkeeping**: `docs/LICENSED_SCOPE.md` lists exactly what ships in v1 (e5-only; the licensed scope) and the amendment procedure — the legal freeze made legible.
12. Content evidence discipline: **no event may cite a number absent from the R-series registers**; placeholders use WA-only language; every numeric claim reviewed against the PDF's FACT/ESTIMATE labels.

**Exit gate:** T04/T10 content gates green; M3 numbers met or cut-order applied **with the user's written approval**; pack ≤4 MB (real bytes measured); independent Persian proofread at M4.

**Effort:** the dominant cost of the project. With 2 writers at 6 events/day each + reviewer at 25/day: **≈26 calendar weeks** (the C01 plan). Solo authoring in this sandbox: not feasible to "perfectly and completely" finish; Phases 0–4, 6–9 still land, and Phase 5 ships in reviewed slices behind the same gates.

### 4.6 — Phase 6 · UI completion, accessibility, telemetry, achievements (weeks 2–6, parallel with Phase 5) · gap IDs G-004? no, G-041…G-046, G-049, G-050, G-051, G-052, G-062, G-086 (store half), G-082 (#25)

**Goal:** D07/T07/D04-B/D04-C done: every screen accessible, privacy-honest telemetry exists, the ledger and eulogy are the emotional core, nothing collects what it shouldn't.

Tasks:
1. TalkBack: every control — especially choice buttons — speaks its label **and consequence band** («گزینه: ادامه تحصیل. پیامد: متوسط») per D07-E; sweep S1/S2/S5 reading order.
2. Text scaling 1.0/1.15/1.3 sweep on the 360 dp emulator: no clipped text, no overlap, scrolling allowed (never fixed text heights); font-scale crop is a release-blocker.
3. Contrast measured (not eyed) for body/muted/on-primary in light and night palettes ≥4.5:1; adjust palette or fail the phase.
4. RTL sweep API 24/30/35: mirrored directional icons (if any are introduced, `-ldrtl` qualifiers or runtime mirroring), right-edge scrollbars, no left-aligned Persian, no hand-mirrored punctuation, Latin tokens isolated (`Fa.isolate` at every render site).
5. Telemetry for real (T07): local SQLite table `telemetry_events(ts, install_id_hash, session_id, name, props_json)`; `install_id_hash` = salted SHA-256(install UUID) truncated — salt per-install, stored locally; **nine whitelisted events** implemented with typed props (add purchase/ad_shown/error; emit app_open, session_end, first_choice_made, content_gap on silent years); no free text possible by construction; D1/D7/D28 computed on device, shown on a hidden developer screen; opt-in **sheet at session two** (dismissible, stored in settings, default off, asks nothing before the player has played) — if never opted in, local metrics carry the whole burden (OQ-T07-02).
6. Settings «حریم خصوصی و داده‌ها» section: plain Persian explanation of what is stored, what would be sent if opted in, when (second session, aggregates only, cohort ≥50), and a one-tap **delete everything** (exists ✓ — reword per T07-G, no dark patterns, no maze).
7. Achievements (~60): define schema in `core:model` (id, kind, trigger predicate over GameState/YearResult), engine emits `achievement_unlocked` side-channel (not YearResult — no logic leakage), UI shows a one-line toast + ledger section; ~60 achievements authored across milestone/rare/ironic/generational (first job, first marriage, first child, Konkur tier-1, emigration?, 90+ years, five careers, three generations in one trade, never married at 70…); local only; **never gated behind anything purchasable**.
8. Ledger completion (D04-B): new life inherits surname + **one ancestor trait** (random from ledger's recorded inherited trait, marked «میراث از {surname}») + **0–20% of estate in WA**; 1–3 «ancestor ghost» ambient events per later life referencing the previous life (authored in Phase 5); after 5 lives, a family-arc summary (century of one surname, accumulating causes of death).
9. Eulogy polish (G-051): copy to D09 tone (warm, restrained, third person past); structure = name + number-words age + cause class + three headline events (largest |delta| sum years, authored-selected) + **who survived** (living NPCs listed by role+name); share text adds the line «آیا می‌خواهی بدانی چرا زندگی‌اش چنین شد؟» no — keep it clean: name/age/cause/survived/epilogue; single-paragraph, ≤300 chars.
10. Edge states (G-049): storage-full → refuse new life with plain message + offer ledger pruning; missing content pack → suppress its events, notice in S2, never delete history (T02-F); ads absent → rewarded button hidden (Phase 7 wires the flag; UI reads it today).
11. Family-mode sweep (#25): scripted test over the full 700+120 pack asserting zero crime/addiction/death/divorce-tagged events are reachable; CI gate.

**Exit gate:** TalkBack + 1.3× + contrast + RTL evidence committed to `docs/`; telemetry documented with schema + an export of the hidden dev screen showing computed D1/D7/D28 on a synthetic history; deleting all data verified end-to-end; achievement unlock toast demonstrated on all four kinds.

**Effort:** 3–4 weeks (parallelisable with Phase 5).

### 4.7 — Phase 7 · Release engineering and store submission (weeks 18–26) · gap IDs G-053…G-060, G-072, G-076, G-088, G-089, G-060

**Goal:** the artifact that ships is the artifact the stores review; S04's licence path executed correctly, in order.

Tasks:
1. **Flavors→real builds**: `fossRelease` (SDK-free, must stay playable end-to-end) ✓ keep; `bazaarRelease` (Poolakey behind `BillingPort`, Tapsell behind `AdsPort` — primary); `myketRelease` (Myket IAB, Tapsell **or** Adivery — one SDK per artifact, never both). Both share interfaces from `:app`; `:platform-net` does **not** exist — SDKs live in flavor source sets (`src/bazaar/…`), never in core modules.
2. **Billing (T09-D)**: SKUs `adremoval` (99,000, one-time, primary surface), `ledger_skin` (79,000, cosmetic only — never outcomes), `pack_migration` (199,000, shipped post-launch as a **declared scope item**, not an afterthought); restore purchases offline-if-possible via store query; lost purchase = the single worst trust event — restore path tested on device; no card-to-card, ever (grade-1 violation, S04-A4).
3. **Ads (T09-E)**: interstitial only on the between-lives screen, ≤1 per 2 completed lives; rewarded button on death screen, **one per life, reroll reward only — never money** (V04-C4); no ad before first full event; no ad inside a year; SDK init after first frame; SDK failure → hide rewarded button, never block play; ad-removal purchase suppresses all ad loads.
4. **Artifact checklist per flavor**: signed upload key (offline custody, never in CI secrets); minSdk 24 / target 35 / arm64+armeabi-v7a; versionCode monotonic; mapped release + R8 mapping archived; **universal APK ≤25 MB; install footprint ≤60 MB; no asset >2 MB** (fonts subsetted here if over budget — T05-S4 decides); manifest permissions per flavor audited — if SDKs force `INTERNET`, README/listing/T06 claim amended honestly (V04-C3), game never uses it.
5. **Listings** (both stores, Persian only): no emoji, no superlatives, no online promises, no real brands/persons; what it is (yearly life sim, offline, choices with visible reasons, 15+); 5 screenshots captured at 360 dp on REF-LOW-1-class hardware (year screen, a choice, a «چون» trace, family screen, eulogy); icon as vector squircle (existing); ESRA 15+ pictogram set; support email; content-rating questionnaire answers kept consistent with the submission scope.
6. **Store order (S04-A2/T09-A)**: Bazaar first → run ESRA rating in parallel (7 working days) → Myket second (same binary, other billing module) → no direct APK → Play (diaspora) only after 1406 data.
7. **Rollout**: 10% → 50% → 100% over 10 days per store; rollback = keep previous APK signing + store-side rollback plan; events behind pack versioning can hot-fix as small pack-only updates; **no unannounced live content, ever** (DEC-S04-04); kill switches are build-time/local — document that limit in `docs/RELEASE.md`.
8. **Licence package**: `LICENSED_SCOPE.md` (from Phase 5) + ESRA submission (screenshots, description, binary, questionnaire) + store listing URLs + checklist — **the producer files ESRA in week 1 (Phase 0), not at Phase 7**; Phase 7 executes the release, not the paperwork.
9. **Honest FOSS guarantee**: document, for Bazaar/Myket reviewers and the store listing, that the FOSS flavor proves the no-SDK path (playable end-to-end with ads and billing removed) — a reviewer-trust feature born from S01's complaint analysis.

**Exit gate:** `bazaarRelease` and `myketRelease` both build, install, and complete a full life on a physical device; sizes measured & ≤25/60 MB; ESRA filing acknowledged; listing passes the Persian-no-emoji check via linter applied to store copy; rollout plan one page; R8 mapping archived.

**Effort:** 2 weeks (plus store/ESRA latency outside our control — 7 working days + review queue).

### 4.8 — Phase 8 · Verification, release gates, and launch readiness (weeks 22–26) · gap IDs G-022, G-033, G-061, G-062, G-065, G-066, G-067, G-068, G-069, G-073, G-077, G-078, G-083, G-089, G-066/T05, V05 blockers

**Goal:** convert every claim in this repository into evidence a store reviewer, an ESRA clerk, or a skeptical engineer can check — or flip the readiness verdict honestly.

Tasks:
1. **CI grows gates** (T10-C): lint clean; pack compiler determinism (two runs, byte-identical hash) or documented JSON-deviation equivalent; reachability = 0 unreachable; similarity = 0 pairs >0.92 non-whitelisted; silent-year <2% across 10,000 simulated years; balance report within ±3 points of R01–R03 aggregates (Konkur 43–49%; married-by-35 ≈60–70%; median death age 68–74; median education 12–14); ZWNJ clean; every mature-tagged event has a family-mode path; every string key resolves.
2. **Golden masters**: 200 seeds × fixed 90-year life with a scripted choice policy → SHA-256 of concatenated YearResult payloads; run on JVM in CI **and** on one physical device per release (platform-dependent drift would only appear on-device — V05); hash changes require PR-level justification; the scripted policy is versioned and changing it invalidates goldens intentionally.
3. **Test pyramid to T10-A scale**: engine/model/Fa unit tests grow from ~18 to as many as the new modules bring (Phases 1–3 add ~80; the ~400 target is aspirational for the full release — record the real number, never round it up); ~60 integration tests via instrumented or Robolectric-free seams where possible; ~25 instrumented tests on-device; note honestly that plain-JVM DB testing without Robolectric requires the DB layer to depend on `androidx.sqlite` — // keep as candidate refactor if measured coverage demands it.
4. **Device matrix** (needs physical devices — external blocker): REF-LOW-3-class (API 24 + 30), REF-LOW-1-class (API 13/14 — current target), REF-MID-1 (Android 15), one tablet 800 dp (API 33, sanity), one API-24 emulator (labelled proxy only — S01/T10-D). Five T05 spikes executed with the spec'd commands; reports committed under `perf/` (S1 framework, S2 start ≤1.35 s / fullyDrawn ≤2.5 s, S3 tick p99 ≤100 ms REF-LOW-1 / ≤250 ms REF-LOW-3, S4 size ≤25 MB / ≤60 MB / no asset >2 MB, S5 PSS ≤150 MB, no >5 MB growth/30 min). **If a spike fails: the number is recorded as-is; the owning piece is amended; the budget changes only with an explicit S01/DEC-S01-02 revisit.** If REF-LOW-3 cannot be served, ship a documented device floor + store-listing note + PARAM-S01-013 update (T05-D).
5. **Failure injection** (T10-G): kill mid-tick → previous-year save, replay reproduces; corrupt DB header → autosave restore + message; missing pack → events suppressed, flags preserved, notice; billing SDK throws → no phantom entitlement; ads hang → year screen unaffected; clock moved → no effect (no wall-clock logic — assert by test); locale → en-US → Persian UI unchanged; storage full mid-year → rollback + D07 message.
6. **12 manual charters** executed and signed; mandatory four: #1 first session (timed vs 60 s), #7 family mode (crime/addiction absent, nothing dangles), #10 broken storage, #11 airplane-mode SDK-free FOSS. Also #2 full life, #3 Konkur fairness, #4 draft, #5 marriage→divorce→remarriage, #6 poverty run, #8 five-life ancestry, #9 ad cap + restore purchase, #12 non-gamer observation.
7. **Accessibility/RTL evidence pack**: TalkBack sweep transcript; 1.0/1.15/1.3 scaling screenshots; contrast measurements; bidi render tests on API 24/30/35 (T08-F test sentences); colour meter, not eyes (T10-F).
8. **Life tables**: researcher closes OQ-R05-01 (2 days, Persian Statistical Center / Ministry of Health mortality tables); death hazard table re-derived and re-labelled; any change replays the golden masters (expected hash change — reviewed).
9. **Second native Persian writer** proofreads every release (T10-H/DEC-T10-04) — scheduled for RC, not after.
10. **Release gates (T10-H)** — all eight must be true: CI gates green incl. 200 golden seeds on device; p99 tick ≤100/250 ms; ≤25 MB/≤60 MB; crash-free ≥99.5% over a 500-install internal test; zero S1 + ≤3 documented S2; charters 1/7/10/11 pass; second-writer proofread; ESRA filed + listing clean.
11. **V05 blockers closed**: OQ-S04-01 (store policies — producer), OQ-S04-03 (scope amendment — lawyer), OQ-R05-01 (life tables — researcher), OQ-C01-01 (second writer — producer). **Only then does the readiness verdict flip RED → GREEN, in writing, in `docs/LAUNCH_READINESS.md`.**

**Exit gate:** all eight release gates green; readiness memo signed; nothing in the memo is an estimate unless explicitly labelled.

**Effort:** 3–4 weeks + device procurement lead time.

### 4.9 — Phase 9 · Post-launch (weeks 26+, ongoing) · gap IDs G-075, G-078 (field), retention of the bar

**Goal:** the product the Iranian market actually rewarded — measured, not assumed.

Tasks:
1. Retention read-out at day 1/7/28 vs PARAM-S02-001..003 (32/11/5): falsify, don't conﬁrm (S02-(f)); adjust scope not targets; homecoming waterfalls by age-at-abandonment (T07-A).
2. Content freeze bookkeeping: any post-launch pack = scope amendment **first** (DEC-S04-04), never an unannounced update (grade-1 violation).
3. e4 pack (1400–1403) once OQ-R02-01 CPI series lands (3–5 researcher-days); then e1–e3 with per-era verified dials or keep locked; migration arc (~60 events) and family-mode expansion (~40) only after amendment.
4. Achievement/ledger tuning from field data; unrewarded rewarded-ads frequency review; ad-removal conversion vs 99,000 Toman psychological line (OQ-D04-02).
5. Subscription evaluation **only after D28 data exists** (DEC-D04-05); catalogue planning (second title) per D04-E's honest conclusion — not aggressive IAP.
6. Sustained proofread cadence (every release), dependency verification (`verification-metadata.xml`) once hashes are pin-able, yearly ESRA/scope review (licensing state changes).

### 4.10 — What is explicitly out of scope for this plan

- Multiplayer, chat, guilds, live-ops, battle passes, energy timers, push notifications (T06-F).
- Cloud saves as a paid feature (T06-F/D04-E).
- Crypto/stock markets (D05-F).
- Google Play in v1 (S01/T09-A); direct APK distribution (S04-B3/T09-A).
- 48+ more eras of content (e5 only; anything else = amendment).
- Inventing numbers the suite marks NOT-FOUND: NCD prevalence, suicide rates, crime/prison statistics, custody outcomes, dower distributions, breadth-of-fertility — each stays ESTIMATE/DESIGN-labelled until a sourced row exists (R-6).

---

## 5. Master calendar — mapping phases onto the suite's own launch plan

The suite's C01 milestone calendar (M1→M5, 26 weeks) is adopted as-is; the engineering phases are overlaid on it:

| Week | Engineering (phases) | Content (phase 5) | Process (week-1 tracks) |
|---|---|---|---|
| 1 | Phase 0 (CI green, Konkur fix, docs truthful); Phase 1 start | M1 validation of existing 62 | Licensing thread opened (OQ-S04-01/03); 2nd writer search (OQ-C01-01); researcher starts OQ-R02-01 / OQ-R05-01 |
| 2–3 | Phase 1 (simulation core) + Phase 2 (persistence) + Phase 3 (text) | CP-0 | Writer onboarding; glossary seed |
| 3–4 | Phase 4 (onboarding) | CP-0→CP-1 transition | — |
| 4 | Phase 1 exit | **M1 (wk 4): 60 events, ages 0–18, Konkur/draft complete** — already ~90% present; verify, don't rewrite | — |
| 5–9 | Phase 6 (UI/a11y/telemetry) + Phase 5 tooling (linter v2, reachability, similarity, simulate CLI) | CP-1 authoring | — |
| 10 | — | **M2 (wk 10): 250 events, ages 0–45, Konkur+draft complete** | Balance report review |
| 11–19 | Phase 5 gates; bug-fixing; golden-seed suite v0 | CP-2 → CP-3 | Mid-course content audit; writer-3 add if M2 slipped |
| 20 | — | **M3 (wk 20): 700 + 120 ambient; silent-year <2%** | Content freeze bookkeeping (LICENSED_SCOPE.md) |
| 21–23 | Phase 7 (release builds, listings, **ESRA filed week 1, executed now**) | M4 prep | ESRA turnaround; store review |
| 24 | Phase 7 exit | **M4 (wk 24): proofread, glossary locked, family-mode parity** | — |
| 25–26 | Phase 8 (matrix, charters, failure injection, release gates) | M5 support | — |
| 26 | **M5 (wk 26): submission** | — | Rollout 10→50→100 |

If the schedule slips: the C02-G cut order binds (80+ → 0–5 → ambient-in-50–64; never 18–34, never era scope). If the budget slips: Phase 5 scope shrinks, never Phase 8 verification. If devices are unavailable: Phase 8 cannot close and the launch waits — no launch on emulator-only evidence.

---

## 6. Accepted deviations (documented, reviewed, revisited)

1. **Content format = single JSON pack + separate strings file**, not per-event YAML + binary `.bin` pack (T04-A/C). Justification: one engine (V04-§5.1) and one content owner; JSON parse cost at 820 events is acceptable on the target devices (≈tens of ms once, cached); a later binary pack is a compiler-only change (no content rewrite) — G-070 keeps the decision reversible. The deviation is recorded in `docs/IMPLEMENTATION_MAP.md` and must remain visible there.
2. **`:ui` and `:platform` folded** into `:app`; offline ports in `app/OfflinePorts.kt` rather than `:platform-offline`. Functionally equivalent; keeps the graph minimal; revisit if a second consumer of the ports appears.
3. **Annual clock; no months.** R01/R05 Shahrivar seasonality and any month-scoped calendar gating are unmodelled (G-023); calendar tags gate ambient events by *age/weight* only. If playtesting shows the absence is felt, a «month» counter is a Phase-1-compatible addition (not a schema break) — but the 90-second turn budget argues against it.
4. **Money internally `Int` (32-bit) centi-WA** instead of "64-bit integer" (D02-B). Headroom ≈ 21.4M WA (≈ 340 centuries of the e5 minimum wage); document, do not migrate blindly.
5. **RNG = FNV-1a-seeded SplitMix64-equivalent** (implemented in Phase 0). It satisfies the algorithm half of T03's contract; compile-time rejection of unstreamed draws remains open.
6. **First-life death floor** keyed on `lifeIndex == 1` only — matches D08's «a character's first life». Later lives may die young (by design).
7. **No Gregorian anywhere; internal years are Jalali integers** — already compliant; only export filenames/manifest timestamps (T02-H) will need the Phase-3 converter.
8. **README overclaims** are being unwound Phase-0 by Phase-0 (G-009/G-080): every "verified" in docs must trace to a green CI job or a named device measurement.
9. **Font subsetting deferred to Phase 7** (T05-S4 decides against measured bytes; subsetting invalidates no code).
10. **The PDF's ~400 unit-test pyramid is aspirational**: Phase 8 reports the real count; the number is never rounded up to fit the target.

---

## 7. What must never happen (guardrails carried from the PDF)

- Never ship content beyond the licensed submission scope without an amendment (DEC-S04-04 / S04-B4) — it is a grade-1 administrative violation, not a process nit.
- Never show Toman for a year without a verified conversion row (DEC-R02-02).
- Never fabricate a number marked NOT-FOUND (R-6); estimates stay labelled; the death table stays ESTIMATE until OQ-R05-01.
- Never display a probability numerically (D03-E); bands or nothing.
- Never let an outcome be unexplained (P1 pillar; S02-B2) — `content_gap` events must reach zero via Phase 5/8 gates.
- Never put `INTERNET` in the FOSS manifest; never claim "no network" beyond what the manifest proves (V04-C3).
- Never delete player history to satisfy a schema (T02-F) — suppression, flags preserved, notice shown.
- Never let the trace lie: CI fails on contradiction between trace and delta (D03-F) — built in Phase 1/5/8.
- Never punch down (D09-D); never depict suicide/self-harm (D09-E); no sexual content, no gambling mechanic, no religious stat, no politics, no real brands or persons (S04-B2).
- Never enrage the low-end player: no images in the year screen; frame draws before parse; ≤100 ms tick p99; ≤25 MB (D07-F/T01-F).
- Never duplicate the engine in Python "for speed" (V04-§5.1).

---

## 8. Decisions needed from the user (blocking where marked)

1. **Commit cadence & scope of commits** — the branch carries 23 modified + 1 untracked file and has never been compiled. Approve committing Phase 0 outputs as one or more commits (recommended: docs+lints, engine+model, content), or tell me to leave everything uncommitted.
2. **G-070 compiler decision** (Phase 5): formally accept the JSON-pack deviation (recommended, zero content rewrite) or fund the YAML+binary compiler project.
3. **G-011 RNG decision — done in Phase 0**: SplitMix64-equivalent rewrite landed; no paid-for PRNG ambiguity is left for Phase 1.
4. **Physical devices** for Phase 8 spikes (REF-LOW-3 class, REF-LOW-1 class, REF-MID-1, tablet, API-24 emulator is a proxy) — required to close the launch; procurement lead time is real.
5. **ESRA/store account ownership** — who is the producer-of-record filing OQ-S04-01 and the week-1 ESRA track (V05 day-one action)? This is the single highest-leverage action in week 1.
6. **Second Persian writer** (OQ-C01-01) — approval to start hiring; without this, M3 cannot hold (C01-G).
7. **Release scope split** — confirm v1 = e5 only (recommended, per C02-E) or ask which additional era (each requires verified price research, OQ-R02-01 first).
8. **Budget for ads/billing SDKs** (Tapsell/Adivery/Poolakey/Myket IAB are commercial dependencies) and ~60-achievement authoring effort inside Phase 6.
9. **Distribution hash pinning** — obtain `gradle-8.9-bin.zip` SHA-256 from a trusted source outside this sandbox and tell me the approved value, or explicitly approve shipping unpinned with the documented caveat.
10. **Sequencing preference** — phases 1–3 are parallelisable; if you want a strict serial order (content first vs engine first), say so; the plan's default is the PDF's: engine+pipeline now, content from week 1 in parallel.

---

## 9. Gap → phase cross-reference (completeness check)

| Phase | Gap IDs closed |
|---|---|
| 0 · Baseline | G-007, G-009, G-063, G-071, G-074, G-079, G-080, G-081, G-082, G-023 (decision) |
| 1 · Simulation core | G-010, G-011, G-012, G-013, G-014, G-015, G-016, G-017, G-018, G-019, G-020, G-021, G-024, G-026, G-027 (mechanics), G-028 (estate), G-006 (mechanics), G-084, G-090, G-001 (Konkur verified via P0+P1) |
| 2 · Persistence | G-029, G-030, G-031, G-032, G-034, G-025, G-082 (#22), G-086 (ports+UUID) |
| 3 · Text engine | G-035, G-036, G-037, G-039, G-040 |
| 4 · Onboarding | G-047, G-048, G-085, G-087, G-049 (UX) |
| 5 · Content | G-001…G-006, G-008, G-013 (pool), G-027 (authored recall/family), G-028 (ghosts), G-038, G-051, G-064, G-065, G-070, G-073-adjacent |
| 6 · UI/a11y/telemetry | G-041, G-042, G-043, G-044, G-045, G-046, G-049, G-050, G-051, G-052, G-062, G-086 (settings store), G-082 (#25) |
| 7 · Release | G-053…G-060, G-072, G-076, G-088, G-089 |
| 8 · Verification & launch | G-008, G-022, G-033, G-061, G-062, G-065, G-066, G-067, G-068, G-069, G-077, G-078, G-083, G-082 (#17) |
| 9 · Post-launch | G-075, G-078 (field) |

Every gap in §3 has exactly one home phase; nothing from §2 or §3 is left unassigned. If any item above is missing from your reading of the PDF, that is a defect in this document — tell me the piece and page and it will be assigned to a phase (or marked deliberately out of scope with your agreement).

## 10. Immediate next steps (this working tree)

1. On your word: execute Phase 0 (CI green, Konkur calibration, docs truthfulness) — zero product risk, everything else builds on it.
2. In parallel, your producer-track decisions (§8.4, §8.5, §8.6) start the clock on the four launch blockers.
3. Phase 5 needs the second writer hired before it can hit M3; nothing else about the engineering plan depends on that hire.

*End of audit and plan. Sources: Ananas_Complete_Suite.pdf (166 pp, 36 pieces + appendix); repository at /home/user/Gooz on branch arena/c8d27ea0-gooz, audit date 2026-12-07.*
