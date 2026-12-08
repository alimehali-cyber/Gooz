#!/usr/bin/env python3
"""Offline authoring gate for the compact JSON content pack (no third-party dependencies)."""
from __future__ import annotations

import json
import re
import sys
import unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
EVENTS_PATH = ROOT / "app/src/main/assets/content/events.json"
STRINGS_PATH = ROOT / "app/src/main/assets/content/strings-fa.json"
NAMES_PATH = ROOT / "app/src/main/assets/content/names-fa.json"
# Mirrors Quality.kt in :core:model. Anything else is an authoring error.
KNOWN_PREFIXES = ("stat.", "social.", "rel.", "money.", "status.", "flag.", "edu.", "asset.")
# G-049: enums that ContentRules / the engine resolve by name; an unknown value would abort
# pack load at runtime, so the lint rejects it here with a line number.
KNOWN_STREAMS = {"SELECT", "OUTCOME", "NPC", "DEATH", "KONKUR", "JOB", "MARRIAGE", "RECALL", "AMBIENT", "DRAFT", "FERTILITY", "DISSOLUTION"}
KNOWN_MATURITY_TAGS = {"crime", "addiction", "death", "divorce", "hardship"}
KNOWN_SEXES = {"MALE", "FEMALE"}
KNOWN_BANDS = {"low", "medium", "high"}

def graphemes(text: str) -> int:
    # Matches Java BreakIterator extended grapheme clusters for Persian plain text:
    # combining marks (Mn/Mc/Me) glue to the previous base; everything else,
    # including ZWNJ (U+200C, Grapheme_Cluster_Break=Control), is its own cluster.
    return sum(1 for char in text if unicodedata.category(char) not in ("Mn", "Mc", "Me"))

def has_emoji(text: str) -> bool:
    # L6: zero pictographs. Strict on purpose; aligned with ContentRules.kt (0x1F000-0x1FAFF, 0x2600-0x27FF, 0x2B00-0x2BFF, any Symbol-Other).
    for char in text:
        if unicodedata.category(char) == "So":
            return True
        cp = ord(char)
        if 0x1F000 <= cp <= 0x1FAFF or 0x2600 <= cp <= 0x27FF or 0x2B00 <= cp <= 0x2BFF or cp in (0xFE0E, 0xFE0F, 0x20E3):
            return True
    return False

def check_effects(errors, event_id, effects, context, strings_ok):
    for effect in effects:
        target = effect.get("target", "")
        if not any(target.startswith(prefix) for prefix in KNOWN_PREFIXES):
            errors.append(f"{event_id}/{context}: unknown quality {target}")
        if effect.get("op") not in {"ADD", "SUBTRACT", "SET", "CLAMP", "GAIN_TRAIT", "LOSE_TRAIT"}:
            errors.append(f"{event_id}/{context}: unknown effect operation")
        if not isinstance(effect.get("value"), int):
            errors.append(f"{event_id}/{context}: effect value must be integer")

