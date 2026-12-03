# BitLife 3.27.0 — Native Language Picker: Detailed Binary Audit

**Purpose:** authoritative technical map of how BitLife's language system works, so an
AI/expert with proper reverse-engineering tooling can patch the compiled game code to add
a real **"Persian" (فارسی / fa-IR)** entry to the in-Settings language picker.

**Status:** the picker list is HARDCODED in compiled ARM64 code. Dropping a
`assets/cache/persian.bytes` file does NOT register Persian (device-confirmed). The
locale-pack *overlay* mechanism itself works (selecting French/Spanish changes the text),
so once Persian is in the picker and mapped to a pack, Persian will render.

---

## 1. App & build identity

| Property | Value |
|---|---|
| App | BitLife (Life Simulator), Candywriter |
| Version | 3.27.0 (versionCode 1073) |
| Package | `com.candywriter.bitlife` |
| Engine | **Unity 6000.3.9f1** (Unity 6), **IL2CPP**, ARM64 (`arm64-v8a`) |
| APK sha256 | `f7c5892b7ad96a92637b6dc950320dea717f535468531ed03c585f5ac4b709c2` |
| APK size | 283,917,163 bytes |
| build-guid (boot.config) | `1e80dc5648104ea4aab039f8300f932f` |

## 2. Key files (extract from APK)

| File | APK path | Size | sha256 |
|---|---|---|---|
| Native game code | `lib/arm64-v8a/libil2cpp.so` | 109,193,280 | `963c6ff3c73da90521558c4c05db33c7727baa6ccd3e8e660bbc3ab5c0b2a035` |
| IL2CPP metadata | `assets/bin/Data/Managed/Metadata/global-metadata.dat` | 19,726,488 | `f8fbff6cd6ae249019128c34ba39c24ad4501888fd6e54ab913a06904967b0b3` |
| Main game data | `assets/bin/Data/datapack.unity3d` | 138,502,926 | (serialized game data; careers/TextAssets) |
| Locale packs | `assets/cache/*.bytes` | (see §6) | gzip streams, STORED in APK |

`libil2cpp.so` ELF: type DYN, Machine AArch64. Sections:
`.rodata` @vaddr 0x1071a70, `.text` @vaddr 0x21ed740 (file off 0x21e9740),
`.data.rel.ro` @0x5e8f000, `.data` @0x6216be0. Symbols stripped.

`global-metadata.dat`: IL2CPP magic **`0xFAB11BAF`** (standard, **unencrypted**).
Header second u32 = `0x27` (39) — a very new metadata revision (Unity 6 era). Use
**2025-era tooling** (Il2CppDumper master, or Ghidra/IDA with Unity-6 IL2CPP support);
older dumpers may not parse v39.

## 3. TWO distinct language systems

### 3a. Classic short picker (what the user sees) — `LanguagesAvailable`
A hardcoded list of **5**: English, French, German, Spanish, Portuguese. Selecting one
loads `assets/cache/<file>.bytes` and overlays it. **No Persian.** This is the patch target.

### 3b. `Game.Translation` online system — ~30 languages
Newer system: "Pick a translation system" (System / **Gemini** / **AWS Bedrock**) →
"Pick a language" (~30 entries: en, es, pt-BR, pt-PT, fr, de, it, ja, ko, zh-Hans,
zh-Hant, ru, **ar**, tr, nl, pl, sv, no, da, fi, el, cs, ro, hu, th, vi, id, ms, hi,
he, uk, ca). Live-translates via LLM, caches to `.bytes`/`.txt`. Gated by a **master
switch** + **country** disable. **Also no Persian.** Telemetry counters confirm it:
`tc_local_cache_language`, `tc_local_cache_missed`, `tc_local_cache_system`,
`tc_server_language`, `tc_server_missed`, `tc_server_system`.

The classic picker (3a) is the simpler, reliable target.

## 4. Language-system identifiers (offsets in `global-metadata.dat`)

Null-terminated identifier section (~0x33xxxx region):

| Identifier | Offset(s) |
|---|---|
| `get_LanguagesAvailable` | 0x335678 |
| `set_LanguagesAvailable` | 0x33568f |
| `SetLanguage` | 0x33509c |
| `GetLanguageCode` | 0x335123 |
| `SelectLanguage` | 0x55c97a, 0x55c9e6 |
| `LanguageToBcp47` | 0x405f1e |
| `ToLanguageCode` | 0x40427e |
| `GenerateRandomLanguageMapping` | 0x316bcb |
| `get_LanguageName` | 0x447491 |
| `TwoLetterISOLanguageName` | 0x44ac25, 0x44b1f2 |
| `m_CurrentLanguage` | (field) |
| `TranslationController` | 0x1c582d, 0x1c5876, 0x1c58c1 |
| `TranslationApi` | 0x1c5625, 0x1c5651, 0x1c5693 |
| `GeminiApiRequest` | 0x404caa, 0xb3eb90 |

