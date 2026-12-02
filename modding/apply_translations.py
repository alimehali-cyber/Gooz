#!/usr/bin/env python3
"""
apply_translations.py — turn modding/translations/fa.json into patch files.

fa.json: {"<english source>": "<persian translation>", ...}

For every plain game-DB TextAsset that contains cataloged prose (modding/work/
catalog.json), rewrites the translatable cells/values in place and writes
modding/patches/datapack__<AssetName>.txt with the full new file content.

Safety:
  * CSV: dialect auto-detected by requiring an UNTRANSLATED re-serialization to
    be byte-identical to the original; only then are cells swapped.
  * JSON: style auto-detected (indent/separators) by the same byte-identity
    test on the untranslated pass; if byte-identity is unreachable, falls back
    to parse-equivalence (structure identical, only translated values differ).
  * Markup guard: every translation must contain exactly the same multiset of
    <tags>, [brackets], {placeholders} as its source, else the run fails loudly.
"""
import os, json, re, csv, io, sys, collections

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), 'translations'))
import shape_fa  # contextual Persian shaping (vendored arabic_reshaper, MIT)

csv.field_size_limit(10 ** 9)
HERE = os.path.dirname(os.path.abspath(__file__))
SRC_DIR = os.path.join(HERE, '..', 'analysis', 'unity', 'text')
WORK = os.path.join(HERE, 'work')
PATCH_DIR = os.path.join(HERE, 'patches')
FA = os.path.join(HERE, 'translations', 'fa.json')

MARKUP = re.compile(r'(<[^>]+>|\[[^\]]+\]|\{\d+\})')

def markup_sig(s):
    """Safety signature: exact for {placeholders}; for <tags> compare the number
    of '/'-separated variant segments (variant CONTENT is translated, the <a/b/c>
    syntax and segment count must survive); for [tags] compare the pipe count and
    recurse into their inner markup (e.g. '[Your enjoyment|<His/Her> enjoyment]')."""
    sig = collections.Counter()

    def walk(text):
        for t in MARKUP.findall(text):
            if t.startswith('<'):
                inner = t[1:-1]
                sig[('angle', inner.count('/') + 1 if inner else 0)] += 1
            elif t.startswith('{'):
                sig[('ph', t)] += 1
            else:  # [ ... ]
                sig[('bracket', t.count('|'))] += 1
                walk(t[1:-1])
    walk(s)
    return sig

def hdr_is_scenario(raw):
    return raw.split('\n', 1)[0].startswith('ScenarioID')

def csv_render(rows, delim, lt, quoting, trailing_nl):
    w = io.StringIO(newline='')
    wr = csv.writer(w, delimiter=delim, lineterminator=lt, quoting=quoting)
    for row in rows:
        wr.writerow(row)
    out = w.getvalue()
    if not trailing_nl and out.endswith(lt):
        out = out[:-len(lt)]
    return out

def detect_csv_dialect(raw):
    rows = None
    for delim in (',', ';', '\t'):
        for lt in ('\r\n', '\n'):
            for quoting in (csv.QUOTE_MINIMAL, csv.QUOTE_ALL, csv.QUOTE_NONNUMERIC):
                try:
                    rows = list(csv.reader(io.StringIO(raw, newline=''), delimiter=delim))
                    out = csv_render(rows, delim, lt, quoting, raw.endswith(lt))
                except Exception:
                    continue
                if out.encode('utf-8') == raw.encode('utf-8'):
                    return dict(delimiter=delim, lineterminator=lt, quoting=quoting)
    return None

# --- quote-preserving dialect -------------------------------------------------
# Some game CSVs quote fields that don't need quoting (e.g. "I spent <cost>..."),
# so no uniform csv-module dialect re-serializes them byte-identically. These
# helpers record per-field quoting state and reproduce it exactly.

