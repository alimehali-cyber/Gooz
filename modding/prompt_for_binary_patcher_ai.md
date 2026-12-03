# PROMPT for another AI assistant — crack BitLife's compiled language picker to add Persian

> Copy everything below this line into the other AI. It is self-contained.

---

You are an expert in **IL2CPP / ARM64 reverse engineering** of Unity mobile games, working
with **Il2CppDumper, Ghidra or IDA Pro**, and Python. I need you to find and execute a patch
to a compiled game so a new language appears in its native Settings menu.

## Goal

In **BitLife 3.27.0** (Android, `com.candywriter.bitlife`, **Unity 6000.3.9f1 / IL2CPP / ARM64**),
the in-Settings **language picker** is a hardcoded list of 5: English, French, German, Spanish,
Portuguese. I need to add a real **"Persian" (فارسی / `fa` / `fa-IR`)** entry to that picker so
the user can select it at runtime, and have the game then load a Persian locale pack and render
Persian text.

**Why a simple file drop failed:** the game stores translations in `assets/cache/*.bytes`
("locale packs"), but the picker menu is built from compiled code, NOT by enumerating that
folder. I already injected a valid `assets/cache/persian.bytes` — the game ignored it (no
Persian in the menu). However, the **overlay mechanism works**: selecting French/Spanish *does*
change all text, so the pack-loading path is functional. The only missing piece is getting
Persian into the picker + mapped to its pack. That requires patching `libil2cpp.so`.

## Exact inputs (from the APK; extract these yourself if you don't have them)

- APK: BitLife 3.27.0, sha256 `f7c5892b7ad96a92637b6dc950320dea717f535468531ed03c585f5ac4b709c2`, 283,917,163 bytes.
- `lib/arm64-v8a/libil2cpp.so` — 109,193,280 bytes, sha256
  `963c6ff3c73da90521558c4c05db33c7727baa6ccd3e8e660bbc3ab5c0b2a035`. AArch64 DYN, **stripped**.
  Sections: `.rodata`@0x1071a70, `.text`@vaddr 0x21ed740 (file off 0x21e9740), `.data.rel.ro`@0x5e8f000, `.data`@0x6216be0.
- `assets/bin/Data/Managed/Metadata/global-metadata.dat` — 19,726,488 bytes, sha256
  `f8fbff6cd6ae249019128c34ba39c24ad4501888fd6e54ab913a06904967b0b3`. IL2CPP magic **`0xFAB11BAF`**
  (standard, **unencrypted**). Header 2nd u32 = `0x27` (39) → **very new metadata revision
  (Unity 6). Use 2025-era Il2CppDumper (master) or Ghidra/IDA with Unity-6 IL2CPP support;**
  older dumpers may fail on v39.
- Unity version string `6000.3.9f1` found in `assets/bin/Data/data.unity3d`.

## Map of the language system (already reverse-engineered — offsets are in `global-metadata.dat`)

**Two systems exist.** Target the **classic short picker** (simpler):

- **Classic picker (TARGET):** `LanguagesAvailable` property → 5 hardcoded languages.
  Selecting one loads `assets/cache/<file>.bytes` and overlays it.
- **`Game.Translation` online system (ignore for now):** ~30 languages, live-translates via
  Google **Gemini** / **AWS Bedrock**, caches to `.bytes`; gated by master switch + country.
  Also has no Persian.

Identifiers (null-terminated, in the metadata identifier section ~0x33xxxx):

| Identifier | Offset |
|---|---|
| `get_LanguagesAvailable` | 0x335678 |
| `set_LanguagesAvailable` | 0x33568f |
| `SetLanguage` | 0x33509c |
| `GetLanguageCode` | 0x335123 |
| `SelectLanguage` | 0x55c97a / 0x55c9e6 |
| `LanguageToBcp47` | 0x405f1e |
| `ToLanguageCode` | 0x40427e |
| `GenerateRandomLanguageMapping` | 0x316bcb |
| `get_LanguageName` | 0x447491 |
| `TwoLetterISOLanguageName` | 0x44ac25 |
| `m_CurrentLanguage` | (field) |

String literals (sorted pools in metadata):
`Pick a language` @0x131218, `Pick a translation system` @0x1316bd,
`Please select your preferred language!` @0x1339a8, `Portuguese (Brazil)` @0x134665,
`Simplified Chinese` @0x15227f, `.bytes` @0x77a12.

Culture data: a sorted **locale catalog table** @ ~0x11f7200–0x11f7600 already contains
**`fa-FA`, `fa-AE`, `fa-AF`, `fa-IR`**, `pt-BR`, `fr-FR`, `de-DE`, `es-ES`, `es-419`, etc.
(100+ locales). So the engine knows Persian locales — useful for BCP-47 mapping/formatting
once Persian is selectable. `fa-IR` also @0x1ed59b; `prs-AF` (Dari) @0x2020a4.

## Locale-pack format (FULLY reversed — you must produce a valid `persian.bytes`)

`assets/cache/*.bytes` are **gzip streams** stored uncompressed in the APK. Gunzipped layout
(little-endian):