def main() -> int:
    events = json.loads(EVENTS_PATH.read_text(encoding="utf-8"))
    strings = json.loads(STRINGS_PATH.read_text(encoding="utf-8"))
    errors: list[str] = []
    ids: set[str] = set()

    # G-009 / D10 gate: the authored Konkur outcome must encode the R03 admission rate.
    konkur = next((e for e in events if e.get("id") == "edu.konkur.result"), None)
    if konkur is None:
        errors.append("edu.konkur.result is missing from the pack")
    else:
        for choice in konkur.get("choices", []):
            branches = (choice.get("outcome") or {}).get("branches")
            if not branches:
                continue
            total = sum(b.get("permille", 0) for b in branches)
            admission = sum(b.get("permille", 0) for b in branches[:3])  # tier1 + tier2 + mass tier
            if total != 1000:
                errors.append(f"edu.konkur.result/{choice.get('key')}: branches must add to 1000 permille, got {total}")
            if not 430 <= admission <= 490:
                errors.append(
                    f"edu.konkur.result/{choice.get('key')}: admission must sit in 430..490 permille "
                    f"(D10 gate: 43-49%, R03 ~46%), got {admission}"
                )
    if not any(event.get("id") == "core.quiet.year" for event in events):
        errors.append("missing generic-year fallback")

    raw_lines = EVENTS_PATH.read_text(encoding="utf-8").splitlines()
    event_line: dict[str, int] = {}
    for lineno, line in enumerate(raw_lines, start=1):
        match = re.match(r'^\s*"id":\s*"([^"]+)"', line)
        if match and match.group(1) not in event_line:
            event_line[match.group(1)] = lineno

    for event in events:
        event_id = event.get("id", "<missing id>")
        audience = event.get("audience", "primary")
        for tag in event.get("maturity", []):
            if tag not in KNOWN_MATURITY_TAGS:
                errors.append(f"{event_id}: unknown maturity tag {tag}")
        for condition in event.get("conditions", []):
            sex = condition.get("sex")
            if sex is not None and sex not in KNOWN_SEXES:
                errors.append(f"{event_id}: unknown condition sex {sex}")
        if audience not in ("primary", "ambient"):
            errors.append(f"{event_id}: audience must be primary or ambient")
        if event_id in ids:
            errors.append(f"{event_id}: duplicate id")
        ids.add(event_id)

        choices = event.get("choices", [])
        if audience == "ambient":
            if choices:
                errors.append(f"{event_id}: ambient events carry no choices")
            if not event.get("ambientEffects"):
                errors.append(f"{event_id}: ambient events need ambientEffects")
        elif len(choices) not in (2, 3):
            errors.append(f"{event_id}: expected 2–3 choices")

        body = strings.get(event.get("body", ""))
        if body is None:
            errors.append(f"{event_id}: unresolved body key {event.get('body')}")
            body = ""
        body_limit = 120 if audience == "ambient" else (240 if len(choices) == 3 else 300)
        if graphemes(body) > body_limit:
            errors.append(f"{event_id}: body exceeds {body_limit} characters")

        factors = event.get("causal", [])
        if audience == "primary" and len(factors) not in (2, 3):
            errors.append(f"{event_id}: expected 2–3 authored causal factors")
        for factor in factors:
            text = strings.get(factor)
            if text is None:
                errors.append(f"{event_id}: unresolved causal key {factor}")
            elif graphemes(text) > 40:
                errors.append(f"{event_id}: causal factor {factor} exceeds 40 characters")

        for field in ("title", "body"):
            if event.get(field, "") not in strings:
                errors.append(f"{event_id}: unresolved {field} key {event.get(field)}")
        if audience == "primary" and event.get("preview", "") not in strings:
            errors.append(f"{event_id}: unresolved preview key {event.get('preview')}")
        preview = strings.get(event.get("preview", ""), "")
        if audience == "primary" and graphemes(preview) > 40:
            errors.append(f"{event_id}: preview exceeds 40 characters")

        budget = graphemes(body) + 60 if audience == "primary" else 0
        for choice in choices:
            band = choice.get("band")
            if band is not None and band not in KNOWN_BANDS:
                errors.append(f"{event_id}/{choice.get('key')}: unknown consequence band {band}")
            label = strings.get(choice.get("label", ""))
            if label is None:
                errors.append(f"{event_id}: unresolved choice key {choice.get('label')}")
                label = ""
            if graphemes(label) > 60:
                errors.append(f"{event_id}/{choice.get('key')}: label exceeds 60 characters")
            budget += graphemes(label)
            effects = choice.get("effects", [])
            outcome = choice.get("outcome")
            if not effects and not outcome:
                errors.append(f"{event_id}/{choice.get('key')}: no effect or outcome")
            check_effects(errors, event_id, effects, choice.get("key"), strings)
            if outcome:
                stream = outcome.get("stream")
                if stream is not None and stream not in KNOWN_STREAMS:
                    errors.append(f"{event_id}/{choice.get('key')}: unknown outcome stream {stream}")
                branches = outcome.get("branches")
                if branches:
                    total = sum(branch.get("permille", 0) for branch in branches)
                    if total != 1000:
                        errors.append(f"{event_id}/{choice.get('key')}: branches must add to 1000 permille, got {total}")
                    for branch in branches:
                        if not isinstance(branch.get("permille"), int) or not 0 <= branch["permille"] <= 1000:
                            errors.append(f"{event_id}/{choice.get('key')}: branch permille out of range")
                        if len(branch.get("factors", [])) not in (2, 3):
                            errors.append(f"{event_id}/{choice.get('key')}: branch needs 2–3 authored causes")
                        check_effects(errors, event_id, branch.get("effects", []), choice.get("key"), strings)
                        for factor in branch.get("factors", []):
                            if factor not in strings:
                                errors.append(f"{event_id}/{choice.get('key')}: unresolved branch factor {factor}")
                else:
                    if not isinstance(outcome.get("chancePermille"), int) or not 0 <= outcome["chancePermille"] <= 1000:
                        errors.append(f"{event_id}/{choice.get('key')}: invalid integer probability")
                    for path in ("success", "failure"):
                        outcome_effects = outcome.get(f"{path}Effects", [])
                        if not outcome_effects or not 2 <= len(outcome.get(f"{path}Factors", [])) <= 3:
                            errors.append(f"{event_id}/{choice.get('key')}: incomplete {path} outcome")
                        check_effects(errors, event_id, outcome_effects, choice.get("key"), strings)
                        for factor in outcome.get(f"{path}Factors", []):
                            if factor not in strings:
                                errors.append(f"{event_id}/{choice.get('key')}: unresolved outcome factor {factor}")
        if audience == "ambient":
            check_effects(errors, event_id, event.get("ambientEffects", []), "ambient", strings)
        if audience == "primary" and budget > 480:
            errors.append(f"{event_id}: body + labels + trace allowance is {budget}, above 480")
        if event.get("ageFrom", -1) < 0 or event.get("ageTo", 101) < event.get("ageFrom", -1) or event.get("ageTo", 101) > 100:
            errors.append(f"{event_id}: invalid age range")
        if event.get("weight", 0) <= 0:
            errors.append(f"{event_id}: weight must be positive")

    if NAMES_PATH.exists():
        names = json.loads(NAMES_PATH.read_text(encoding="utf-8"))
        for table, values in names.items():
            if len(values) != len(set(values)):
                errors.append(f"names-fa.json[{table}]: duplicate entries")
            for value in values:
                if has_emoji(value):
                    errors.append(f"names-fa.json[{table}]: emoji/pictograph is prohibited in {value!r}")
                if any(char in "0123456789" or "\u0660" <= char <= "\u0669" for char in value):
                    errors.append(f"names-fa.json[{table}]: digits are prohibited in {value!r}")

    for key, value in strings.items():
        if any(char in "0123456789" or "\u0660" <= char <= "\u0669" for char in value):
            errors.append(f"{key}: player-facing Persian text contains non-Persian digits")
        if has_emoji(value):
            errors.append(f"{key}: emoji/pictograph is prohibited")

    if errors:
        print("Content lint failed:")
        for error in errors:
            event_id = error.split("/", 1)[0].split(":", 1)[0]
            line = event_line.get(event_id)
            print(f" - {error}" + (f" (events.json:{line})" if line else ""))
        return 1
    prim = sum(1 for e in events if e.get("audience", "primary") == "primary")
    amb = len(events) - prim
    print(f"Content lint passed: {len(events)} events ({prim} primary, {amb} ambient), {len(strings)} strings, shared 480-character ceiling")
    return 0

if __name__ == "__main__":
    sys.exit(main())
