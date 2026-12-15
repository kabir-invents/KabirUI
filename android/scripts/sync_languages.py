#!/usr/bin/env python3
"""Refresh Full badges from checked-in locale XML without rewriting the catalog."""
from __future__ import annotations

import json
import re
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app/src/main/res"
COVERAGE_KT = ROOT / "app/src/main/java/com/kabirinvents/kabirlauncher/KabirLanguageCoverage.kt"
COVERAGE_JSON = ROOT / "work/i18n_coverage.json"
PLACEHOLDER_RE = re.compile(
    r"\$[A-Za-z_][A-Za-z0-9_]*|%(?:\d+\$)?[-#+0]*(?:\d+)?(?:\.\d+)?[sdif]|%%"
)

# All checked-in locale packs are eligible for Full once their current catalog,
# key set, and Android formatting placeholders validate successfully.
REVIEW_REQUIRED: set[str] = set()


def unescape_android(value: str) -> str:
    return value.replace("\\n", "\n").replace('\\"', '"').replace("\\'", "'")


def parse_strings(path: Path) -> dict[str, str]:
    root = ET.parse(path).getroot()
    return {item.get("name", ""): unescape_android(item.text or "") for item in root.findall("string")}


def folder_language(folder: str) -> str:
    return {
        "b+fil": "fil",
        "in": "id",
        "pt-rBR": "pt",
        "zh-rCN": "zh",
        "zh-rHK": "zh",
        "zh-rTW": "zh",
    }.get(folder, folder.split("-", 1)[0])


def audit_packs(english: dict[str, str]) -> tuple[list[str], dict[str, dict[str, int | bool]]]:
    full: set[str] = set()
    report: dict[str, dict[str, int | bool]] = {}
    english_keys = set(english)

    for path in sorted(RES.glob("values-*/strings_ui.xml")):
        folder = path.parent.name.removeprefix("values-")
        language = folder_language(folder)
        try:
            translated = parse_strings(path)
        except (ET.ParseError, OSError):
            report[folder] = {"keys": 0, "missing": len(english_keys), "extra": 0, "placeholder_errors": 0, "complete": False}
            continue

        translated_keys = set(translated)
        missing = english_keys - translated_keys
        extra = translated_keys - english_keys
        placeholder_errors = sum(
            sorted(PLACEHOLDER_RE.findall(source)) != sorted(PLACEHOLDER_RE.findall(translated[key]))
            for key, source in english.items()
            if key in translated
        )
        complete = not missing and not extra and not placeholder_errors
        report[folder] = {
            "keys": len(translated),
            "missing": len(missing),
            "extra": len(extra),
            "placeholder_errors": placeholder_errors,
            "complete": complete,
        }
        if complete and language not in REVIEW_REQUIRED:
            full.add(language)

    return sorted(full), report


def write_coverage_kt(full_languages: list[str]) -> None:
    lines = [
        "package com.kabirinvents.kabirlauncher",
        "",
        "/** Language subtags with complete, placeholder-safe locale packs. */",
        "internal object KabirLanguageCoverage {",
        "    val fullTags: Set<String> = setOf(",
    ]
    lines.extend(f'        "{language}",' for language in full_languages)
    lines.extend(("    )", "}", ""))
    COVERAGE_KT.write_text("\n".join(lines), encoding="utf-8")


def main() -> None:
    english = parse_strings(RES / "values/strings.xml")
    full, report = audit_packs(english)
    COVERAGE_JSON.parent.mkdir(parents=True, exist_ok=True)
    COVERAGE_JSON.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    write_coverage_kt(full)
    print(f"Complete resource packs: {sum(bool(item['complete']) for item in report.values())}/{len(report)}")
    print(f"Full language subtags: {len(full)}")
    if REVIEW_REQUIRED:
        print(f"Still marked Partial for translation review: {', '.join(sorted(REVIEW_REQUIRED))}")
    for folder, item in report.items():
        if not item["complete"]:
            print(
                f"INCOMPLETE {folder}: missing={item['missing']} extra={item['extra']} "
                f"placeholders={item['placeholder_errors']}"
            )


if __name__ == "__main__":
    main()