`LanguagesAvailable` is a **property with getter+setter** → the list is likely a static
collection populated by `get_LanguagesAvailable`. `LanguageToBcp47` / `GetLanguageCode` /
`ToLanguageCode` map a language → BCP-47 / code. `SelectLanguage`/`SetLanguage` apply it.

## 5. String literals (offsets in `global-metadata.dat`, sorted literal pools)

| Literal | Offset |
|---|---|
| `Pick a language` | 0x131218 |
| `Pick a translation system` | 0x1316bd |
| `Please select your preferred language!` | 0x1339a8 |
| `Portuguese (Brazil)` | 0x134665 |
| `Portuguese (Portugal)` | 0x134678 |
| `Simplified Chinese` | 0x15227f |
| `Translation System` | 0x17e157, 0x1c563e |
| `.bytes` (extension) | 0x77a12 |
| `brazilian portuguese` (phrase, NOT the filename) | 0x1da7f7 |

**Display-name caveat:** the short picker's 5 labels may be (a) string literals, (b) enum
`ToString()`, or (c) .NET `CultureInfo.NativeName/EnglishName` from the ICU table. If (c),
relabeling a literal won't change the picker — must be resolved by disassembly (see §8).

### Culture / locale data
- **ICU culture pool** (~0x1e–0x20xxxx, sorted): comprehensive BCP-47 codes.
- **Locale catalog table** @ ~0x11f7200–0x11f7600: sorted BCP-47 list of 100+ locales
  INCLUDING **`fa-FA`, `fa-AE`, `fa-AF`, `fa-IR`**, `pt-BR`, `fr-FR`, `de-DE`, `es-ES`,
  `es-419`, etc. Each entry = code string + small binary fields. This is a **formatting /
  locale catalog**, NOT the picker list — but it proves Persian locales are known to the
  engine (useful for BCP-47 mapping / formatting once Persian is selectable).
- `fa-IR` @ 0x1ed59b, 0x11f747b; `fa-AF` @ 0x11f746b; `prs-AF` (Dari) @ 0x2020a4;
  `pt-BR` @ 0x2020e5, 0x11f749b.

## 6. Locale-pack (translation cache) format — FULLY REVERSED

`assets/cache/*.bytes` are **gzip streams** stored (STORED, no zip compression) in the APK.
Gunzip → binary layout (little-endian):

```
header[0..1]   = 00 00
header[2..3]   = u16 1
header[4..7]   = u32 (filesize - 8)
header[8]      = 00
header[9..12]  = u32 count            (number of strings)
header[13..16] = u32 bloblen
header[17..21] = 00 01 00 00 00
blob[0..7]     = u64 count
blob[8 .. +8n] = n x 8-byte records   (STABLE string IDs, see below)
blob tail (5B) = u32(string_bytes + 4*count + 13) + 00
unit[12]       = u32(1) + u32(count) + u32(0)
strings        = count x (u32 len + len UTF-8 bytes, no NUL); len may be 0
sstart         = 22 + bloblen + 12
```

**Records are stable translation keys** (NOT offsets): high-entropy, all-distinct u64s.
Verified: fr∩de record sets = 143,263/143,608 (99.8%); the same source string maps to the
same record across fr/de/es/pt (e.g. `OCCUPATION`→`BERUF`/`OCUPACIÓN`, `Médecin`→`Arzt`).
⇒ A Persian pack must **reuse the same record IDs as `french.bytes`** for the strings it
translates; untranslated positions keep the French string (or be omitted).

**No embedded language id** → the game keys language off the FILENAME
(`french.bytes`, `brazilian_portuguese.bytes`, `domain_daily_rewards_french.bytes`, …).

Shipped packs: `french`, `german`, `spanish`, `brazilian_portuguese` (main) +
`domain_fightclub_{fr,de,es,pt}` + `domain_daily_rewards_{fr,de,es,pt}`. **No english/persian.**

Main pack string counts differ per language (fr 143608 / de 143928 / es 143636 / pt …) —
languages drop/add strings; that's normal.

## 7. Existing Persian assets (in repo, reusable)

- `modding/translations/occupation_fa.json` — 132 French job-title → colloquial Persian.
- `modding/translations/daily_rewards_fa.json` — 84 daily-rewards strings → Persian.
- `modding/build_persian_locale_packs.py` — builds `persian.bytes` (main pack, 119
  occupation strings translated source-string-driven, rest French) + `domain_daily_rewards_persian.bytes`
  (84, full) + `domain_fightclub_persian.bytes` (verbatim fr). Uses stable record keys.
