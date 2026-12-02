#!/usr/bin/env python3
"""Persian contextual shaping (presentation forms) for BitLife's text renderer.

WHY
---
BitLife's UI text renderer (legacy Unity Text path) applies bidi reordering but
performs NO Arabic-script shaping. Raw logical Persian therefore renders as
reversed, unjoined glyphs: "باشگاه" shows up as "ه ا گ ش ا ب".

Fix: bake the contextual presentation forms (U+FB50..U+FEFF) into the stored
text. The renderer's bidi still positions the run RTL, and every glyph is
already in its initial/medial/final/isolated form, so Persian displays joined:
"باشگاه" -> stored as U+FE91 U+FE8E U+FEB7 U+FB95 U+FE8E U+0647 (isolated-form
base codepoints pass through; the font maps them via its cmap).

Engine: arabic_reshaper 3.1.0 (MIT), vendored under vendor/arabic_reshaper/
(LICENSE included). Ligature config = TTF-safe letters ligatures (lam-alef
etc.), computed against modding/fonts/Vazirmatn-Regular.ttf; output codepoints
validated against Vazirmatn's cmap (zero missing).

Shaping is a no-op for anything outside the Arabic block: ASCII placeholders
(<person-name>, <br>, {0}, [a|b] wrappers) and Latin text pass through
untouched, so engine tokens survive byte-exact.

fa.json keeps RAW logical Persian (readable, editable); shaping is applied at
patch-generation time by apply_translations.py. Shaping already-shaped text is
safe (presentation forms pass through unchanged).
"""
import os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, 'vendor'))

from arabic_reshaper import (ArabicReshaper, config_for_true_type_font,
                             ENABLE_LETTERS_LIGATURES)

_FONT = os.path.normpath(os.path.join(HERE, '..', 'fonts',
                                      'Vazirmatn-Regular.ttf'))
try:
    # font-aware ligature config (needs fontTools + the Vazirmatn TTF)
    _RESHAPE_CFG = config_for_true_type_font(_FONT, ENABLE_LETTERS_LIGATURES)
except Exception:
    # fontTools unavailable or font missing (e.g. minimal CI) -> default
    # presentation-form config, which still joins Persian correctly.
    _RESHAPE_CFG = None
_RESHAPER = ArabicReshaper(_RESHAPE_CFG)

def shape(text):
    """Contextual-shape Persian/Arabic script; everything else passes through."""
    if not text:
        return text
    # fast path: skip strings with no Arabic-block characters
    for ch in text:
        o = ord(ch)
        if 0x0600 <= o <= 0x06FF or 0x0750 <= o <= 0x077F or 0xFB50 <= o <= 0xFDFF or 0xFE70 <= o <= 0xFEFF:
            break
    else:
        return text
    return _RESHAPER.reshape(text)

def _selftest():
    cases = {
        'باشگاه': '\uFE91\uFE8E\uFEB7\uFB95\uFE8E\u0647',
        'نمی\u200cتوانم': '\uFEE7\uFEE4\uFBFD\u200C\uFE97\uFEEE\u0627\uFEE7\uFEE2',
        'لا': '\uFEFB',
    }
    for src, want in cases.items():
        got = shape(src)
        assert got == want, 'shape(%r) = %r, want %r' % (src, got, want)
    # placeholders untouched
    s = 'چالش <fighter-name> برای <his/her> عنوان، رتبه\u200cی ۳!'
    out = shape(s)
    for tok in ('<fighter-name>', '<his/her>', '۳'):
        assert tok in out, 'token %r lost in %r' % (tok, out)
    assert shape('plain english <br> {0} [a|b]') == 'plain english <br> {0} [a|b]'
    # idempotence
    assert shape(out) == out
    print('shape_fa selftest OK')

if __name__ == '__main__':
    _selftest()
