#!/usr/bin/env python3
"""Generate KabirUiEnglishLookup.kt from values/strings.xml (+ optional english_to_key)."""
from __future__ import annotations

import json
import re
import xml.sax.saxutils as xml
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app/src/main/res"
STRINGS = RES / "values/strings.xml"
MAP = ROOT / "app/src/main/assets-app/i18n/english_to_key.json"
OUT = ROOT / "app/src/main/java/com/kabirinvents/kabirlauncher/KabirUiEnglishLookup.kt"

STRING_RE = re.compile(
    r'<string\s+name="([^"]+)"[^>]*>(.*?)</string>',
    re.DOTALL,
)

# Extra English UI strings still passed dynamically (setup / changelog).
EXTRA: dict[str, str] = {
    "Start setup": "start_setup",
    "Finish setup": "finish_setup",
    "Applying setup…": "applying_setup",
    "New": "label_new",
    "tap to read": "tap_to_read",
    "See what changed · tap to read": "see_what_changed_tap_to_read",
    "Home edit that feels like One UI": "home_edit_that_feels_like_one_ui",
    "Dock stays while editing, remove with ×, and a Wallpaper · Widgets · Apps · Settings tray.": "dock_stays_while_editing_remove_with_x",
    "A quieter home screen": "a_quieter_home_screen",
    "No always-on settings gear — wallpaper leads until you edit.": "no_always_on_settings_gear",
    "System-style drawer and search": "system_style_drawer_and_search",
    "Translucent drawer over wallpaper, slimmer Quick Search, and rounded recent chips.": "translucent_drawer_over_wallpaper",
    "Rounded Kabir look": "rounded_kabir_look",
    "Pine glass chrome, continuous squircle icons, bubble folders, and matching widget frames.": "pine_glass_chrome_continuous_squircle",
}


def unescape(s: str) -> str:
    s = xml.unescape(s)
    s = s.replace("\\'", "'").replace('\\"', '"').replace("\\n", "\n")
    return s


def kotlin_escape(s: str) -> str:
    return (
        s.replace("\\", "\\\\")
        .replace('"', '\\"')
        .replace("\n", "\\n")
        .replace("\r", "")
        .replace("$", "\\$")
    )


def xml_escape_text(s: str) -> str:
    return (
        xml.escape(s, {"'": "\\'", '"': '\\"'})
        .replace("\n", "\\n")
    )


def parse_strings(path: Path) -> dict[str, str]:
    """name -> english text"""
    text = path.read_text(encoding="utf-8")
    out: dict[str, str] = {}
    for name, body in STRING_RE.findall(text):
        out[name] = unescape(body)
    return out


def ensure_extras(names_to_text: dict[str, str]) -> list[tuple[str, str]]:
    """Return (name, english) pairs that must be inserted into strings.xml."""
    needed: list[tuple[str, str]] = []
    for english, name in EXTRA.items():
        if name not in names_to_text:
            needed.append((name, english))
            names_to_text[name] = english
    return needed


def insert_into_strings_xml(needed: list[tuple[str, str]]) -> None:
    if not needed:
        return
    text = STRINGS.read_text(encoding="utf-8")
    block = "\n".join(
        f'    <string name="{name}">{xml_escape_text(english)}</string>'
        for name, english in needed
    )
    if "</resources>" not in text:
        raise SystemExit("strings.xml missing </resources>")
    STRINGS.write_text(
        text.replace("</resources>", block + "\n</resources>", 1),
        encoding="utf-8",
    )
    print(f"Added {len(needed)} strings to values/strings.xml")


def insert_into_locale_files(needed: list[tuple[str, str]]) -> None:
    if not needed:
        return
    block = "\n".join(
        f'    <string name="{name}">{xml_escape_text(english)}</string>'
        for name, english in needed
    )
    for folder in sorted(RES.glob("values-*")):
        path = folder / "strings_ui.xml"
        if not path.exists():
            continue
        text = path.read_text(encoding="utf-8")
        missing = [(n, e) for n, e in needed if f'name="{n}"' not in text]
        if not missing:
            continue
        b = "\n".join(
            f'    <string name="{n}">{xml_escape_text(e)}</string>' for n, e in missing
        )
        path.write_text(
            text.replace("</resources>", b + "\n</resources>", 1),
            encoding="utf-8",
        )
    print(f"Synced extras into locale strings_ui.xml files")


def main() -> None:
    by_name = parse_strings(STRINGS)
    needed = ensure_extras(by_name)
    insert_into_strings_xml(needed)
    insert_into_locale_files(needed)

    # english -> name (prefer EXTRA / explicit map; then reverse strings.xml)
    english_to_name: dict[str, str] = dict(EXTRA)
    if MAP.exists():
        for eng, key in json.loads(MAP.read_text(encoding="utf-8")).items():
            english_to_name.setdefault(eng, key)

    for name, eng in by_name.items():
        english_to_name.setdefault(eng, name)

    # Keep only names that exist in resources
    existing = set(by_name)
    pairs: list[tuple[str, str]] = []
    seen_eng: set[str] = set()
    for eng, name in sorted(english_to_name.items(), key=lambda kv: kv[0]):
        if name not in existing or eng in seen_eng:
            continue
        seen_eng.add(eng)
        pairs.append((eng, name))

    # Keep each generated `when` comfortably below the JVM's 64 KB method limit.
    chunk_size = 100
    chunks = [pairs[i:i + chunk_size] for i in range(0, len(pairs), chunk_size)]

    lines = [
        "package com.kabirinvents.kabirlauncher",
        "",
        "import androidx.annotation.StringRes",
        "",
        "/** Resolve English UI text that is still passed as a String via R.string. */",
        "internal fun uiText(english: String): String {",
        "    val id = englishStringId(english) ?: return english",
        "    return uiString(id).ifBlank { english }",
        "}",
        "",
        "internal fun englishStringId(english: String): Int? {",
    ]
    for index in range(len(chunks)):
        lines.append(f"    englishStringIdPart{index}(english)?.let {{ return it }}")
    lines += ["    return null", "}", ""]

    for index, chunk in enumerate(chunks):
        lines += [
            "@StringRes",
            f"private fun englishStringIdPart{index}(english: String): Int? = when (english) {{",
        ]
        lines.extend(
            f'    "{kotlin_escape(eng)}" -> R.string.{name}'
            for eng, name in chunk
        )
        lines += ["    else -> null", "}", ""]

    OUT.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"Wrote {OUT.name} with {len(pairs)} entries across {len(chunks)} lookup methods")


if __name__ == "__main__":
    main()
