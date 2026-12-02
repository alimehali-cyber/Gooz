#!/usr/bin/env python3
"""
apply_patches.py — apply content + font patches to the reassembled BL.apk.

Usage: python3 apply_patches.py <input.apk> <output.apk> [patches_dir]

Text patches: for every file `patches_dir/<bundle>__<AssetName>.txt`:
  1. extract `<bundle>` (data.unity3d | datapack.unity3d) from the APK
  2. find the TextAsset whose m_Name == <AssetName>
  3. replace its m_Script with the patch file's UTF-8 content (obj.save_typetree write-back)

Font patches: every dynamic Font asset listed in FONT_SWAPS gets its embedded
TTF (m_FontData) replaced with the Vazirmatn TTF from modding/fonts/, so the
game can render Persian/Arabic-script glyphs (the stock fonts have none).

Then the bundle is re-saved (pack='original'), verified (object counts, patched
content, font bytes), and the APK repacked: all entries copied byte-exact
except patched bundles; old v1 signature files are dropped so the workflow's
apksigner step can re-sign.

Writes <output>.CHANGES.json next to the output with a full manifest.
Exit code != 0 on any failure (loud, no silent skips).
"""
import sys, os, io, json, time, zipfile, hashlib, collections

BUNDLE_ENTRY = {
    'data': 'assets/bin/Data/data.unity3d',
    'datapack': 'assets/bin/Data/datapack.unity3d',
}
SIG_SUFFIXES = ('.rsa', '.sf', '.mf', '.dsa', '.ec')

# font asset name -> replacement TTF (file in modding/fonts/)
FONT_SWAPS = {
    'data': [
        ('Molot', 'Vazirmatn-Bold.ttf'),            # display face
        ('GenR102', 'Vazirmatn-Regular.ttf'),       # main UI body face
        ('Overpass-VariableFont_wght', 'Vazirmatn-Regular.ttf'),
        ('LiberationSans', 'Vazirmatn-Regular.ttf'),  # engine default
    ],
    'datapack': [
        ('PressStart2P-Regular', 'Vazirmatn-Bold.ttf'),  # pixel/deco face
        ('Zapfino', 'Vazirmatn-Regular.ttf'),            # script/deco face
        ('Courier Regular', 'Vazirmatn-Regular.ttf'),    # mono face
    ],
}

def log(*a):
    print(time.strftime('%H:%M:%S'), *a, flush=True)

def sha256_bytes(b):
    return hashlib.sha256(b).hexdigest()

