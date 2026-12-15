#!/usr/bin/env python3
"""Capture live KabirUI 6.0.0 screenshots from a connected Android emulator/device."""
from __future__ import annotations

import json
import re
import shutil
import subprocess
import sys
import tempfile
import time
import xml.etree.ElementTree as ET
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


def set_time_0606() -> None:
    adb("root", check=False)
    time.sleep(0.5)
    adb("shell", "settings", "put", "global", "auto_time", "0", check=False)
    adb("shell", "date", "120306062026.00", check=False)
    adb("shell", "am", "broadcast", "-a", "android.intent.action.TIME_SET", check=False)


def ensure_3_widgets_and_8_apps() -> None:
    """Ensure Home page 0 has Clock (4x2), Battery (2x1), Weather (2x1), and 8 apps."""
    raw = adb("shell", "run-as", PKG, "cat", "shared_prefs/launcher.xml", check=False)
    if "<map>" not in raw:
        return
    try:
        root = ET.fromstring(raw)
    except ET.ParseError:
        return

    # Find existing dock apps / all apps from items
    items_el = None
    dock_el = None
    for child in root:
        if child.attrib.get("name") == "items":
            items_el = child
        elif child.attrib.get("name") == "dock":
            dock_el = child

    existing_apps = []
    if items_el is not None and items_el.text:
        try:
            for it in json.loads(items_el.text):
                if it.get("kind") == "app" and it.get("key") and it["key"] not in existing_apps:
                    existing_apps.append(it["key"])
        except Exception:
            pass

    dock_apps = []
    if dock_el is not None and dock_el.text:
        try:
            dock_apps = json.loads(dock_el.text)
        except Exception:
            pass

    # Query launcher activities on device to fill 8 home apps distinct from dock if needed
    pm_out = adb("shell", "cmd", "package", "query-activities", "--brief", "-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER", check=False)
    candidates = []
    for ln in pm_out.splitlines():
        ln = ln.strip()
        if "/" in ln and PKG not in ln and not ln.startswith("priority"):
            pkg_cls = ln.split()[0]
            if pkg_cls not in dock_apps and pkg_cls not in candidates:
                candidates.append(pkg_cls)

    home_apps = (existing_apps + [c for c in candidates if c not in existing_apps])[:8]

    new_items = [
        {"id": "clock", "kind": "clock", "page": 0, "x": 0, "y": 0, "w": 4, "h": 2},
        {"id": "battery", "kind": "battery", "page": 0, "x": 0, "y": 2, "w": 2, "h": 1},
        {
            "id": "weather",
            "kind": "weather",
            "page": 0,
            "x": 2,
            "y": 2,
            "w": 2,
            "h": 1,
            "settingsJson": json.dumps({"place": "Singapore", "source": "manual"}),
        },
    ]
    for idx, app_key in enumerate(home_apps):
        new_items.append({
            "id": f"home_app_{idx}",
            "kind": "app",
            "key": app_key,
            "page": 0,
            "x": idx % 4,
            "y": 4 + (idx // 4),
            "w": 1,
            "h": 1,
        })

    if items_el is not None:
        items_el.text = json.dumps(new_items)
    else:
        el = ET.SubElement(root, "string", {"name": "items"})
        el.text = json.dumps(new_items)

    # Set weather_place and update home_modes_v1 snapshots too
    for k, v in [("weather_place", "Singapore"), ("weather_source", "manual")]:
        found = next((c for c in root if c.attrib.get("name") == k), None)
        if found is None:
            found = ET.SubElement(root, "string", {"name": k})
        found.text = v

    modes_el = next((c for c in root if c.attrib.get("name") == "home_modes_v1"), None)
    if modes_el is not None and modes_el.text:
        try:
            modes = json.loads(modes_el.text)
            for m in modes:
                if isinstance(m, dict) and isinstance(m.get("snapshot"), str):
                    try:
                        snap = json.loads(m["snapshot"])
                        if isinstance(snap, dict) and not snap.get("private_mode"):
                            snap["items"] = json.dumps(new_items) if isinstance(snap.get("items"), str) else new_items
                            snap["weather_place"] = "Singapore"
                            snap["weather_source"] = "manual"
                            m["snapshot"] = json.dumps(snap)
                    except Exception:
                        pass
            modes_el.text = json.dumps(modes)
        except Exception:
            pass

    updated = ET.tostring(root, encoding="unicode")
    subprocess.run(
        [ADB, "shell", "run-as", PKG, "sh", "-c", "cat > shared_prefs/launcher.xml"],
        input=updated,
        text=True,
        check=False,
        timeout=30,
    )


def capture(out_path: Path) -> None:
    out_path.parent.mkdir(parents=True, exist_ok=True)
    data = adb_bytes("exec-out", "screencap", "-p")
    out_path.write_bytes(data)
    print(f"Saved {out_path} ({len(data)} bytes)", flush=True)


def main() -> int:
    out_dir = Path(sys.argv[1] if len(sys.argv) > 1 else "android/app/build/reports/screenshots")

    set_time_0606()
    adb("shell", "cmd", "role", "add-role-holder", "android.app.role.HOME", PKG, check=False)
    adb("shell", "am", "force-stop", PKG, check=False)
    time.sleep(0.5)
    adb("shell", "am", "start", "-n", ACTIVITY)
    time.sleep(2.5)

    picked_aurora = False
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
        if "Weather city" in xml and "Do later" in xml:
            tap_if_present(xml, "Do later")
            continue
        if "Pick your most-used apps" in xml and "Choose myself" in xml:
            tap_if_present(xml, "Choose myself")
            continue
        if "Pick your apps" in xml or "Pick your most-used apps" in xml:
            for app_name in ("Calendar", "Camera", "Chrome", "Clock"):
                tap_if_present(xml, app_name)
                xml = dump_ui()
            tap_if_present(xml, "Continue", "Arrange apps")
            continue
        if "Wallpaper Market" in xml and not picked_aurora:
            if tap_if_present(xml, "Nature"):
                xml = dump_ui()
            if tap_if_present(xml, "Aurora"):
                picked_aurora = True
                continue
        if tap_if_present(
            xml,
            "Set wallpaper",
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

    # Enforce 3 widgets (Clock, Battery, Weather) + 8 apps on Home page 0 and 06:06 clock
    adb("shell", "am", "force-stop", PKG, check=False)
    ensure_3_widgets_and_8_apps()
    set_time_0606()
    adb("shell", "am", "start", "-n", ACTIVITY)
    time.sleep(3.5)

    # Dismiss any top banner (What's new / Ko-fi)
    for _ in range(2):
        xml = dump_ui()
        if "What’s new" in xml or "What's new" in xml or "Support KabirUI" in xml:
            adb("shell", "input", "tap", "965", "285", check=False)
            time.sleep(0.8)
        else:
            break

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
