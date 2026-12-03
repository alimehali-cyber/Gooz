# Why `bitlife_fa_patcher.py` cannot work on BitLife 3.27.0

**Target:** BitLife 3.27.0 (code 1073), `com.candywriter.bitlife`, Unity **6000.3.9f1**, IL2CPP, arm64-v8a, stripped.
**Inputs verified:** `libil2cpp.so` 109,193,280 B (sha256 `963c6ff3…`), `global-metadata.dat` 19,726,488 B (sha256 `f8fbff6c…`, magic `0xFAB11BAF`, version `0x27`), `assets/cache/french.bytes` (gzip-STORED, 143,608 strings).

Every claim below was reproduced against those exact files. Reproduction commands are at the bottom.

---

## Verdict

The script has **four independent, fatal defects**. Any one of them stops it. The first three are code/data bugs. The fourth is strategic: even with all three fixed, the script's core approach **cannot add a Persian entry to the Settings language picker**, because the picker is not a data table of string literals — it is a hardcoded enumeration in compiled ARM64. This was confirmed on-device: injecting translation `.bytes` packs produced **no** Persian picker option.

---

## Defect 1 — `parse_locale_pack` crashes immediately (ValueError)

The script reads the locale-pack header with:

```python
total_len_minus_8, count, bloblen = struct.unpack_from("<xxiHxxxxII", fr_data, 0)
```

The format `<xxiHxxxxII` has `calcsize == 20` and yields **four** values, but the script unpacks into **three** names:

```
struct.unpack_from("<xxiHxxxxII", french.bytes) -> (1360265217, 131, 294112512, 65536)   # 4 values
total_len_minus_8, count, bloblen = ...            # 3 names
# ValueError: too many values to unpack (expected 3)
```

This call lives in `build_french_pack()`, which is the **first** thing `main()` executes. The script dies before it ever opens `libil2cpp.so`. Nothing else matters.

---

## Defect 2 — even with the arity fixed, the header offsets are wrong

The proven-correct little-endian layout of a locale pack (reversed from `french.bytes`) is:

| offset | size | meaning |
|-------:|-----:|---------|
| 0..1   | 2    | `00 00` |
| 2..3   | u16  | `1` |
| 4..7   | u32  | `filesize − 8` |
| 8      | u8   | `0` |
| **9..12** | **u32** | **string count** |
| **13..16** | **u32** | **string-blob length** |
| 17..21 | 5    | `00 01 00 00 00` |

Ground truth for `french.bytes`: **count @ 9 = 143608**, **bloblen @ 13 = 1148877**.

The script's format reads the count from the wrong offset and gets **131**. Every subsequent record offset, string-region start (`sstart = 22 + bloblen + 12`), and tail recomputation is therefore garbage. The script cannot produce a valid pack even if Defect 1 is patched.

---

## Defect 3 — the native patch targets do not exist in the form the script searches for

`patch_libil2cpp()` searches `libil2cpp.so` for **UTF-16LE** byte copies of three strings and replaces them in place:

| string | found in `.so` as UTF-16LE? | found in `.so` at all? | found in metadata? |
|--------|:--:|:--:|:--:|
| `brazilian_portuguese` | ❌ | ❌ (absent from `.so` **and** metadata, every encoding) | ❌ |
| `pt-BR` | ❌ | ✅ **UTF-8** only | ✅ UTF-8 @ `0x2020E5` |
| `Portuguese (Brazil)` | ❌ | ✅ **UTF-8** only | ✅ UTF-8 @ `0x134665` |

Exact offsets (UTF-8, since that is what this build stores):

```
pt-BR                libil2cpp.so @ 0x152B1E8   global-metadata.dat @ 0x2020E5
Portuguese (Brazil)  libil2cpp.so @ 0x152B1EE   global-metadata.dat @ 0x134665
brazilian_portuguese            ABSENT everywhere
```

The script assumes these are `Il2CppString` objects (UTF-16LE with a preceding `int32` length), which is what you see in *some* IL2CPP builds. **This build's literal pool is UTF-8 and NUL-less/sorted**, so the UTF-16LE search returns `-1` for all three. Every `find_and_replace` is a no-op; the script prints `0 patches applied` and writes `libil2cpp.so` back **byte-identical**. The entire "Strategy A" native patch does nothing.

