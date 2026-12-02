# `analysis/` — Complete analysis & decompilation output for `BL.apk`

Everything produced by the REA analysis pipeline for the reassembled **BL.apk**
(BitLife – Life Simulator **3.27.0**, versionCode **1073**, `com.candywriter.bitlife`).

- **APK SHA-256:** `f7c5892b7ad96a92637b6dc950320dea717f535468531ed03c585f5ac4b709c2`
- **APK size:** 283,917,163 bytes · 3,194 entries
- **Full narrative report:** [`../BL_apk_full_analysis.md`](../BL_apk_full_analysis.md) (start there)
- **The reassembled APK itself:** attached to the GitHub **Release** `bl-rebuilt-apk` on this repo
  (GitHub hard-blocks single files > 100 MB in git; the APK is 270.8 MB, so it lives as a release
  asset). It is byte-identical to `cat BL_part_00 … BL_part_11` from the repo root — verify with:
  ```bash
  cat BL_part_* > BL.apk && sha256sum BL.apk
  # f7c5892b7ad96a92637b6dc950320dea717f535468531ed03c585f5ac4b709c2  BL.apk
  ```

## What's in each folder

| Path | Contents |
|---|---|
| `catalog.csv` | **Index of every one of the 3,194 APK entries**: path, size, compressed size, CRC32, SHA-256 |
| `manifest_decoded.xml` | AndroidManifest.xml decoded from binary AXML to readable XML |
| `rea/` | REA 6.7.0 evidence JSONs: `rea_inspect_artifact.json` (artifact graph), `rea_extract_artifact.json` (extraction record), `rea_flutter_build.json` (Flutter check → negative) |
| `inventory/` | `all_classes.txt` (all **87,709** DEX class names, `dexfile|Class;` format), `dex_inventory.json`, `package_histogram.json`, `dex_header_stats.json` (87,709 classes / 676,190 methods / 334,809 fields across 15 DEX files) |
| `il2cpp/` | `il2cpp_strings.txt` (**215,823** unique strings from `global-metadata.dat`), `global-metadata.dat` itself (19.7 MB, magic `0xFAB11BAF` v39), `boot.config`, `ScriptingAssemblies.json` (173 assemblies), `RuntimeInitializeOnLoads.json`, `unity_app_guid`, `UnityServicesProjectConfiguration.json`, `app-update.properties`, `age-signals.properties` |
| `libs/` | `native_libs.csv` + `native_libs_list.txt` — the 29 arm64 `.so` libraries with SONAME + DT_NEEDED (the `.so` binaries themselves are NOT committed: they are byte-identical copies of the APK's `lib/arm64-v8a/` contents, and `libil2cpp.so` at 109 MB exceeds GitHub's 100 MB file limit) |
| `small/` | Every APK entry ≤ 300 KB extracted verbatim (3,145 files, 24 MB): all `res/` XML + small PNGs, `META-INF/` signing block (`ANDROID.RSA`), kotlin/graphql support files, properties, HTML/JS ad bridges, etc. |
| `decompiled/` | **Decompiled Java sources** (androguard DAD decompiler): one folder per DEX file, package-structured `.java` files + per-DEX `summary_*.json` + `progress.log`. Targets: all Candywriter/Unity-player/PairIP classes, all classes of small DEXes, plus top-package representatives of every large DEX |
| `game_content/cache_decompressed/` | The 12 `assets/cache/*.bytes` localization files (pt-BR/fr/de/es + domain tables) with the gzip outer layer peeled. ⚠️ Inner payload is high-entropy (keyed cipher/serialized) — the key is not in the APK |
| `unity/text/` | **All 1,190 non-empty TextAssets from the Unity bundles** (`data.unity3d` + `datapack.unity3d` + default resources): **191 plain-text game database files (30 MB)** — Designer scenario CSVs, serialized character templates (`male*/female*`), master-tag tables, emoji lookups — plus **999 `*-enc` assets** (base64 outer layer, encrypted inner layer, 14.3 MB). Names are prefixed `data__` / `datapack__` / `default__` |
| `unity/textasset_stats.json` | TextAsset extraction statistics |

## What is deliberately NOT committed (and why nothing is lost)

| Excluded | Size | Why it's safe |
|---|---:|---|
| Extracted textures/sprites (PNG) | ~770 MB / 17,210 files | Byte-recoverable from `datapack.unity3d` + `data.unity3d`, which are inside the APK (repo parts + release asset). `catalog.csv` lists every source entry with its SHA-256 |
| Raw native `.so` binaries | ~156 MB | Byte-identical to `lib/arm64-v8a/` inside the APK; `libil2cpp.so` (109 MB) exceeds GitHub's 100 MB per-file limit. `libs/native_libs.csv` has the full metadata |
| Raw `.dex` files | ~112 MB | Byte-identical to the APK's DEX entries; `decompiled/` contains their human-readable form; `inventory/all_classes.txt` names all 87,709 classes |
| Full REA extraction tree | 453 MB | Is simply the APK unzipped (all 3,194 files); `catalog.csv` is its complete index |

## Regenerating everything from scratch

```bash
# 1. Reassemble the APK (repo root)
cat BL_part_* > /tmp/BL_rebuilt.apk
sha256sum /tmp/BL_rebuilt.apk  # must equal f7c5892b…ac4b709c2

# 2. Tooling
npm i -g rea-agents --engine-strict=false
python3 -m venv /tmp/venv && /tmp/venv/bin/pip install androguard==4.1.4 UnityPy

# 3. REA evidence
rea inspect-artifact /tmp/BL_rebuilt.apk --format json > rea_inspect_artifact.json
rea identify-flutter-build /tmp/BL_rebuilt.apk --format json > rea_flutter_build.json
rea extract-artifact /tmp/BL_rebuilt.apk --format json > rea_extract_artifact.json

# 4. Catalog / manifest / IL2CPP strings / caches / native libs
#    -> pure-Python zipfile passes (see scripts embedded in BL_apk_full_analysis.md §14)
#    -> manifest: androguard AXMLPrinter; strings: regex over global-metadata.dat;
#       caches: gzip.decompress; libs: readelf -d

# 5. DEX decompilation (one process per DEX to stay under RAM)
#    androguard AnalyzeDex + DvClass(...).get_source()  -> .java per class

# 6. Unity TextAssets
#    UnityPy.load('datapack.unity3d') -> objects type TextAsset -> m_Script (str!) -> .txt
```
