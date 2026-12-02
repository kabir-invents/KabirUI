#!/usr/bin/env python3
from __future__ import annotations

import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app/src/main/res"
CACHE = ROOT / "work/i18n_resource_cache"


def fix_text(v: str) -> str:
    v = v.replace("$titleርዕስ", "$title")
    v = v.replace("عنوان $", "$title")
    v = v.replace("القطعة عنوان $", "$title")
    v = re.sub(r"(\$title)(\w)", r"\1 \2", v)
    v = re.sub(r"(\w)(\$title)", r"\1 \2", v)
    v = v.replace("$titel", "$title")
    return v


def main() -> None:
    for folder in ("am", "ar", "af", "az", "b+fil"):
        xml = RES / f"values-{folder}" / "strings_ui.xml"
        if xml.exists():
            raw = xml.read_text(encoding="utf-8")
            fixed = fix_text(raw)
            if fixed != raw:
                xml.write_text(fixed, encoding="utf-8")
                print("xml", folder)
        cache = CACHE / f"{folder}.json"
        if cache.exists():
            data = json.loads(cache.read_text(encoding="utf-8"))
            changed = 0
            for k, v in list(data.items()):
                nv = fix_text(v)
                if nv != v:
                    data[k] = nv
                    changed += 1
            cache.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
            print("cache", folder, changed)


if __name__ == "__main__":
    main()