```
[0..1]=00 00 | [2..3]=u16 1 | [4..7]=u32(filesize-8) | [8]=00
[9..12]=u32 count | [13..16]=u32 bloblen | [17..21]=00 01 00 00 00
blob[0..7]=u64 count
blob[8..+8n]= n x 8-byte records   <-- STABLE string IDs (NOT offsets)
blob tail(5B)= u32(string_bytes + 4*count + 13) + 00
unit[12]= u32(1)+u32(count)+u32(0)
strings @ sstart=22+bloblen+12 = count x (u32 len + len UTF-8 bytes, no NUL); len may be 0
```

**Critical:** the 8-byte records are **stable translation keys**, identical across languages
(verified: fr∩de = 99.8%; same source string → same record, e.g. `OCCUPATION`→`BERUF`). So a
Persian pack must **reuse the record IDs from `french.bytes`** for the strings it translates;
untranslated positions keep the French string. There is **no embedded language id** — the game
keys language off the **filename** (`persian.bytes`).

**Persian text must be pre-shaped** into Arabic presentation forms (U+FB50–U+FEFF) before
encoding: BitLife's text renderer does **no** Arabic shaping, so raw logical Persian renders
reversed/unjoined. (Use arabic_reshaper with a TTF-safe ligature config, e.g. against a
Persian font like Vazirmatn.) ASCII placeholders (`{0}`, `<color=...>`, `\n`) pass through.

I can supply a ready `persian.bytes` (132 occupation strings + 84 daily-reward strings
translated, shaped, correct record IDs) — **the hard part I need from you is the binary patch.**
If useful, I can also give you the French→Persian JSON and the build script.

## Your task

1. **Set up tooling.** Get Il2CppDumper (latest master, .NET 6/7/8) or Ghidra/IDA with Unity-6
   IL2CPP support. Run it on `libil2cpp.so` + `global-metadata.dat` → produce `dump.cs`,
   `script.json`, `il2cpp.h`. (If the dumper rejects metadata v39, use Ghidra/IDA manually.)
2. **Locate the language system in `dump.cs`.** Find the `Language` enum/type, the
   `LanguagesAvailable` getter, `SelectLanguage`/`SetLanguage`, `LanguageToBcp47`/`GetLanguageCode`,
   and the code that loads `assets/cache/<file>.bytes`. Read how:
   - the 5-entry list is built (enum values? fixed array? `List.Add`?),
   - display names resolve (literal? `ToString()`? `CultureInfo.NativeName`?),
   - the selected language maps to the cache **filename** (note: `brazilian_portuguese` is NOT
     a literal, so the filename is derived/mapped in code),
   - `m_CurrentLanguage` is applied and packs are loaded.
3. **Choose a patch strategy** (smallest reliable change first):
   - **A. Repurpose a slot (recommended):** keep 5 entries; turn the 5th (Portuguese) into
     Persian — display label "Persian"/"فارسی", code `fa`/`fa-IR`, cache file `persian.bytes`.
     Avoids resizing arrays. (Portuguese is dropped; acceptable.)
   - **B. Add a 6th entry:** extend `LanguagesAvailable` (resize/relocate array or add enum
     member) + display name + filename mapping + BCP-47 mapping.
   - **C. Loader interception:** keep the list, but remap one language's file lookup to
     `persian.bytes` and relabel it.
   Prefer a strategy that edits **data/string-literals + a small code change** over wholesale
   code insertion. If you must insert code, use a code cave + hook (keep the binary loadable).
4. **Patch `libil2cpp.so`** in place (preserve size, or relocate the patched function to a cave
   and hook it). Ensure you do not break the other 4 languages or the `Game.Translation` system.
5. **Produce the Persian pack.** Build `assets/cache/persian.bytes` (gzip) reusing `french.bytes`
   record IDs, with shaped Persian for the translated strings. (Or use the one I supply.)
6. **Repackage the APK:** replace `lib/arm64-v8a/libil2cpp.so`; add `assets/cache/persian.bytes`
   (and optionally `domain_daily_rewards_persian.bytes`, `domain_fightclub_persian.bytes`) matching
   the existing STORED-compression entries.
7. **Re-sign** with a key whose cert matches the installed original (I have the matching AOSP
   testkey; cert SHA-256 `A4:0D:A8:0A:…:DC`). Without a matching cert, the update-install fails.
8. **Verify:** install over the original; Settings → Language must show **Persian/فارسی**;
   select it; Daily Rewards + Occupation/job titles must render in Persian (joined, RTL);
   French/German/Spanish/Portuguese must still work.

## Deliverable

- The exact patch: which bytes/function(s) in `libil2cpp.so` changed, the before/after
  disassembly, and the reasoning (how the list/display/filename mapping works).
- A patched `libil2cpp.so` (or a byte-patch script I can apply), the `persian.bytes`, and
  repackage+sign instructions.
- If a strategy is infeasible, say so precisely and propose the next-best one.

## Hard constraints

- ARM64, stripped, IL2CPP — no managed IL at runtime; you are editing machine code/data.
- Unity 6000.3 / metadata v39 — needs current tooling.
- Must keep the APK installable over the original (matching signature cert).
- Persian must be presentation-formed; pack must reuse French record IDs.
- Do not break existing languages or the online-translation system.

Start by dumping with Il2CppDumper and reading `LanguagesAvailable`, `SelectLanguage`, and the
`assets/cache` loader in `dump.cs`. Report what the list-construction and filename-mapping code
actually look like, then propose the concrete byte-level patch.