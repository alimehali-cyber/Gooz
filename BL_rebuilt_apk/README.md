# `BL_rebuilt_apk/` — the reassembled BL.apk (3 parts, joinable byte-exact)

This folder contains the **complete reassembled `BL.apk`** of
**BitLife – Life Simulator 3.27.0 (versionCode 1073**, `com.candywriter.bitlife`**)**:

| Property | Value |
|---|---|
| Full size | 283,917,163 bytes (270.8 MiB) |
| Full SHA-256 | `f7c5892b7ad96a92637b6dc950320dea717f535468531ed03c585f5ac4b709c2` |
| Entries | 3,194 (ZIP) |

## Why 3 parts?

GitHub **hard-blocks any single file larger than 100 MB** in a git commit, and this environment
cannot attach release assets (the `uploads.github.com` endpoint is unreachable from the sandbox).
Git LFS is not installed and cannot be installed here. So the reassembled APK is committed as
three chunks of ~90 MiB each — every chunk is under GitHub's limit, and concatenating them
reproduces the APK **byte-for-byte** (verified by SHA-256 at creation time).

> Note: the 12 `BL_part_*` files in the repo root are the *same APK* split at different
> boundaries (that split was made for Google Drive's 25 MB/part transfer). This folder is the
> literal reassembled artifact in 3 pushable chunks. Both reassemble to the same SHA-256.

## Verify & reassemble (any machine with bash + sha256sum)

```bash
cd BL_rebuilt_apk
sha256sum -c checksums_parts.txt          # ✅ 3/3 parts OK
cat part_00 part_01 part_02 > BL_rebuilt.apk
sha256sum BL_rebuilt.apk
# expected: f7c5892b7ad96a92637b6dc950320dea717f535468531ed03c585f5ac4b709c2
```

## Part checksums

| Part | Bytes | SHA-256 |
|---|---:|---|
| `part_00` | 94,639,055 | `b65ef548c975f058d59fad7ba151d93d93639ca9ad48c5e33aec3905c9f6d881` |
| `part_01` | 94,639,055 | `0710cd448ec66a2227f9d7baa1d30a1e71aa5a800a31d3bd80b6243f776aa21f` |
| `part_02` | 94,639,053 | `8acc7a8b4e1d12641290f539153565f81d0adad9d7d997d17fe086a63ffa6463` |

The full analysis of this APK: [`../BL_apk_full_analysis.md`](../BL_apk_full_analysis.md) and the
[`../analysis/`](../analysis/) output tree.
