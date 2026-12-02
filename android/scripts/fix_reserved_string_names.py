#!/usr/bin/env python3
from __future__ import annotations

import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
STRINGS = ROOT / "app/src/main/res/values/strings.xml"
RES = ROOT / "app/src/main/res"
JAVA = ROOT / "app/src/main/java"
LOOKUP = ROOT / "app/src/main/java/com/kabirinvents/kabirlauncher/KabirUiEnglishLookup.kt"

KEYWORDS = {
    "else", "when", "for", "if", "while", "do", "return", "class", "object", "fun",
    "val", "var", "true", "false", "null", "in", "is", "as", "try", "catch",
    "finally", "throw", "import", "package", "this", "super", "break", "continue",
    "new", "switch", "case", "default", "void", "int", "long", "float", "double",
    "boolean", "char", "byte", "short", "public", "private", "protected", "static",
    "final", "abstract", "interface", "extends", "implements", "throws", "native",
    "synchronized", "volatile", "transient", "const", "goto",
}


def main() -> None:
    text = STRINGS.read_text(encoding="utf-8")
    names = re.findall(r'<string\s+name="([^"]+)"', text)
    bad = sorted({n for n in names if n in KEYWORDS or (n and n[0].isdigit())})
    if not bad:
        print("No reserved names")
        return
    renames = {n: f"str_{n}" for n in bad}
    resource_files = [STRINGS, *RES.glob("values-*/*.xml")]
    changed_resource_files = 0
    for path in resource_files:
        if not path.is_file():
            continue
        text = path.read_text(encoding="utf-8")
        updated = text
        for old, new in renames.items():
            updated = updated.replace(f'name="{old}"', f'name="{new}"')
        if updated != text:
            path.write_text(updated, encoding="utf-8")
            changed_resource_files += 1

    changed_source_files = 0
    for path in JAVA.rglob("*.kt"):
        text = path.read_text(encoding="utf-8")
        updated = text
        for old, new in renames.items():
            updated = updated.replace(f"R.string.{old}", f"R.string.{new}")
        if updated != text:
            path.write_text(updated, encoding="utf-8")
            changed_source_files += 1

    print(
        f"Renamed {len(renames)} reserved resource names in "
        f"{changed_resource_files} resource files and {changed_source_files} Kotlin files: {renames}"
    )


if __name__ == "__main__":
    main()
