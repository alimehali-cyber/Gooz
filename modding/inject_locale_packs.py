#!/usr/bin/env python3
"""Inject assets/cache/*.bytes locale packs into an (UNSIGNED) APK.

Adds every <packs_dir>/*.bytes as assets/cache/<name>.bytes, matching the
compression type of the APK's existing assets/cache entries. Must run BEFORE
signing (adding entries after signing breaks the signature). New entries only;
existing entries are copied byte-exact.

Usage: python3 inject_locale_packs.py <apk_in> <apk_out> <packs_dir>
"""
import os, sys, zipfile


def main():
    if len(sys.argv) < 4:
        print(__doc__); sys.exit(2)
    apk_in, apk_out, packs_dir = sys.argv[1], sys.argv[2], sys.argv[3]
    packs = [fn for fn in sorted(os.listdir(packs_dir)) if fn.endswith('.bytes')]
    if not packs:
        raise SystemExit('no .bytes packs in %s' % packs_dir)

    zin = zipfile.ZipFile(apk_in)
    entries = zin.infolist()
    existing = {e.filename: e for e in entries}
    # match compression of an existing cache entry (they ship gzipped content)
    ctype = zipfile.ZIP_DEFLATED
    for e in entries:
        if e.filename.startswith('assets/cache/') and e.filename.endswith('.bytes'):
            ctype = e.compress_type
            break

    tmp = apk_out + '.tmp'
    added, replaced = [], []
    with zipfile.ZipFile(tmp, 'w') as zout:
        for info in entries:
            zout.writestr(info, zin.read(info.filename))
        for fn in packs:
            name = 'assets/cache/' + fn
            data = open(os.path.join(packs_dir, fn), 'rb').read()
            zi = zipfile.ZipInfo(name, date_time=(1980, 1, 1, 0, 0, 0))
            zi.compress_type = ctype
            zi.external_attr = 0o600 << 16
            if name in existing:
                replaced.append(name)
                # rewrite in place is not possible in a fresh zip; skip the dup
                continue
            zout.writestr(zi, data)
            added.append(name)
    zin.close()
    os.replace(tmp, apk_out)

    z = zipfile.ZipFile(apk_out)
    bad = z.testzip()
    print('injected locale packs: added=%s replaced=%s' % (added, replaced))
    print('output entries=%d testzip=%s size=%d' % (len(z.namelist()), bad, os.path.getsize(apk_out)))
    if bad:
        raise SystemExit('integrity test failed at %s' % bad)


if __name__ == '__main__':
    main()
