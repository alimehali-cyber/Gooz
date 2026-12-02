#!/usr/bin/env python3
"""
extract_strings.py — build the unique user-visible string catalog for translation.

Scans the 190 plain (non-`-enc`) game-DB TextAssets under analysis/unity/text/
and writes modding/work/catalog.json:
  { "strings": [ {id, src, where: [file::kind::locator, ...]} ], "files": [...] }
plus modding/work/exclusions.json for strings deliberately not translated.

Locator formats:
  csv   -> "<file>::csv::<column>::<row_index>"
  json  -> "<file>::json::<json-pointer>"
Only cells/values that look like user-visible prose are cataloged (>=3 latin
letters, not slugs/ids/urls). Column whitelist per file kind lives in PROSE_COL.
"""
import os, json, re, csv, io, collections

csv.field_size_limit(10 ** 9)
HERE = os.path.dirname(os.path.abspath(__file__))
SRC_DIR = os.path.join(HERE, '..', 'analysis', 'unity', 'text')
OUT_DIR = os.path.join(HERE, 'work')

PROSE_COL = re.compile(
    r'(Title|Body|Text|Description|Example|LogEntry|Confirmation|Label|Question|'
    r'Answer|Story|Bio|Quote|Message|Dialog|Note|tag_value|follow_up_|narrative|'
    r'BarGraphTitles|TableTitles|Dropdowns)', re.I)
# columns that are NOT user visible even if they match above
NON_VISIBLE_COL = re.compile(r'(ID|Id|Key|Slug|Tag|Route|Impact|Logic|Payload|Filter|Style|'
                             r'Currency|Cost|Age|Weight|Button|RouteTo|Advanced)', re.I)
EXCLUDE_FILES = re.compile(r'(telemetry|BillingMode|IAPProduct|EmbraceSdk|alternate-icon|'
                           r'LineBreaking|data_live|nav_master|object_subtypes|entity_defs|'
                           r'lookup_emoji|componentFilenames|master_tags_special)', re.I)
EXCLUDE_VALUE = re.compile(r'^(https?://|www\.|[\w.+-]+@[\w-]+\.[\w.]+|[A-Za-z0-9_\-./]+$)')
SLUG = re.compile(r'^[a-z0-9_]+([_\-./][a-z0-9]+)+$')

def is_prose(s):
    if not s or len(s) < 3:
        return False
    if not re.search(r'[A-Za-z]{3}', s):
        return False
    if SLUG.match(s.strip()):
        return False
    if EXCLUDE_VALUE.match(s.strip()):
        return False
    return True

def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    uniq = collections.OrderedDict()
    files_report = []
    for fn in sorted(os.listdir(SRC_DIR)):
        if '-enc' in fn or EXCLUDE_FILES.search(fn):
            continue
        p = os.path.join(SRC_DIR, fn)
        raw = open(p, 'rb').read().decode('utf-8', 'replace')
        n = 0
        first = raw.split('\n')[0]
        if raw[:1] in '{[':
            kind = 'json'
            try:
                data = json.loads(raw)
            except Exception:
                files_report.append((fn, 'json-broken', 0))
                continue
            def walk(o, path=''):
                global_n = [0]
                def _w(o, path):
                    if isinstance(o, dict):
                        for k, v in o.items():
                            _w(v, path + '/' + str(k))
                    elif isinstance(o, list):
                        for i, v in enumerate(o):
                            _w(v, path + '/%d' % i)
                    elif isinstance(o, str) and is_prose(o):
                        global_n[0] += 1
                        e = uniq.setdefault(o, {'src': o, 'where': []})
                        e['where'].append('%s::json::%s' % (fn, path))
                _w(o, path)
                return global_n[0]
            n = walk(data)
        elif 'ScenarioID' in first:
            kind = 'csv-scenario'
            r = csv.DictReader(io.StringIO(raw, newline=''))
            pcols = [c for c in (r.fieldnames or [])
                     if PROSE_COL.search(c or '') and not NON_VISIBLE_COL.search(c or '')]
            for ri, rec in enumerate(r):
                for c in pcols:
                    v = rec.get(c) or ''
                    if is_prose(v):
                        n += 1
                        e = uniq.setdefault(v, {'src': v, 'where': []})
                        e['where'].append('%s::csv::%s::%d' % (fn, c, ri))
        elif ',' in first:
            kind = 'csv-other'
            rdr = list(csv.reader(io.StringIO(raw, newline='')))
            if not rdr:
                continue
            hdr = rdr[0]
            pcols = [i for i, h in enumerate(hdr)
                     if PROSE_COL.search(h or '') and not NON_VISIBLE_COL.search(h or '')]
            for ri, row in enumerate(rdr[1:], start=1):
                for i in pcols:
                    if i < len(row) and is_prose(row[i]):
                        n += 1
                        e = uniq.setdefault(row[i], {'src': row[i], 'where': []})
                        e['where'].append('%s::csv::%s::%d' % (fn, hdr[i], ri))
        else:
            kind = 'other'
        files_report.append((fn, kind, n))
    files_report.sort(key=lambda x: -x[2])
    catalog = dict(strings=list(uniq.values()), files=[dict(file=f, kind=k, prose=n) for f, k, n in files_report])
    with open(os.path.join(OUT_DIR, 'catalog.json'), 'w', encoding='utf-8') as f:
        json.dump(catalog, f, ensure_ascii=False)
    total_chars = sum(len(s['src']) for s in catalog['strings'])
    print('files scanned:', len(files_report))
    print('unique prose strings:', len(catalog['strings']), '| total chars:', total_chars)
    print('top files:')
    for fn, k, n in files_report[:15]:
        print('  %6d  %-12s %s' % (n, k, fn[:75]))
    print('wrote', os.path.join(OUT_DIR, 'catalog.json'))

if __name__ == '__main__':
    main()