def main():
    if len(sys.argv) < 3:
        print(__doc__); sys.exit(2)
    src_apk, out_apk = sys.argv[1], sys.argv[2]
    here = os.path.dirname(os.path.abspath(__file__))
    patches_dir = sys.argv[3] if len(sys.argv) > 3 else os.path.join(here, 'patches')
    fonts_dir = os.path.join(here, 'fonts')

    import UnityPy  # deferred so --help works without UnityPy

    patches = []
    for fn in sorted(os.listdir(patches_dir)):
        if not fn.endswith('.txt') or '__' not in fn:
            continue
        bundle_tag, asset = fn[:-4].split('__', 1)
        if bundle_tag not in BUNDLE_ENTRY:
            raise SystemExit('unknown bundle tag in patch %r (expected one of %s)' % (fn, list(BUNDLE_ENTRY)))
        with open(os.path.join(patches_dir, fn), 'rb') as f:
            content = f.read().decode('utf-8')
        patches.append(dict(tag=bundle_tag, asset=asset, file=fn, content=content))
    log('text patches: %d | font swaps: %d bundles' % (len(patches), len(FONT_SWAPS)))
    for p in patches:
        log('  [%s] %s (%d chars)' % (p['tag'], p['asset'], len(p['content'])))

    zin = zipfile.ZipFile(src_apk)
    entries = zin.infolist()
    log('input APK entries: %d' % len(entries))
    src_sha = sha256_bytes(open(src_apk, 'rb').read())
    log('input sha256: %s' % src_sha)

    work_bundles = sorted(set([p['tag'] for p in patches]) | set(FONT_SWAPS.keys()))
    patched_bundles = {}
    changes = []
    font_changes = []
    for tag in work_bundles:
        entry_name = BUNDLE_ENTRY[tag]
        raw = zin.read(entry_name)
        log('bundle %s: %d bytes' % (tag, len(raw)))
        env = UnityPy.load(io.BytesIO(raw))
        counts_before = collections.Counter(o.type.name for o in env.objects)

        # ---- text patches ----
        tag_patches = [x for x in patches if x['tag'] == tag]
        name_of = {}
        by_name = {}
        if tag_patches:
            for obj in env.objects:
                if obj.type.name != 'TextAsset':
                    continue
                try:
                    d = obj.read()
                    nm = str(d.m_Name).strip()
                    name_of[obj.path_id] = nm
                    by_name.setdefault(nm, []).append(obj)
                except Exception:
                    pass
            for p in tag_patches:
                cands = by_name.get(p['asset'])
                if not cands:
                    near = [k for k in by_name if p['asset'].split('.')[0].lower() in k.lower()][:5]
                    raise SystemExit('TextAsset %r not found in bundle %s (near matches: %s)' % (p['asset'], tag, near))
                obj = cands[0]
                d = obj.read()
                old = d.m_Script if isinstance(d.m_Script, str) else (d.m_Script or b'').decode('utf-8', 'surrogateescape')
                d.m_Script = p['content']
                obj.save_typetree(d)
                changes.append(dict(bundle=tag, asset=p['asset'], patch_file=p['file'],
                                    old_chars=len(old), new_chars=len(p['content'])))
                log('  patched %r: %d -> %d chars' % (p['asset'], len(old), len(p['content'])))

        # ---- font swaps ----
        font_swaps = FONT_SWAPS.get(tag, [])
        font_by_name = {}
        if font_swaps:
            for obj in env.objects:
                if obj.type.name != 'Font':
                    continue
                try:
                    font_by_name[str(obj.read().m_Name)] = obj
                except Exception:
                    pass
            for fname, ttf in font_swaps:
                obj = font_by_name.get(fname)
                if obj is None:
                    raise SystemExit('Font %r not found in bundle %s (have: %s)' % (fname, tag, sorted(font_by_name)))
                ttf_path = os.path.join(fonts_dir, ttf)
                ttf_bytes = open(ttf_path, 'rb').read()
                d = obj.read()
                old_len = len(d.m_FontData or [])
                d.m_FontData = list(ttf_bytes)
                obj.save_typetree(d)
                font_changes.append(dict(bundle=tag, font=fname, ttf=ttf, old_blob=old_len, new_blob=len(ttf_bytes)))
                log('  font %r: %d -> %d bytes (%s)' % (fname, old_len, len(ttf_bytes), ttf))

        for f in env.files.values():
            f.mark_changed()
        outdir = '/tmp/_patched_bundles_' + tag
        os.makedirs(outdir, exist_ok=True)
        env.save(pack='original', out_path=outdir)
        wrote = [os.path.join(outdir, x) for x in os.listdir(outdir)]
        if len(wrote) != 1:
            raise SystemExit('bundle %s: expected 1 saved file, got %s' % (tag, wrote))
        new_raw = open(wrote[0], 'rb').read()

        # ---- verify ----
        env2 = UnityPy.load(io.BytesIO(new_raw))
        counts_after = collections.Counter(o.type.name for o in env2.objects)
        if counts_after != counts_before:
            diff = {k: (counts_before.get(k, 0), counts_after.get(k, 0)) for k in set(counts_before) | set(counts_after) if counts_before.get(k, 0) != counts_after.get(k, 0)}
            raise SystemExit('bundle %s object count changed after patch: %s' % (tag, diff))
        for p in tag_patches:
            pids = [pid for pid, nm in name_of.items() if nm == p['asset']]
            ok = False
            for pid in pids:
                o2 = next(o for o in env2.objects if o.path_id == pid and o.type.name == 'TextAsset')
                s2 = o2.read().m_Script
                s2 = s2 if isinstance(s2, str) else (s2 or b'').decode('utf-8', 'surrogateescape')
                if s2 == p['content']:
                    ok = True
            if not ok:
                raise SystemExit('patched content verification FAILED for %r (path_ids=%s)' % (p['asset'], pids))
        for fname, ttf in font_swaps:
            ttf_bytes = open(os.path.join(fonts_dir, ttf), 'rb').read()
            ok = False
            for o2 in env2.objects:
                if o2.type.name == 'Font' and str(o2.read().m_Name) == fname:
                    if bytes(o2.read().m_FontData) == ttf_bytes:
                        ok = True
                    break
            if not ok:
                raise SystemExit('font swap verification FAILED for %r' % fname)
        patched_bundles[entry_name] = new_raw
        log('bundle %s repacked: %d -> %d bytes, objects %d OK' % (tag, len(raw), len(new_raw), sum(counts_after.values())))

    # ---- repack APK ----
    dropped = []
    tmp_out = out_apk + '.tmp'
    with zipfile.ZipFile(tmp_out, 'w') as zout:
        for info in entries:
            name = info.filename
            low = name.lower()
            if low.startswith('meta-inf/') and low.endswith(SIG_SUFFIXES) and low.count('/') == 1:
                dropped.append(name)
                continue
            if name in patched_bundles:
                data = patched_bundles[name]
                ni = zipfile.ZipInfo(name, date_time=info.date_time)
                ni.compress_type = info.compress_type
                ni.external_attr = info.external_attr
                zout.writestr(ni, data)
            else:
                zout.writestr(info, zin.read(name))
    zin.close()
    os.replace(tmp_out, out_apk)

    z = zipfile.ZipFile(out_apk)
    bad = z.testzip()
    n = len(z.namelist())
    out_sha = sha256_bytes(open(out_apk, 'rb').read())
    log('output APK: %d entries (dropped %d sig files), testzip=%s' % (n, len(dropped), bad))
    log('output sha256 (UNSIGNED): %s  size=%d' % (out_sha, os.path.getsize(out_apk)))
    if bad:
        raise SystemExit('repacked APK failed integrity test at %s' % bad)

    manifest = dict(
        input_apk=dict(path=src_apk, sha256=src_sha, entries=len(entries)),
        output_apk=dict(path=out_apk, sha256_unsigned=out_sha, entries=n, size=os.path.getsize(out_apk)),
        patches=changes, font_swaps=font_changes, dropped_signature_files=dropped,
        note='output is UNSIGNED; sign with modding/signing/testkey_pkcs8.pem + testkey.x509.pem (AOSP testkey, same cert as original)',
    )
    with open(out_apk + '.CHANGES.json', 'w') as f:
        json.dump(manifest, f, indent=1)
    log('CHANGES manifest: %s.CHANGES.json' % out_apk)
    log('APPLY PATCHES DONE')

if __name__ == '__main__':
    main()
