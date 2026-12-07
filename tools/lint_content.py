#!/usr/bin/env python3
"""Offline authoring gate for the compact JSON content pack (no third-party dependencies)."""
from __future__ import annotations

import json
import sys
import unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
EVENTS_PATH = ROOT / "app/src/main/assets/content/events.json"
STRINGS_PATH = ROOT / "app/src/main/assets/content/strings-fa.json"
QUALITY_IDS = {
    "stat.health", "stat.energy", "stat.mood", "stat.education_capital", "stat.intelligence",
    "social.reputation", "rel.family.opinion", "money.wa", "money.debt.wa", "status.student", "status.employed",
    "status.serving", "status.service_years", "flag.studied_hard", "flag.played_outside",
}


def graphemes(text: str) -> int:
    # Good-enough grapheme counter for Persian plain text: skip combining marks and ZWNJ.
    return sum(1 for char in text if not unicodedata.combining(char) and char != "\u200c")


def has_emoji(text: str) -> bool:
    return any(unicodedata.category(char) == "So" or ord(char) in range(0x1F000, 0x1FB00) for char in text)


def main() -> int:
    events = json.loads(EVENTS_PATH.read_text(encoding="utf-8"))
    strings = json.loads(STRINGS_PATH.read_text(encoding="utf-8"))
    errors: list[str] = []
    ids: set[str] = set()
    if not any(event.get("id") == "core.quiet.year" for event in events):
        errors.append("missing generic-year fallback")

    for event in events:
        event_id = event.get("id", "<missing id>")
        if event_id in ids:
            errors.append(f"{event_id}: duplicate id")
        ids.add(event_id)
        choices = event.get("choices", [])
        if len(choices) not in (2, 3):
            errors.append(f"{event_id}: expected 2–3 choices")
        body = strings.get(event.get("body", ""))
        if body is None:
            errors.append(f"{event_id}: unresolved body key {event.get('body')}")
            body = ""
        body_limit = 240 if len(choices) == 3 else 300
        if graphemes(body) > body_limit:
            errors.append(f"{event_id}: body exceeds {body_limit} characters")
        budget = graphemes(body) + 60
        factors = event.get("causal", [])
        if len(factors) not in (2, 3):
            errors.append(f"{event_id}: expected 2–3 authored causal factors")
        for factor in factors:
            text = strings.get(factor)
            if text is None:
                errors.append(f"{event_id}: unresolved causal key {factor}")
            elif graphemes(text) > 40:
                errors.append(f"{event_id}: causal factor {factor} exceeds 40 characters")
        for field in ("title", "body", "preview"):
            key = event.get(field, "")
            if key not in strings:
                errors.append(f"{event_id}: unresolved {field} key {key}")
        preview = strings.get(event.get("preview", ""), "")
        if graphemes(preview) > 40:
            errors.append(f"{event_id}: preview exceeds 40 characters")
        for choice in choices:
            label = strings.get(choice.get("label", ""))
            if label is None:
                errors.append(f"{event_id}: unresolved choice key {choice.get('label')}")
                label = ""
            if graphemes(label) > 60:
                errors.append(f"{event_id}/{choice.get('key')}: label exceeds 60 characters")
            budget += graphemes(label)
            effects = choice.get("effects", [])
            if not effects and not choice.get("outcome"):
                errors.append(f"{event_id}/{choice.get('key')}: no effect or outcome")
            for effect in effects:
                target = effect.get("target")
                if target not in QUALITY_IDS:
                    errors.append(f"{event_id}/{choice.get('key')}: unknown quality {target}")
                if effect.get("op") not in {"ADD", "SUBTRACT", "SET", "CLAMP"}:
                    errors.append(f"{event_id}/{choice.get('key')}: unknown effect operation")
                if not isinstance(effect.get("value"), int):
                    errors.append(f"{event_id}/{choice.get('key')}: effect value must be integer")
            outcome = choice.get("outcome")
            if outcome:
                if not isinstance(outcome.get("chancePermille"), int) or not 0 <= outcome["chancePermille"] <= 1000:
                    errors.append(f"{event_id}/{choice.get('key')}: invalid integer probability")
                for path in ("success", "failure"):
                    outcome_effects = outcome.get(f"{path}Effects", [])
                    if not outcome_effects or not 2 <= len(outcome.get(f"{path}Factors", [])) <= 3:
                        errors.append(f"{event_id}/{choice.get('key')}: incomplete {path} outcome")
                    for effect in outcome_effects:
                        if effect.get("target") not in QUALITY_IDS or effect.get("op") not in {"ADD", "SUBTRACT", "SET", "CLAMP"} or not isinstance(effect.get("value"), int):
                            errors.append(f"{event_id}/{choice.get('key')}: invalid {path} outcome effect")
                    for factor in outcome.get(f"{path}Factors", []):
                        if factor not in strings:
                            errors.append(f"{event_id}/{choice.get('key')}: unresolved outcome factor {factor}")
        if budget > 480:
            errors.append(f"{event_id}: body + labels + trace allowance is {budget}, above 480")
        if event.get("ageFrom", -1) < 0 or event.get("ageTo", 101) < event.get("ageFrom", -1) or event.get("ageTo", 101) > 100:
            errors.append(f"{event_id}: invalid age range")
        if event.get("weight", 0) <= 0:
            errors.append(f"{event_id}: weight must be positive")

    for key, value in strings.items():
        if any(char in "0123456789" or "\u0660" <= char <= "\u0669" for char in value):
            errors.append(f"{key}: player-facing Persian text contains non-Persian digits")
        if has_emoji(value):
            errors.append(f"{key}: emoji/pictograph is prohibited")

    if errors:
        print("Content lint failed:")
        for error in errors:
            print(f" - {error}")
        return 1
    print(f"Content lint passed: {len(events)} events, {len(strings)} strings, shared 480-character ceiling")
    return 0


if __name__ == "__main__":
    sys.exit(main())
