#!/usr/bin/env python3
"""Translate active locale folders in priority order. Resumable via cache."""
from __future__ import annotations

import subprocess
import sys
from pathlib import Path

from major_languages import translate_folders

ROOT = Path(__file__).resolve().parents[1]

# Translate these resource folders first (high demand).
PRIORITY = [
    "es", "pt-rBR", "pt", "fr", "de", "hi", "in", "ja", "ko", "zh-rCN", "zh-rTW", "zh-rHK",
    "ar", "ru", "tr", "vi", "th", "ms", "b+fil", "bn", "ur", "fa", "it", "pl", "nl", "uk",
    "af", "am", "az",  # finish active locale packs
]


def ordered_folders() -> list[str]:
    all_folders = list(translate_folders().keys())
    seen = set()
    out: list[str] = []
    for f in PRIORITY + sorted(all_folders):
        if f in all_folders and f not in seen:
            seen.add(f)
            out.append(f)
    return out


def main() -> None:
    folders = ordered_folders()
    delay = float(sys.argv[1]) if len(sys.argv) > 1 else 0.22
    print(f"Translating {len(folders)} locales, delay={delay}s", flush=True)
    # One locale at a time keeps rate limits calmer and flushes Full tags sooner.
    for folder in folders:
        print(f"\n=== {folder} ===", flush=True)
        cmd = [
            sys.executable,
            str(ROOT / "scripts" / "translate_strings_ui.py"),
            folder,
            "--workers",
            "1",
            "--delay",
            str(delay),
        ]
        result = subprocess.run(cmd, cwd=str(ROOT / "scripts"))
        if result.returncode != 0:
            print(f"WARN {folder} exited {result.returncode}", flush=True)
        subprocess.run([sys.executable, str(ROOT / "scripts" / "sync_languages.py")], cwd=str(ROOT / "scripts"))


if __name__ == "__main__":
    main()
