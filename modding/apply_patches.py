#!/usr/bin/env python3
"""
apply_patches.py — apply content patches to the reassembled BL.apk.

Usage: python3 apply_patches.py <input.apk> <output.apk> [patches_dir]

For every file `modding/patches/<bundle>__<AssetName>.txt`:
  1. extract `<bundle>` (data.unity3d | datapack.unity3d | unity default resources) from the APK
  2. find the TextAsset whose m_Name == <AssetName>
  3. replace its m_Script with the patch file's UTF-8 content (obj.save_typetree write-back)
  4. re-save the bundle (pack='original'), verify object counts + patched content
  5. repack the APK: all entries copied byte-exact except patched bundles;
     old v1 signature files (META-INF/*.RSA|.SF|.MF|.DSA|.EC) are dropped so the
     APK can be re-signed by the workflow's apksigner step.

Writes <output>.CHANGES.json next to the output with a full manifest.
Exit code != 0 on any failure (loud, no silent skips).
"""
import sys, os, io, json, time, zipfile, hashlib, collections

BUNDLE_ENTRY = {
    'data': 'assets/bin/Data/data.unity3d',
    'datapack': 'assets/bin/Data/datapack.unity3d',
    'default': 'assets/bin/Data/Resources/unity default resources',
}
SIG_SUFFIXES = ('.rsa', '.sf', '.mf', '.dsa', '.ec')

def log(*a):
    print(time.strftime('%H:%M:%S'), *a, flush=True)

def sha256_bytes(b):
    return hashlib.sha256(b).hexdigest()

def main():
    if len(sys.argv) < 3:
        print(__doc__); sys.exit(2)
    src_apk, out_apk = sys.argv[1], sys.argv[2]
    patches_dir = sys.argv[3] if len(sys.argv) > 3 else os.path.join(os.path.dirname(os.path.abspath(__file__)), 'patches')

    import UnityPy  # deferred so --help works without UnityPy

    patches = []
    for fn in sorted(os.listdir(patches_dir)):
        if not fn.endswith('.txt') or '__' not in fn:
            continue
        bundle_tag, asset = fn[:-4].split('__', 1)
        if bundle_tag not in BUNDLE_ENTRY:
            raise SystemExit('unknown bundle tag in patch %r (expected one of %s)' % (fn, list(BUNDLE_ENTRY)))
        with open(os.path.join(patches_dir, fn), encoding='utf-8') as f:
            content = f.read()
        patches.append(dict(tag=bundle_tag, asset=asset, file=fn, content=content))
    if not patches:
        raise SystemExit('no patches found in %s — nothing to do' % patches_dir)
    log('patches to apply: %d' % len(patches))
    for p in patches:
        log('  [%s] %s (%d chars)' % (p['tag'], p['asset'], len(p['content'])))

    zin = zipfile.ZipFile(src_apk)
    entries = zin.infolist()
    log('input APK entries: %d' % len(entries))
    src_sha = sha256_bytes(open(src_apk, 'rb').read())
    log('input sha256: %s' % src_sha)

    # ---- phase 1: patch bundles ----
    patched_bundles = {}   # entry name -> new bytes
    changes = []
    for tag in sorted(set(p['tag'] for p in patches)):
        entry_name = BUNDLE_ENTRY[tag]
        raw = zin.read(entry_name)
        log('bundle %s: %d bytes' % (tag, len(raw)))
        env = UnityPy.load(io.BytesIO(raw))
        counts_before = collections.Counter(o.type.name for o in env.objects)
        # index TextAssets by name (path_id -> name, read once)
        by_name = {}
        name_of = {}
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
        for p in [x for x in patches if x['tag'] == tag]:
            cands = by_name.get(p['asset'])
            if not cands:
                # normalized fallback: extraction replaced '/' with '_'
                norm = {k.replace('_', '/'): v for k, v in by_name.items()}
                cands = norm.get(p['asset'])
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
        for f in env.files.values():
            f.mark_changed()
        outdir = '/tmp/_patched_bundles'
        os.makedirs(outdir, exist_ok=True)
        env.save(pack='original', out_path=outdir)
        saved_path = os.path.join(outdir, tag + '.bin')
        # env.save names output by bundle basename; find the file it wrote
        wrote = [os.path.join(outdir, x) for x in os.listdir(outdir)]
        new_raw = None
        # determine which file corresponds: compare sizes/most recent
        newest = max(wrote, key=os.path.getmtime)
        new_raw = open(newest, 'rb').read()
        # verify
        env2 = UnityPy.load(io.BytesIO(new_raw))
        counts_after = collections.Counter(o.type.name for o in env2.objects)
        if counts_after != counts_before:
            diff = {k: (counts_before.get(k, 0), counts_after.get(k, 0)) for k in set(counts_before) | set(counts_after) if counts_before.get(k, 0) != counts_after.get(k, 0)}
            raise SystemExit('bundle %s object count changed after patch: %s' % (tag, diff))
        # verify patched content present
        ok = False
        for p in [x for x in patches if x['tag'] == tag]:
            for obj in env2.objects:
                if obj.type.name == 'TextAsset':
                    d2 = obj.read()
                    if str(d2.m_Name).strip() == p['asset']:
                        s2 = d2.m_Script if isinstance(d2.m_Script, str) else (d2.m_Script or b'').decode('utf-8', 'surrogateescape')
                        if s2 == p['content']:
                            ok = True
                        break
            if not ok:
                raise SystemExit('patched content verification FAILED for %r' % p['asset'])
        patched_bundles[entry_name] = new_raw
        log('bundle %s repacked: %d -> %d bytes, objects %d OK' % (tag, len(raw), len(new_raw), sum(counts_after.values())))

    # ---- phase 2: repack APK ----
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
        patches=changes, dropped_signature_files=dropped,
        note='output is UNSIGNED; sign with modding/signing/testkey_pkcs8.pem + testkey.x509.pem (AOSP testkey, same cert as original)',
    )
    with open(out_apk + '.CHANGES.json', 'w') as f:
        json.dump(manifest, f, indent=1)
    log('CHANGES manifest: %s.CHANGES.json' % out_apk)
    log('APPLY PATCHES DONE')

if __name__ == '__main__':
    main()
