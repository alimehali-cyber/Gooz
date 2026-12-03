# Binary recon: why Persian can't be added to the native picker (sandbox-feasibility)

Date: 2026-12-03. Branch `arena/1f7c8595-gooz`. Goal: make "Persian" appear in the
in-Settings language picker (the SHORT one: English/French/German/Spanish/Portuguese).

## Confirmed facts

1. **The picker list is hardcoded in compiled ARM64 code**, not data-driven.
   - `assets/cache/*.bytes` are the *translation cache* for BitLife's built-in
     `Game.Translation` system (Gemini / AWS Bedrock). Dropping `persian.bytes`
     in does NOT add a menu entry (device-tested: no Persian appeared).
   - Method names live in `global-metadata.dat` identifier section (~0x33xxxx):
     `get_LanguagesAvailable`, `set_LanguagesAvailable`, `SelectLanguage`,
     `SetLanguage`, `LanguageToBcp47`, `GenerateRandomLanguageMapping`.
   - Translation-cache telemetry counters confirm the cache system:
     `tc_local_cache_language`, `tc_local_cache_missed`, `tc_server_language`, ...

2. **String literals are in `global-metadata.dat`** (sorted literal pools), e.g.
   - UI: `Pick a language` @0x131218, `Pick a translation system` @0x1316bd,
     `Please select your preferred language!` @0x1339a8.
   - ~30-language display names: `Portuguese (Brazil)` @0x134665,
     `Simplified Chinese` @0x15227f, ... (sorted pool; NO Persian).
   - ICU/.NET culture-code pool (comprehensive, sorted): `fa-IR`, `fa-AF`,
     `prs-AF` (Persian/Dari), `pt-BR` @0x2020e5, ... — these are generic culture
     codes, NOT game-language support. Device-locale auto-detect won't pick Persian.
   - File extension literal `.bytes` @0x77a12 (sorted extension pool).
   - `brazilian portuguese` (lowercase phrase) @0x1da7f7 — the snake_case filename
     `brazilian_portuguese.bytes` is NOT a literal; the language->filename mapping
     is done in compiled code.

3. **Native binary**: `lib/arm64-v8a/libil2cpp.so` (109 MB, AArch64 DYN).
   `.rodata`@0x1071a70, `.text`@0x21ed740, `.data.rel.ro`, `.data`.
   Metadata: `assets/bin/Data/Managed/Metadata/global-metadata.dat` (19.7 MB).

## Sandbox toolchain constraints (why a code patch is not feasible HERE)

- No .NET / mono installed. `sudo apt-get update` -> deb.debian.org unreachable.
- GitHub **release assets** (Il2CppDumper binaries) -> SSL connect error (exit 35);
  redirect host `objects/release-assets.githubusercontent.com` is NOT in the
  allowed egress list (github.com, codeload.github.com, api.github.com,
  registry.npmjs.org, pypi.org, files.pythonhosted.org). Same class of block as
  the CI artifact download.
- `codeload.github.com` DOES work (source tarballs) — but Il2CppDumper source needs
  .NET to run.
- No radare2 / ghidra / IDA. Only `objdump`/`readelf`/`nm` (raw ARM64 disasm).
- pypi has no IL2CPP dumper (only UnityPy, which doesn't parse il2cpp code-reg).

=> Adding a real "Persian" enum entry requires patching compiled ARM64 list-building
code. That needs Il2CppDumper (+.NET) or IDA/Ghidra — none obtainable in this sandbox.
Display names likely come from .NET culture data (ICU) too, so a metadata literal
relabel is unreliable (shared/global literals; picker label may not be a literal).

## Feasible alternatives (no code surgery)

- **A. Overload a shipped language slot** (RELIABLE): replace one pack
  (e.g. `brazilian_portuguese.bytes`) with Persian content. Selecting that language
  shows Persian for the ~203 translated strings (all occupations + daily rewards);
  the rest of that pack stays as-is. Menu label remains the original language.
  Uses the proven-working overlay. Partial-Persian mix, wrong label.
- **B. Always-on TextAsset patch** (feasible): Persian general UI via the existing
  patch pipeline + Vazirmatn font. Does NOT cover occupations/daily-rewards (those
  are only in the cache/binary), and is always-on (no toggle).
- **C. Real binary patch**: requires a machine with IDA/Ghidra + .NET/Il2CppDumper.
  Off-sandbox; I can prepare exact offsets/plan to guide it.

## Artifact locations (rebuild each turn; /tmp is wiped on sandbox reset)

- APK: reassemble `BL_rebuilt_apk/part_0{0,1,2}` -> `/tmp/BL_rebuilt.apk`
  (sha256 f7c5892b7ad96a92637b6dc950320dea717f535468531ed03c585f5ac4b709c2).
- Extract `libil2cpp.so`, `global-metadata.dat` from APK as needed.
- Decoded locale packs: gunzip `assets/cache/*.bytes`.