Note also: `brazilian_portuguese` — the cache *filename* — is not present in either file in any encoding. The `<lang>.bytes` name is built at runtime by concatenation, so there is no static filename table to patch (contradicting the script's "GetCacheFileName branch table returns a pre-allocated Il2CppString" model).

---

## Defect 4 — the reshaper shapes almost nothing and reverses word order

The script's `reshape_persian()` uses a hand-rolled table covering **10 of 38** Persian/Arabic base letters:

```
shaped   (10): ا ب پ ت ز ش ک و ی ل
UNshaped (28): ث ج چ ح خ د ذ ر ژ س ص ض ط ظ ع غ ف ق گ م ن ه ي أ إ آ ئ ؤ ة
```

Consequences, reproduced:

```
مدرسه   -> مدرسه    (UNSHAPED — م د ر س ه none are in the table)
دوست    -> دوست     (UNSHAPED)
خانه    -> خانه     (UNSHAPED)
سلام    -> سلام     (UNSHAPED)
می‌روم   -> می‌روم    (UNSHAPED, and the ZWNJ U+200C is not handled)
```

BitLife's renderer performs **no** Arabic-script joining, so unshaped letters display as disjointed forms. Only the 10 covered letters get presentation forms; the other 28 pass through raw.

Two further bugs in the same function:

- **Word-order reversal.** It does `" ".join(reversed(words))`. Example: `من پزشک هستم` ("I am a doctor") → `هستم پزشک من`. The renderer already applies bidi reordering; pre-reversing the words double-reverses and garbles multi-word strings. (The working pipeline in this repo uses `arabic_reshaper` + `shape_fa.py`, which convert letters to presentation forms **without** touching word order.)
- **No style normalization.** No ZWNJ insertion, no Persian-digit conversion (۰-۹), no `«» ، ؟` punctuation — all required by the project's translation style rules.

---

## The strategic defect — why a fixed script *still* cannot add a picker entry

Defects 1-4 are why the script fails as written. The deeper reason it cannot meet the goal:

- The Settings language picker is **not** a data-driven list of strings. It is a hardcoded **enumeration in compiled ARM64 code** inside `libil2cpp.so` (`.text`, vaddr `0x21ED740`, file offset `0x21E9740`; `addr − off = 0x4000`).
- The script's approach is to **relabel an existing string literal** (`Portuguese (Brazil)` → `Persian`). Relabeling a literal does **not** create a new picker row. At best it mislabels Portuguese as Persian.
- The relevant symbols exist only as *identifiers* in metadata (`SetLanguage` @ `0x33509C`, `get_LanguagesAvailable` @ `0x335678`, `SelectLanguage` @ `0x55C97A`, `LanguageToBcp47` @ `0x405F1E`, …), i.e. the language list is constructed/dispatched in native code, not loaded from a patchable table.
- **Device-verified:** an APK with all three `persian*.bytes` locale packs injected shows **no Persian option** in the picker. Data-only patching is conclusively ruled out.

Adding a sixth language therefore requires a **native code patch**: disassemble the picker/enumeration construction in `.text`, locate where the five languages are enumerated, and insert a sixth branch (Persian) that points at a new locale pack + a new display string. That is a reverse-engineering task, not a string-replacement task.

---

## What a correct solution requires

1. **Locale pack (solvable, already proven here).** Build `persian.bytes` by reusing `french.bytes` record IDs (stable 64-bit translation keys shared across languages), substituting **pre-shaped** Persian. The working pipeline is `modding/build_persian_locale_packs.py` + `modding/inject_locale_packs.py`; it produces a valid 143,608-string pack with 119/132 occupation titles translated. This makes Persian text render *once a language is selected* — but does not add the picker entry.
2. **Picker entry (the hard part).** A real ARM64 patch to the language enumeration in `libil2cpp.so`. This needs Il2CppDumper + Ghidra/IDA (or equivalent) to map the C# `LanguagesAvailable` / `SelectLanguage` methods to native code and find a clean insertion point. The sandbox lacks a .NET runtime and Il2CppDumper downloads are blocked, so this is handed off via `modding/prompt_for_binary_patcher_ai.md`.
3. **Reshaping.** Use a real shaping engine (`arabic_reshaper` with `config_for_true_type_font(Vazirmatn-Regular.ttf, ENABLE_LETTERS_LIGATURES)`, wrapped by `modding/translations/shape_fa.py`). Do **not** reverse word order. Do **not** un-shape the output.

---

## Reproduction commands

All offsets/values above were produced by:

```bash
# rebuild inputs (from committed APK parts)
cd BL_rebuilt_apk && sha256sum -c checksums_parts.txt && cat part_00 part_01 part_02 > /tmp/BL_rebuilt.apk

python3 - <<'PY'
import struct, gzip, zipfile
so   = open('/tmp/work/libil2cpp.so','rb').read()
meta = open('/tmp/work/global-metadata.dat','rb').read()
fr   = gzip.decompress(zipfile.ZipFile('/tmp/BL_rebuilt.apk').read('assets/cache/french.bytes'))

# Defect 1 + 2: header struct
print(struct.unpack_from("<xxiHxxxxII", fr, 0))      # 4 values, script wants 3 -> ValueError
print("real count@9 =", struct.unpack_from('<I', fr, 9)[0])   # 143608
print("real bloblen@13 =", struct.unpack_from('<I', fr, 13)[0]) # 1148877

# Defect 3: patch targets (UTF-16LE search fails; UTF-8 succeeds)
for s in ["brazilian_portuguese","pt-BR","Portuguese (Brazil)"]:
    print(s, "SO utf16le:", so.find(s.encode('utf-16le')),
              "SO utf8:", hex(so.find(s.encode())),
              "META utf8:", hex(meta.find(s.encode())))
PY
```

Reshaper defect: feed `reshape_persian` the strings `مدرسه`, `دوست`, `خانه`, `سلام`, `من پزشک هستم` and observe (a) no presentation-form substitution for the 28 uncovered letters and (b) word-order reversal on the multi-word input.
