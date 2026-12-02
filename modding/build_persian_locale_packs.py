#!/usr/bin/env python3
"""Generate Persian locale packs (assets/cache/*.bytes) for BitLife's NATIVE
language system.

Format reverse-engineered from the shipped french/german/spanish/pt-BR packs
(base, domain_fightclub, domain_daily_rewards). Layout:

  header[0..1]   = 00 00
  header[2..3]   = 01 00
  header[4..7]   = u32(filesize - 8)
  header[8]      = 00
  header[9..12]  = u32 string count
  header[13..16] = u32 blob length
  header[17..21] = 00 01 00 00 00
  blob[0..7]     = u64 count
  blob[8 .. +8n] = n * 8-byte records   <-- LANGUAGE-INDEPENDENT stable string
                    IDs (high-entropy, all distinct, identical bytes across fr/
                    de/es/pt). record[i] pairs POSITIONALLY with string i.
  blob tail (5B) = u32(string_bytes + 4*count + 13) + 00
  unit[12]       = u32(1) + u32(count) + u32(0)
  strings        = count * (u32 len + utf8 bytes); len may be 0 (empty)

There is NO embedded language id (headers identical across languages), so the
game keys a language off the FILENAME.

Strategy:
  - domain_daily_rewards: fully translate (real Persian, source-list order).
  - base (main) pack: translate ONLY the occupation strings, matched by SOURCE
    French string (the record IDs are stable keys, so a French source string
    maps to the same record across languages). All other strings stay French.
    The string region is rebuilt with the same count and records, so the pack
    stays structurally valid; untranslated strings simply remain French.
  - domain_fightclub: verbatim French copy (placeholder content).
"""
import os, sys, json, gzip, struct, zipfile

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), 'translations'))
import shape_fa  # contextual Persian shaping (vendored arabic_reshaper, MIT)


def parse_pack(raw):
    """Return (cnt, records, strings) from a gunzipped locale pack."""
    cnt = struct.unpack_from('<I', raw, 9)[0]
    bloblen = struct.unpack_from('<I', raw, 13)[0]
    blob = raw[22:22 + bloblen]
    records = [blob[8 + i * 8: 8 + i * 8 + 8] for i in range(cnt)]
    sstart = 22 + bloblen + 12
    strings = []
    o = sstart
    while o + 4 <= len(raw):
        ln = struct.unpack_from('<I', raw, o)[0]
        o += 4
        if ln == 0:
            strings.append('')
            continue
        strings.append(raw[o:o + ln].decode('utf-8', 'replace'))
        o += ln
    return cnt, records, strings


def build_pack(cnt, records, strings):
    """Rebuild a locale pack from (count, records, list-of-strings).
    `records` is the raw concatenated record bytes (cnt*8 bytes)."""
    if isinstance(records, (bytes, bytearray)):
        rec_blob = bytes(records)
    else:
        rec_blob = b''.join(records)
    shaped = [shape_fa.shape(s) for s in strings]
    enc = [s.encode('utf-8') for s in shaped]
    stringbytes = sum(len(e) for e in enc)
    tail_val = stringbytes + 4 * cnt + 13

    blob = struct.pack('<Q', cnt)
    blob += rec_blob
    blob += struct.pack('<I', tail_val) + b'\x00'
    unit = struct.pack('<I', 1) + struct.pack('<I', cnt) + struct.pack('<I', 0)
    body = b''.join(struct.pack('<I', len(e)) + e for e in enc)
    filesize = 22 + len(blob) + 12 + len(body)
    header = (b'\x00\x00\x01\x00' + struct.pack('<I', filesize - 8) + b'\x00'
              + struct.pack('<I', cnt) + struct.pack('<I', len(blob))
              + b'\x00\x01\x00\x00\x00')
    return header + blob + unit + body


def build_ordered_pack(fr_raw, fa_list):
    """Daily-rewards style: records copied verbatim, strings replaced 1:1."""
    cnt = struct.unpack_from('<I', fr_raw, 9)[0]
    if cnt != len(fa_list):
        raise SystemExit('count %d != %d translations' % (cnt, len(fa_list)))
    bloblen = struct.unpack_from('<I', fr_raw, 13)[0]
    records = fr_raw[22:22 + bloblen][8:8 + cnt * 8]
    return build_pack(cnt, records, fa_list)


def translate_main_pack(fr_raw, occ_map):
    """Translate only occupation strings (by exact French source), keep rest."""
    cnt, records, strings = parse_pack(fr_raw)
    # Build record->persian from the occupation map (first index wins for dupes).
    rec_to_fa = {}
    for src, fa in occ_map.items():
        for i, s in enumerate(strings):
            if s == src and i < cnt:
                rec_to_fa[records[i]] = fa
                break
    out = []
    matched = 0
    for i, s in enumerate(strings):
        rec = records[i] if i < cnt else None
        if rec in rec_to_fa:
            out.append(rec_to_fa[rec])
            matched += 1
        else:
            out.append(s)  # keep French verbatim
    return build_pack(cnt, records, out), matched, cnt


def main():
    if len(sys.argv) < 4:
        print(__doc__); sys.exit(2)
    apk, daily_json, out_dir = sys.argv[1], sys.argv[2], sys.argv[3]
    occ_json = os.path.join(os.path.dirname(os.path.abspath(__file__)),
                            'translations', 'occupation_fa.json')
    os.makedirs(out_dir, exist_ok=True)
    z = zipfile.ZipFile(apk)

    # 1) domain_daily_rewards: real Persian (translated + shaped), ordered.
    fr_dr = gzip.decompress(z.read('assets/cache/domain_daily_rewards_french.bytes'))
    fa = json.load(open(daily_json, encoding='utf-8'))
    pers_dr = build_ordered_pack(fr_dr, fa)
    p = os.path.join(out_dir, 'domain_daily_rewards_persian.bytes')
    open(p, 'wb').write(gzip.compress(pers_dr))
    print('wrote %-42s plain=%d gzip=%d' % ('domain_daily_rewards_persian.bytes', len(pers_dr), os.path.getsize(p)))

    # 2) base (main) pack: translate occupation strings, rest French.
    fr_main = gzip.decompress(z.read('assets/cache/french.bytes'))
    occ_map = json.load(open(occ_json, encoding='utf-8'))
    occ_map = {k: v for k, v in occ_map.items() if not k.startswith('_')}
    pers_main, matched, cnt = translate_main_pack(fr_main, occ_map)
    p = os.path.join(out_dir, 'persian.bytes')
    open(p, 'wb').write(gzip.compress(pers_main))
    print('wrote %-42s plain=%d gzip=%d  (occupation strings translated: %d, catalog: %d, total strings: %d)'
          % ('persian.bytes', len(pers_main), os.path.getsize(p), matched, len(occ_map), cnt))

    # 3) fightclub: verbatim French copy (placeholder content).
    src, dst = 'domain_fightclub_french.bytes', 'domain_fightclub_persian.bytes'
    data = z.read('assets/cache/' + src)
    o = os.path.join(out_dir, dst)
    open(o, 'wb').write(data)
    print('copied   %-42s bytes=%d' % (dst, len(data)))


if __name__ == '__main__':
    main()