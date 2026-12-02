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