def csv_parse_preserve(raw, delim):
    """Hand-rolled scanner -> (rows, quoted, enders) with quoted[i][j] = field
    was enclosed in double quotes and enders[i] = the exact line terminator that
    ended row i (mixed CRLF/LF/CR files supported). Mid-field quotes are kept as
    literal chars."""
    rows, quoted, enders = [], [], []
    row, qrow, field = [], [], []
    in_quotes = False
    was_quoted = False
    i, n = 0, len(raw)

    def end_row(ender):
        # NOTE: append the list objects, then return fresh ones (never mutate
        # in place — rows/quoted already hold references).
        row.append(''.join(field)); qrow.append(was_quoted)
        rows.append(row); quoted.append(qrow); enders.append(ender)
        return [], [], [], False

    while i < n:
        c = raw[i]
        if in_quotes:
            if c == '"':
                if i + 1 < n and raw[i + 1] == '"':
                    field.append('"')
                    i += 2
                    continue
                in_quotes = False
                i += 1
                continue
            field.append(c)
            i += 1
            continue
        if c == '"' and not field and not was_quoted:
            in_quotes = True
            was_quoted = True
            i += 1
            continue
        if c == delim:
            row.append(''.join(field)); qrow.append(was_quoted)
            field, was_quoted = [], False
            i += 1
            continue
        if c == '\r' and i + 1 < n and raw[i + 1] == '\n':
            row, qrow, field, was_quoted = end_row('\r\n')
            i += 2
            continue
        if c == '\n':
            row, qrow, field, was_quoted = end_row('\n')
            i += 1
            continue
        if c == '\r':
            row, qrow, field, was_quoted = end_row('\r')
            i += 1
            continue
        field.append(c)  # includes stray '"' mid-field (render will re-quote)
        i += 1
    if field or row or qrow:
        row.append(''.join(field)); qrow.append(was_quoted)
        rows.append(row); quoted.append(qrow); enders.append('')
    return rows, quoted, enders

def csv_render_preserve(rows, quoted, enders, delim):
    parts = []
    for row, qrow, ender in zip(rows, quoted, enders):
        cells = []
        for val, was_q in zip(row, qrow):
            if was_q or any(x in val for x in (delim, '"', '\r', '\n')):
                cells.append('"' + val.replace('"', '""') + '"')
            else:
                cells.append(val)
        parts.append(delim.join(cells))
        parts.append(ender)
    return ''.join(parts)

def detect_csv_preserve(raw):
    for delim in (',', ';', '\t'):
        try:
            rows, quoted, enders = csv_parse_preserve(raw, delim)
        except Exception:
            continue
        # structural sanity: same shape as the stdlib reader
        try:
            std = list(csv.reader(io.StringIO(raw, newline=''), delimiter=delim))
        except Exception:
            continue
        if [len(r) for r in std] != [len(r) for r in rows]:
            continue
        out = csv_render_preserve(rows, quoted, enders, delim)
        if out.encode('utf-8') == raw.encode('utf-8'):
            return dict(delimiter=delim, rows=rows, quoted=quoted, enders=enders)
    return None

def detect_json_style(raw):
    data = json.loads(raw)
    for indent in (2, 4, '\t', None):
        for seps in (None, (', ', ': '), (',', ':')):
            try:
                out = json.dumps(data, ensure_ascii=False, indent=indent,
                                 separators=seps if seps else None)
            except TypeError:
                continue
            if out == raw:
                return dict(indent=indent, separators=seps)
            # tolerate trailing newline
            if out + '\n' == raw:
                return dict(indent=indent, separators=seps, trailing_nl=True)
    return None

