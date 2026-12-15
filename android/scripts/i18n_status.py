#!/usr/bin/env python3
"""Show live resource completeness against the English string catalog."""
from __future__ import annotations

from pathlib import Path

from sync_languages import RES, audit_packs, parse_strings

CACHE = Path(__file__).resolve().parents[1] / "work/i18n_resource_cache"

english = parse_strings(RES / "values/strings.xml")
full, report = audit_packs(english)
complete = sum(bool(item["complete"]) for item in report.values())
print(f"source_strings={len(english)}")
print(f"complete_packs={complete}/{len(report)}")
print(f"full_language_subtags={len(full)}")
print(f"cache_files={len(list(CACHE.glob('*.json')))}")
for folder, item in report.items():
    print(
        f"{folder}: {item['keys']}/{len(english)} keys, "
        f"missing={item['missing']}, extra={item['extra']}, "
        f"placeholder_errors={item['placeholder_errors']}, complete={item['complete']}"
    )
