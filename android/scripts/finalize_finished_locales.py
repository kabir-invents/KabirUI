#!/usr/bin/env python3
"""Refresh locale XMLs from complete caches without deleting resource folders."""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app/src/main/res"
CACHE = ROOT / "work/i18n_resource_cache"
STRING_RE = re.compile(r'<string\s+name="([^"]+)"[^>]*>(.*?)</string>', re.DOTALL)
PH_RE = re.compile(r"\$[A-Za-z_][A-Za-z0-9_]*")

FINISHED = tuple(sorted(
    path.parent.name.removeprefix("values-")
    for path in RES.glob("values-*/strings_ui.xml")
))

MOJIBAKE = [
    ("Â·", "·"),
    ("â¦", "…"),
    ("â¦", "…"),
    ("â", "–"),
    ("â", "—"),
    ("â", "“"),
    ("â", "”"),
    ("â", "’"),
    ("â", "‘"),
    ("AâZ", "A–Z"),
    ("AâZ", "A–Z"),
]


def unescape(s: str) -> str:
    return (
        s.replace("\\'", "'")
        .replace('\\"', '"')
        .replace("\\n", "\n")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")
        .replace("&quot;", '"')
        .replace("&apos;", "'")
    )


def escape_android(s: str) -> str:
    s = s.replace("\\", "\\\\")
    s = (
        s.replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace('"', '\\"')
        .replace("'", "\\'")
    )
    return s.replace("\n", "\\n")


def parse_file(path: Path) -> dict[str, str]:
    return {n: unescape(b) for n, b in STRING_RE.findall(path.read_text(encoding="utf-8"))}


def fix_mojibake(text: str) -> str:
    for bad, good in MOJIBAKE:
        text = text.replace(bad, good)
    return text


def restore_placeholders(en: str, tr: str) -> str:
    needed = PH_RE.findall(en)
    out = tr.replace("$titel", "$title").replace("$Titel", "$title")
    out = re.sub(r"(\$title)(\w)", r"\1 \2", out)
    for ph in needed:
        if ph in out:
            continue
        if ph not in out:
            en_i = en.find(ph)
            if en_i <= len(en) * 0.25:
                out = f"{ph} {out}".strip()
            else:
                out = f"{out} {ph}".strip()
    return out


def write_locale(path: Path, locale_tag: str, pairs: dict[str, str], order: list[str]) -> None:
    lines = [
        '<?xml version="1.0" encoding="utf-8"?>',
        "<resources>",
        f"    <!-- Finished UI catalog ({locale_tag}) -->",
    ]
    for name in order:
        if name not in pairs:
            continue
        lines.append(f'    <string name="{name}">{escape_android(pairs[name])}</string>')
    lines.append("</resources>")
    lines.append("")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text("\n".join(lines), encoding="utf-8")


def main() -> int:
    english = parse_file(RES / "values/strings.xml")
    order = list(english.keys())

    for folder in FINISHED:
        cache_path = CACHE / f"{folder}.json"
        if not cache_path.exists():
            print(f"MISSING cache {folder}", flush=True)
            continue
        cache = json.loads(cache_path.read_text(encoding="utf-8"))
        missing = [name for name in order if not isinstance(cache.get(name), str)]
        if missing:
            print(f"SKIP {folder}: cache is missing {len(missing)} strings", flush=True)
            continue
        pairs: dict[str, str] = {}
        for name in order:
            raw = cache[name]
            pairs[name] = restore_placeholders(english[name], fix_mojibake(raw))
        out = RES / f"values-{folder}" / "strings_ui.xml"
        write_locale(out, folder, pairs, order)
        translated = sum(1 for n, t in pairs.items() if t != english[n])
        print(f"WROTE {folder}: {translated}/{len(pairs)}", flush=True)

    print("Done. Locale folders were preserved.", flush=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())