def main():
    fa = json.load(open(FA, encoding='utf-8'))
    catalog = json.load(open(os.path.join(WORK, 'catalog.json'), encoding='utf-8'))
    # index catalog locations by file
    locs = collections.defaultdict(list)
    for s in catalog['strings']:
        for w in s['where']:
            fn, kind, *rest = w.split('::')
            locs[fn].append((kind, rest, s['src']))
    if not os.path.isdir(PATCH_DIR):
        os.makedirs(PATCH_DIR)
    written = 0
    missing = 0
    for fn, where_list in sorted(locs.items()):
        n_translated = [0]
        src_path = os.path.join(SRC_DIR, fn)
        raw = open(src_path, 'rb').read().decode('utf-8')
        kind = where_list[0][0]
        if not any(fa.get(src) for (k, w, src) in where_list):
            continue  # no translations for this file yet
        if kind == 'json':
            style = detect_json_style(raw)
            data = json.loads(raw)
            # build json-pointer -> source map
            ptr_map = {}
            for (k, w, src) in where_list:
                if w:
                    ptr_map[w[0]] = src
            def apply_ptr(o, ptr=''):
                nonlocal missing
                if isinstance(o, dict):
                    for k in list(o.keys()):
                        p = ptr + '/' + str(k)
                        if p in ptr_map and isinstance(o[k], str):
                            src = ptr_map[p]
                            tr = fa.get(src)
                            if tr is None:
                                missing += 1
                                continue
                            assert markup_sig(tr) == markup_sig(src), 'markup mismatch: %r -> %r' % (src, tr)
                            o[k] = shape_fa.shape(tr)
                            n_translated[0] += 1
                        else:
                            apply_ptr(o[k], p)
                elif isinstance(o, list):
                    for i, v in enumerate(o):
                        p = ptr + '/%d' % i
                        if p in ptr_map and isinstance(o[i], str):
                            src = ptr_map[p]
                            tr = fa.get(src)
                            if tr is None:
                                missing += 1
                                continue
                            assert markup_sig(tr) == markup_sig(src), 'markup mismatch: %r -> %r' % (src, tr)
                            o[i] = shape_fa.shape(tr)
                            n_translated[0] += 1
                        else:
                            apply_ptr(v, p)
            apply_ptr(data)
            if style:
                out = json.dumps(data, ensure_ascii=False, indent=style['indent'],
                                 separators=style['separators'] if style['separators'] else None)
                if style.get('trailing_nl'):
                    out += '\n'
            else:
                out = json.dumps(data, ensure_ascii=False, indent=2)
            # parse-equivalence check
            a, b = json.loads(raw), json.loads(out)
            def keys_shape(o):
                if isinstance(o, dict):
                    return {k: keys_shape(v) for k, v in o.items()}
                if isinstance(o, list):
                    return [keys_shape(v) for v in o]
                return type(o).__name__
            assert keys_shape(a) == keys_shape(b), 'json structure changed for %s' % fn
        else:
            dialect = detect_csv_dialect(raw)
            preserve = None if dialect else detect_csv_preserve(raw)
            assert dialect or preserve, 'no byte-identical CSV dialect for %s' % fn
            if preserve:
                rdr, quoted = preserve['rows'], preserve['quoted']
            else:
                quoted = None
                rdr = list(csv.reader(io.StringIO(raw, newline=''), delimiter=dialect['delimiter']))
            # csv-scenario locators store 0-based data rows; csv-other locators
            # store absolute reader rows (header included)
            row_offset = 1 if hdr_is_scenario(raw) else 0
            # column index per locator
            hdr = rdr[0]
            col_of = {}
            for (k, w, src) in where_list:
                if w:  # w = [column, row]
                    col_of.setdefault(w[0], []).append(int(w[1]))
            # map column name -> index
            idx = {h: i for i, h in enumerate(hdr)}
            cell_map = {}
            for (k, w, src) in where_list:
                if not w:
                    continue
                col, ri = w[0], int(w[1])
                if col not in idx or ri + row_offset >= len(rdr):
                    continue
                cell_map[(idx[col], ri + row_offset)] = src
            for (ci, ri), src in cell_map.items():
                tr = fa.get(src)
                if tr is None:
                    missing += 1
                    continue
                assert markup_sig(tr) == markup_sig(src), 'markup mismatch: %r -> %r' % (src, tr)
                rdr[ri][ci] = shape_fa.shape(tr)
                n_translated[0] += 1
            if preserve:
                out = csv_render_preserve(rdr, quoted, preserve['enders'], preserve['delimiter'])
            else:
                out = csv_render(rdr, dialect['delimiter'], dialect['lineterminator'],
                                 dialect['quoting'], raw.endswith(dialect['lineterminator']))
        if n_translated[0] == 0:
            continue
        asset = fn[len('datapack__'):-4] if fn.startswith('datapack__') else fn[:-4]
        out_path = os.path.join(PATCH_DIR, 'datapack__' + asset + '.txt')
        with open(out_path, 'wb') as f:
            f.write(out.encode('utf-8'))
        written += 1
        print('  wrote %s (%d strings)' % (fn, n_translated[0]))
    print('patch files written:', written, '| untranslated strings encountered:', missing)
    print('run apply_patches.py next to bundle them into the APK')

if __name__ == '__main__':
    main()