- `modding/inject_locale_packs.py` — adds `assets/cache/*.bytes` into an unsigned APK.
- `modding/translations/shape_fa.py` — **bakes Arabic presentation forms** (BitLife's
  renderer does NO shaping; raw logical Persian renders reversed/unjoined). Vendored
  arabic_reshaper 3.1.0 + Vazirmatn config.
- `modding/fonts/Vazirmatn-Regular.ttf` — Persian font (stock fonts lack Persian glyphs).
- `modding/sign_apk.sh` + `modding/signing/` — AOSP testkey; cert SHA-256
  `A4:0D:A8:0A:…:DC` MATCHES the original APK (required for update-install).
- `modding/apply_patches.py` — UnityPy-based asset patcher (font swap + TextAsset patches).

Persian pack is regenerated with:
`python modding/build_persian_locale_packs.py <apk> modding/translations/daily_rewards_fa.json <out>`

## 8. Patch target — what must change to add "Persian"

The picker (3a) is built in compiled code. To add Persian, the patcher must resolve, in
`dump.cs`/disassembly:

1. **`get_LanguagesAvailable`** — how the 5-entry list is constructed (enum values? fixed
   array? `List.Add`?). This defines menu membership + order.
2. **Display-name resolution** — literal / `ToString()` / `CultureInfo.NativeName`. Determines
   whether a "Persian"/"فارسی" label is a data patch or needs code.
3. **Language → cache-file mapping** — how the selected language becomes
   `assets/cache/<file>.bytes`. The filename `brazilian_portuguese` is NOT a literal, so the
   mapping is code/derived. Must be extended so Persian → `persian.bytes`.
4. **`LanguageToBcp47` / `GetLanguageCode`** — add a `fa`/`fa-IR` mapping (the locale catalog
   §5 already has fa-IR, so formatting will work).
5. **The `Language` enum/type** — if list is enum-driven, a new member may be needed (or
   repurpose an unused value).

### Suggested strategies (pick per feasibility)
- **A. Repurpose a slot (recommended, smallest change):** keep 5 entries; change the 5th
  (Portuguese) → Persian: display label "Persian"/"فارسی", code `fa`/`fa-IR`, file
  `persian.bytes`. Avoids resizing any array. Downside: Portuguese removed.
- **B. Add a 6th entry:** extend `LanguagesAvailable` (resize array / add enum member) +
  display + mapping. More "correct", more code surgery.
- **C. Loader interception:** map an existing language's file lookup to `persian.bytes`
  and relabel — minimal code, but label/mapping coupling must be verified.

## 9. Constraints & risks

- ARM64, **stripped** binary; IL2CPP (no managed IL at runtime). Patch = edit
  `libil2cpp.so` bytes (in-place, keep size, or relocate with a code cave + hook).
- Unity 6000.3 / metadata v39 → **2025-era IL2CPP tooling required**.
- Must not break existing 4 languages or the `Game.Translation` system.
- APK must be **re-signed with the matching AOSP testkey** (`modding/sign_apk.sh`) or the
  update-install fails (signature mismatch with the installed original).
- Persian text MUST be shaped (presentation forms) via `shape_fa.py`, or it renders
  reversed/unjoined.
- Persian pack MUST reuse `french.bytes` record IDs (§6) or the overlay won't match.

## 10. Tooling (NOT available in the original sandbox — needed for the patch)

- **Il2CppDumper** (Perfare/Il2CppDumper, latest master for Unity 6): produces
  `dump.cs` (decompiled C# — read `LanguagesAvailable`, `SelectLanguage`, the cache loader),
  `script.json` (method RVAs + string-literal refs), `il2cpp.h`. Requires **.NET 6/7/8**.
- **Ghidra** (+ il2cpp importer) or **IDA Pro** (+ Il2Cpp plugin) for disassembly/patching.
- `objdump`/`readelf`/`nm` (binutils) for raw ARM64 disasm + ELF layout.
- UnityPy (pip) for repackaging TextAssets/font swap if needed.

## 11. Verification plan

1. Patch `libil2cpp.so`; repackage APK (replace `lib/arm64-v8a/libil2cpp.so`,
   add `assets/cache/persian.bytes` + `domain_*_persian.bytes` via `inject_locale_packs.py`).
2. Re-sign with `modding/sign_apk.sh` (AOSP testkey).
3. Install over the original (same cert). Open Settings → Language.
4. Confirm **"Persian"/"فارسی"** appears; select it; confirm Daily Rewards + Occupation/job
   titles render in Persian (joined, RTL), rest of UI unaffected.
5. Regression: French/German/Spanish/Portuguese still work.