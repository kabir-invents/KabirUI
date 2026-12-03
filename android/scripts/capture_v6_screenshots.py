#!/usr/bin/env python3
"""Capture live KabirUI 6.0.0 screenshots from a connected Android emulator/device."""
from __future__ import annotations

import os
import shutil
import subprocess
import sys
import time
from pathlib import Path

ADB = shutil.which("adb") or "adb"
PKG = "com.kabirinvents.kabirlauncher"
ACTIVITY = f"{PKG}/.MainActivity"


def adb_bytes(*args: str) -> bytes:
    p = subprocess.run([ADB, *args], capture_output=True, check=True, timeout=60)
    return p.stdout


def adb(*args: str, check: bool = True) -> str:
    p = subprocess.run([ADB, *args], capture_output=True, text=True, timeout=60)
    if check and p.returncode != 0:
        raise RuntimeError(f"adb {' '.join(args)} failed: {p.stderr}")
    return p.stdout


def capture(out_path: Path) -> None:
    out_path.parent.mkdir(parents=True, exist_ok=True)
    data = adb_bytes("exec-out", "screencap", "-p")
    out_path.write_bytes(data)
    print(f"Saved {out_path} ({len(data)} bytes)", flush=True)


def main() -> int:
    out_dir = Path(sys.argv[1] if len(sys.argv) > 1 else "android/app/build/reports/screenshots")
    # Ensure we are on Home screen
    adb("shell", "am", "start", "-n", ACTIVITY)
    time.sleep(2.5)
    capture(out_dir / "launcher_real_home.png")

    # Swipe up to open App Drawer
    adb("shell", "input", "swipe", "540", "1850", "540", "550", "250")
    time.sleep(1.5)
    capture(out_dir / "launcher_live_drawer.png")

    # Return to Home screen
    adb("shell", "input", "keyevent", "4")
    time.sleep(1.2)

    # Swipe down / open Quick Search
    adb("shell", "input", "swipe", "540", "650", "540", "1450", "250")
    time.sleep(1.5)
    capture(out_dir / "launcher_live_search.png")
    return 0


if __name__ == "__main__":
    sys.exit(main())
