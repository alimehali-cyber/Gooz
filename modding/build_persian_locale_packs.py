#!/usr/bin/env python3
"""Generate Persian locale packs (assets/cache/*.bytes) for BitLife's NATIVE
language system.

Format reverse-engineered from the shipped french/german/spanish/pt-BR packs
(base, domain_fightclub, domain_daily_rewards). All three domains share one
layout:

  header[0..1]   = 00 00
  header[2..3]   = 01 00
  header[4..7]   = u32(filesize - 8)
  header[8]      = 00
  header[9..12]  = u32 string count
  header[13..16] = u32 blob length
  header[17..21] = 00 01 00 00 00
  blob[0..7]     = u64 count
  blob[8 .. +8n] = n * 8-byte records   <-- LANGUAGE-INDEPENDENT. Identical
                    bytes across fr/de/es/pt even though their string regions
                    differ in length, so the records are string IDs paired
                    POSITIONALLY with the string region (record[i] <-> string
                    i). A new language copies them verbatim.
  blob tail (5B) = u32(string_bytes + 4*count + 13) + 00
  unit[12]       = u32(1) + u32(count) + u32(0)
  strings        = count * (u32 len + utf8 bytes); len may be 0 (empty)

There is NO embedded language id (headers are identical across languages), so
the game keys a language off the FILENAME. If it enumerates
StreamingAssets/cache/*.bytes, dropping in persian*.bytes registers Persian.

POC strategy: fully translate domain_daily_rewards (84 strings, real Persian)
and copy the french base + fightclub packs verbatim (valid placeholder content)
so the language registers in every domain the game knows about.
"""
import os, sys, json, gzip, struct, zipfile

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), 'translations'))
import shape_fa  # contextual Persian shaping (vendored arabic_reshaper, MIT)


def build_daily_rewards_persian(fr_raw, fa_list):
    cnt = struct.unpack_from('<I', fr_raw, 9)[0]
    bloblen = struct.unpack_from('<I', fr_raw, 13)[0]
    if cnt != len(fa_list):
        raise SystemExit('count %d != %d translations' % (cnt, len(fa_list)))
    fr_blob = fr_raw[22:22 + bloblen]
    records = fr_blob[8:8 + cnt * 8]          # language-independent -> copy

    shaped = [shape_fa.shape(s) for s in fa_list]
    enc = [s.encode('utf-8') for s in shaped]
    stringbytes = sum(len(e) for e in enc)
    tail_val = stringbytes + 4 * cnt + 13      # exact fit on fr/de/es/pt

    blob = struct.pack('<Q', cnt) + records + struct.pack('<I', tail_val) + b'\x00'
    if len(blob) != bloblen:
        raise SystemExit('blob %d != bloblen %d' % (len(blob), bloblen))
    unit = struct.pack('<I', 1) + struct.pack('<I', cnt) + struct.pack('<I', 0)
    body = b''.join(struct.pack('<I', len(e)) + e for e in enc)
    filesize = 22 + bloblen + 12 + len(body)
    header = (b'\x00\x00\x01\x00' + struct.pack('<I', filesize - 8) + b'\x00'
              + struct.pack('<I', cnt) + struct.pack('<I', bloblen)
              + b'\x00\x01\x00\x00\x00')
    return header + blob + unit + body


def main():
    if len(sys.argv) < 4:
        print(__doc__); sys.exit(2)
    apk, fa_json, out_dir = sys.argv[1], sys.argv[2], sys.argv[3]
    os.makedirs(out_dir, exist_ok=True)
    z = zipfile.ZipFile(apk)

    # 1) domain_daily_rewards: real Persian (translated + shaped)
    fr_dr = gzip.decompress(z.read('assets/cache/domain_daily_rewards_french.bytes'))
    fa = json.load(open(fa_json, encoding='utf-8'))
    pers_dr = build_daily_rewards_persian(fr_dr, fa)
    p = os.path.join(out_dir, 'domain_daily_rewards_persian.bytes')
    open(p, 'wb').write(gzip.compress(pers_dr))
    print('wrote %-42s plain=%d gzip=%d' % ('domain_daily_rewards_persian.bytes', len(pers_dr), os.path.getsize(p)))

    # 2) base + fightclub: verbatim copies of french (placeholder content)
    for src, dst in [('french.bytes', 'persian.bytes'),
                     ('domain_fightclub_french.bytes', 'domain_fightclub_persian.bytes')]:
        data = z.read('assets/cache/' + src)
        o = os.path.join(out_dir, dst)
        open(o, 'wb').write(data)
        print('copied   %-42s bytes=%d' % (dst, len(data)))


if __name__ == '__main__':
    main()
