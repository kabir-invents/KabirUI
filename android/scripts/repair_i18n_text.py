#!/usr/bin/env python3
"""Repair placeholder corruption and UTF-8 mojibake in strings_ui + caches."""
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

# Common UTF-8 sequences mis-decoded as Latin-1/cp1252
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

# MT often translates the token name itself
PH_ALIASES = {
    "$title": ["$titel", "$Titel", "$TITEL", "$titre", "$titulo", "$titolo", "$başlık", "$sarlavha"],
}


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
    if not needed:
        return tr
    out = tr
    for ph in needed:
        if ph in out:
            continue
        for alias in PH_ALIASES.get(ph, []):
            if alias in out:
                out = out.replace(alias, ph)
                break
        if ph in out:
            continue
        name = ph[1:]
        # "$ title" / "title $" / "عنوان $" style breakage
        patterns = [
            rf"\${name}\b",
            rf"\${{\s*{name}\s*}}",
            rf"\${name[:1]}\s+{re.escape(name[1:])}" if len(name) > 1 else None,
            rf"\${name}\s*",
            rf"{re.escape(name)}\s*\$",
            rf"\$\s*{re.escape(name)}",
        ]
        replaced = False
        for pat in patterns:
            if not pat:
                continue
            new, n = re.subn(pat, ph, out, count=1, flags=re.IGNORECASE)
            if n:
                out = new
                replaced = True
                break
        if replaced and ph in out:
            continue
        # Arabic / spaced dollar leftovers: "... $" at end with English word nearby
        if re.search(r"\$\s*$", out) or re.search(r"\$\s+", out):
            out = re.sub(r"\$\s*", ph + " ", out, count=1).replace(ph + " ", ph, 1)
            # cleanup double spaces
            out = re.sub(r"\s{2,}", " ", out).strip()
        if ph not in out:
            # Insert placeholder where English had it (prefix/suffix heuristic)
            en_i = en.find(ph)
            if en_i <= len(en) * 0.25:
                out = f"{ph} {out}".strip()
            elif en_i >= len(en) * 0.75:
                out = f"{out} {ph}".strip()
            else:
                out = f"{out} {ph}".strip()
    # Deduplicate accidental double placeholders
    for ph in set(needed):
        while out.count(ph) > en.count(ph) and out.count(ph) > 1:
            out = out.replace(ph, "", 1).replace("  ", " ").strip()
    return out


def write_locale(path: Path, locale_tag: str, pairs: dict[str, str], order: list[str]) -> None:
    lines = [
        '<?xml version="1.0" encoding="utf-8"?>',
        "<resources>",
        f"    <!-- UI catalog ({locale_tag}) — Android resource translations -->",
    ]
    seen = set()
    for name in order:
        if name not in pairs:
            continue
        seen.add(name)
        lines.append(f'    <string name="{name}">{escape_android(pairs[name])}</string>')
    for name, text in sorted(pairs.items()):
        if name not in seen:
            lines.append(f'    <string name="{name}">{escape_android(text)}</string>')
    lines.append("</resources>")
    lines.append("")
    path.write_text("\n".join(lines), encoding="utf-8")


def repair_map(english: dict[str, str], data: dict[str, str]) -> tuple[dict[str, str], int]:
    fixed = 0
    out = {}
    for name, text in data.items():
        en = english.get(name, "")
        new = fix_mojibake(text)
        if en:
            new2 = restore_placeholders(en, new)
            new = new2
        if new != text:
            fixed += 1
        out[name] = new
    return out, fixed


def main() -> int:
    en_path = RES / "values/strings.xml"
    raw_en = en_path.read_text(encoding="utf-8")
    fixed_en = fix_mojibake(raw_en)
    if fixed_en != raw_en:
        en_path.write_text(fixed_en, encoding="utf-8")
        print("English source mojibake repaired in-place", flush=True)
    english = parse_file(en_path)

    total_fixed = 0
    for cache_path in sorted(CACHE.glob("*.json")):
        data = json.loads(cache_path.read_text(encoding="utf-8"))
        repaired, n = repair_map(english, data)
        cache_path.write_text(json.dumps(repaired, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print(f"cache {cache_path.stem}: {n} fixed", flush=True)
        total_fixed += n
        # rewrite XML if present
        folder = cache_path.stem
        xml_path = RES / f"values-{folder}" / "strings_ui.xml"
        if xml_path.exists():
            existing = parse_file(xml_path)
            merged = {**existing, **repaired}
            # prefer repaired cache values
            for k, v in repaired.items():
                merged[k] = v
            order = list(parse_file(xml_path).keys())
            for k in english:
                if k not in order:
                    order.append(k)
            # only keys that exist in merged and english catalog preferred
            pairs = {k: merged.get(k, english[k]) for k in order if k in merged or k in english}
            for k in order:
                if k in repaired:
                    pairs[k] = repaired[k]
                elif k in merged:
                    pairs[k] = fix_mojibake(restore_placeholders(english.get(k, ""), merged[k]))
            write_locale(xml_path, folder, pairs, order)

    # Also repair any translated XML without cache
    for xml_path in sorted(RES.glob("values-*/strings_ui.xml")):
        folder = xml_path.parent.name.removeprefix("values-")
        raw = parse_file(xml_path)
        # skip pure english stubs (majority identical)
        sample = list(raw.items())[:40]
        translatedish = sum(1 for k, v in sample if english.get(k) and v != english[k])
        if translatedish < 8:
            continue
        repaired, n = repair_map(english, raw)
        if n:
            order = list(raw.keys())
            write_locale(xml_path, folder, repaired, order)
            print(f"xml {folder}: {n} fixed", flush=True)
            total_fixed += n

    print(f"TOTAL fixes: {total_fixed}", flush=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())
