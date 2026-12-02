# BL APK content-modding pipeline

End-to-end pipeline that takes the reassembled original `BL.apk` (BitLife 3.27.0,
`com.candywriter.bitlife`), applies text/content patches to the Unity asset bundle,
repairs the APK container, and re-signs it with the **same AOSP testkey certificate
the original APK was signed with** — so the result can replace the original
sideloaded install (a Play-Store-style update is not possible; the app must be
sideloaded or installed over the existing sideloaded copy).

## How it works

```
BL_rebuilt_apk/part_00..02  ──cat──▶  BL_rebuilt.apk (sha256 f7c5892b…ac4b709c2, verified)
                                            │
                        modding/apply_patches.py
                                            │  UnityPy loads assets/bin/Data/datapack.unity3d,
                                            │  finds each TextAsset by name, replaces m_Script
                                            │  with the patch file's UTF-8 content
                                            │  (obj.save_typetree write-back), re-saves the
                                            │  bundle with pack='original', verifies object
                                            │  counts + patched content, then repacks the APK
                                            │  (all entries byte-exact except patched bundles;
                                            │  old META-INF v1 signature files dropped)
                                            ▼
                                   BL_patched_unsigned.apk (+ .CHANGES.json manifest)
                                            │
                        zipalign -f -p 4    ▼
                                   BL_patched_aligned.apk
                                            │
                        apksigner sign (modding/signing/testkey_pkcs8.pem + testkey.x509.pem)
                                            ▼
                                   BL_patched_signed.apk   ← GitHub Actions artifact
```

The whole pipeline runs in **`.github/workflows/build-apk.yml`** (triggered by
`workflow_dispatch` or by pushes touching `modding/**`, `BL_rebuilt_apk/**`, or the
workflow itself). The signed APK + `CHANGES.json` manifest are uploaded as the
`BL_patched_signed_apk` artifact on the run page.

## Adding a content change

1. Pick a target from the **plain (non-`-enc`) game-DB TextAssets** — the inventory is
   in `analysis/unity/text/` (191 plain files, e.g. scenario CSVs, name lists, JSON
   config). Names in the extracted files look like `datapack__<AssetName>.txt`.
2. Create the patch file `modding/patches/datapack__<AssetName>.txt` containing the
   **full new content** of that TextAsset (UTF-8). It replaces the original wholesale —
   start from the extracted original (`analysis/unity/text/datapack__<AssetName>.txt`)
   and edit it.
3. Commit + push. The workflow builds automatically; download
   `BL_patched_signed_apk` from the run page.

Bundle tags: `datapack` → `assets/bin/Data/datapack.unity3d` (the game content bundle),
`data` → `assets/bin/Data/data.unity3d`, `default` → `assets/bin/Data/Resources/unity default resources`.

## What can / cannot be changed

| Editable | Not editable |
|---|---|
| 191 plain TextAssets in `datapack.unity3d` (game-DB CSV/JSON: scenarios, names, character data, UI strings) | Game logic / money / stats — compiled ARM64 machine code in `libil2cpp.so` |
| Manifest labels, icons, version (Android shell) | `*-enc` TextAssets (encrypted payloads, no key) |
| Images / audio in the bundle (fiddly, binary re-encode) | `assets/cache/*.bytes` localization payloads (encrypted inner layers) |

## Persian (RTL) rendering — font swap

The stock game bundles only Latin/Cyrillic fonts (Molot, GenR102, Overpass,
LiberationSans, PressStart2P, Zapfino, Courier), so Persian/Arabic-script text
would render as tofu. All seven are **dynamic Unity fonts** (runtime-rasterized
from the TTF blob embedded in each `Font` asset's `m_FontData`), and
`apply_patches.py` replaces that blob with **Vazirmatn** (SIL OFL, full Persian
coverage incl. presentation forms, Persian digits, ZWNJ —
`modding/fonts/`, fetched from the `ali2000hos/persian-writing` skill repo):

| font asset | role | replacement |
|---|---|---|
| GenR102 | main UI body | Vazirmatn-Regular |
| Overpass-VariableFont_wght | body | Vazirmatn-Regular |
| LiberationSans | engine default | Vazirmatn-Regular |
| Molot | display face | Vazirmatn-Bold |
| PressStart2P-Regular | pixel/deco | Vazirmatn-Bold |
| Zapfino | script/deco | Vazirmatn-Regular |
| Courier Regular | mono | Vazirmatn-Regular |

Caveat: the bundles also contain TextMeshPro **SDF atlas** textures
(baked glyph bitmaps for AvenirNext/Molot/GenR102/…). If any screen renders
through TMP's baked atlases instead of the legacy dynamic fonts, that screen
will still lack Persian glyphs until its atlas is regenerated — a device test
of a font-swapped build reveals which screens those are.

## Translation pipeline (English → Persian)

Game content lives in the 191 plain (non-`-enc`) TextAssets: 83 scenario CSVs
(`Title/Body/Choice*_Text/LogEntryLine*/ConfirmationString` columns), 45 other
CSVs (`tag_value`, `follow_up_*`, `narrative` …), 51 JSON content lists.
Cataloged unique user-visible strings: ~21.7k (~3.5 M chars).

Workflow per change batch:
1. `modding/extract_strings.py` builds/refreshes the unique-string catalog.
2. Translations (following the `ali2000hos/persian-writing` skill: ZWNJ
   نیم‌فاصله, Persian ی/ک, Persian digits in prose, «» quotes, colloquial
   register, no em-dashes) are stored as `source → فارسی` pairs in
   `modding/translations/fa.json`.
3. `modding/apply_translations.py` rewrites each target TextAsset in place
   (CSV via dialect-preserving re-serialization verified byte-identical on the
   untranslated pass; JSON via structure-preserving rewrite), preserving all
   `<br>`, `<token>`, `<A/B/C>` variant, `[Tag]` and `{0}` markup, and writes
   `modding/patches/datapack__<Asset>.txt` files.
4. Commit + push → the workflow builds the APK artifact.

## Signing

`modding/signing/` holds the **public** AOSP platform testkey
(`testkey.x509.pem` + `testkey.pk8` + PKCS#8 conversion `testkey_pkcs8.pem`), fetched
from `aosp-mirror/platform_build`. Its certificate is byte-identical to the one in the
original APK's `META-INF/ANDROID.RSA` (SHA-256 fingerprint
`A4:0D:A8:0A:59:D1:70:CA:A9:50:CF:15:C1:8C:45:4D:47:A3:9B:26:98:9D:8B:64:0E:CD:74:5B:A7:1B:F5:DC`),
so the signed output carries the **same signature** as the original. This is the
standard Android test key, public in every AOSP mirror — nothing secret is committed.

## Local run (requires Java + Android build-tools for signing; CI does it all)

```bash
cat BL_rebuilt_apk/part_00 BL_rebuilt_apk/part_01 BL_rebuilt_apk/part_02 > /tmp/BL_rebuilt.apk
pip install -r modding/requirements.txt
python modding/apply_patches.py /tmp/BL_rebuilt.apk /tmp/BL_patched_unsigned.apk modding/patches
zipalign -f -p 4 /tmp/BL_patched_unsigned.apk /tmp/aligned.apk
apksigner sign --key modding/signing/testkey_pkcs8.pem --cert modding/signing/testkey.x509.pem \
  --out /tmp/BL_patched_signed.apk /tmp/aligned.apk
apksigner verify --print-certs /tmp/BL_patched_signed.apk
```
