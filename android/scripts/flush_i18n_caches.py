#!/usr/bin/env python3
"""Write work/i18n_resource_cache/*.json into values-*/strings_ui.xml (English fill for gaps)."""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app/src/main/res"
CACHE = ROOT / "work/i18n_resource_cache"
STRING_RE = re.compile(r'<string\s+name="([^"]+)"[^>]*>(.*?)</string>', re.DOTALL)

SHIPPED = {"af", "am", "ar", "az", "bn", "b+fil"}


def unescape(s: str) -> str:
    return (
        s.replace("\\'", "'")
        .replace('\\"', '"')
        .replace("\\n", "\n")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")
        .replace("&quot;", '"')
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
    text = path.read_text(encoding="utf-8")
    return {n: unescape(b) for n, b in STRING_RE.findall(text)}


def write_locale(path: Path, merged: dict[str, str], order: list[str]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    lines = ['<?xml version="1.0" encoding="utf-8"?>', "<resources>"]
    for name in order:
        if name not in merged:
            continue
        lines.append(f'    <string name="{name}">{escape_android(merged[name])}</string>')
    lines.append("</resources>")
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")


def main() -> None:
    only = set(sys.argv[1:]) if len(sys.argv) > 1 else SHIPPED
    english = parse_file(RES / "values/strings.xml")
    order = list(english.keys())
    for cache_path in sorted(CACHE.glob("*.json")):
        folder = cache_path.stem
        if only and folder not in only:
            continue
        cache = {k: unescape(v) if isinstance(v, str) else v for k, v in json.loads(cache_path.read_text(encoding="utf-8")).items()}
        # Prefer already-translated cache; fall back to English
        merged = {n: cache.get(n, english[n]) for n in order}
        out = RES / f"values-{folder}" / "strings_ui.xml"
        write_locale(out, merged, order)
        translated = sum(1 for n, t in merged.items() if t != english.get(n))
        print(f"{folder}: {translated}/{len(merged)} translated (flushed)")


if __name__ == "__main__":
    main()
