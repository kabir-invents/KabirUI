#!/usr/bin/env python3
"""Capture live KabirUI 6.0.0 screenshots from a connected Android emulator/device."""
from __future__ import annotations

import re
import shutil
import subprocess
import sys
import tempfile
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


def dump_ui(retries: int = 4) -> str:
    remote = "/sdcard/kabir_ss_ui.xml"
    for _ in range(retries):
        adb("shell", "rm", "-f", remote, check=False)
        adb("shell", "uiautomator", "dump", remote, check=False)
        with tempfile.TemporaryDirectory() as td:
            local = Path(td) / "ui.xml"
            adb("pull", remote, str(local), check=False)
            if local.exists():
                content = local.read_text(encoding="utf-8", errors="ignore")
                if "<node" in content:
                    return content
        time.sleep(1.0)
    return ""


def find_node(xml: str, text: str) -> tuple[int, int] | None:
    for m in re.finditer(r"<node\b[^>]*>", xml):
        tag = m.group(0)
        tm = re.search(r'text="([^"]*)"', tag)
        val = tm.group(1) if tm else ""
        if text.lower() in val.lower():
            bm = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', tag)
            if bm:
                x1, y1, x2, y2 = map(int, bm.groups())
                return (x1 + x2) // 2, (y1 + y2) // 2
    return None


def tap_if_present(xml: str, *labels: str) -> bool:
    for label in labels:
        hit = find_node(xml, label)
        if hit:
            adb("shell", "input", "tap", str(hit[0]), str(hit[1]), check=False)
            time.sleep(1.1)
            return True
    return False


def capture(out_path: Path) -> None:
    out_path.parent.mkdir(parents=True, exist_ok=True)
    data = adb_bytes("exec-out", "screencap", "-p")
    out_path.write_bytes(data)
    print(f"Saved {out_path} ({len(data)} bytes)", flush=True)


def main() -> int:
    out_dir = Path(sys.argv[1] if len(sys.argv) > 1 else "android/app/build/reports/screenshots")

    # Hide status bar and set system clock to 06:06
    adb("root", check=False)
    time.sleep(1.0)
    adb("shell", "settings", "put", "global", "policy_control", "immersive.status=*", check=False)
    adb("shell", "settings", "put", "global", "auto_time", "0", check=False)
    adb("shell", "date", "120306062026.00", check=False)
    adb("shell", "am", "broadcast", "-a", "android.intent.action.TIME_SET", check=False)

    # Grant HOME role so KabirUI is recognized as default launcher
    adb("shell", "cmd", "role", "add-role-holder", "android.app.role.HOME", PKG, check=False)
    adb("shell", "am", "force-stop", PKG, check=False)
    time.sleep(0.5)
    adb("shell", "am", "start", "-n", ACTIVITY)
    time.sleep(2.5)

    kept_aurora = False
    for _ in range(70):
        xml = dump_ui()
        if not xml:
            continue
        if "I agree to the Privacy Policy" in xml:
            tap_if_present(xml, "I agree to the Privacy Policy")
            xml = dump_ui()
            tap_if_present(xml, "I agree to the Terms of Use")
            xml = dump_ui()
            tap_if_present(xml, "Agree and continue")
            continue
        if "Pick your most-used apps" in xml:
            tap_if_present(xml, "Choose myself")
            continue
        if "Pick your apps" in xml:
            for app_name in ("Calendar", "Camera", "Chrome", "Clock", "Contacts", "Drive", "Files", "Gmail"):
                tap_if_present(xml, app_name)
                xml = dump_ui()
            adb("shell", "input", "swipe", "540", "1600", "540", "650", "250")
            time.sleep(0.8)
            xml = dump_ui()
            for app_name in ("Maps", "Messages", "Phone", "Photos"):
                tap_if_present(xml, app_name)
                xml = dump_ui()
            tap_if_present(xml, "Arrange apps")
            continue
        if "Wallpaper Market" in xml and not kept_aurora:
            if tap_if_present(xml, "Keep current"):
                kept_aurora = True
                continue
        if tap_if_present(
            xml,
            "Finish setup",
            "Use this home mode",
            "Start setup",
            "Continue with KabirUI",
            "Get started",
            "Continue",
            "Next",
            "Apply",
            "Finish",
            "Done",
            "Skip",
        ):
            continue
        break

    time.sleep(1.5)
    # Dismiss Ko-fi banner if visible on Home screen
    xml = dump_ui()
    if "Support KabirUI on Ko-fi" in xml:
        adb("shell", "input", "tap", "955", "195", check=False)
        time.sleep(0.8)

    capture(out_dir / "launcher_real_home.png")

    # Swipe up to open App Drawer and switch to Utilities tab
    adb("shell", "input", "swipe", "540", "1850", "540", "550", "250")
    time.sleep(1.5)
    xml = dump_ui()
    tap_if_present(xml, "Utilities")
    time.sleep(1.0)
    capture(out_dir / "launcher_live_drawer.png")

    # Return to Home screen
    adb("shell", "input", "keyevent", "4")
    time.sleep(1.2)

    # Open Quick Search
    adb("shell", "input", "swipe", "540", "650", "540", "1450", "250")
    time.sleep(1.5)
    capture(out_dir / "launcher_live_search.png")
    return 0


if __name__ == "__main__":
    sys.exit(main())
