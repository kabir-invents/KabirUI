#!/usr/bin/env python3
"""Smoke-test KabirLauncher on a connected emulator/device via adb + uiautomator."""
from __future__ import annotations

import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import time
import xml.etree.ElementTree as ET
from pathlib import Path

ADB = shutil.which("adb") or (
    str(Path(os.environ["ANDROID_HOME"]) / "platform-tools" / ("adb.exe" if os.name == "nt" else "adb"))
    if os.environ.get("ANDROID_HOME")
    else "adb"
)
PKG = "com.kabirinvents.kabirlauncher"
ACTIVITY = f"{PKG}/.MainActivity"
RESULTS: list[tuple[str, bool, str]] = []


def adb(*args: str, check: bool = True, timeout: int = 60) -> str:
    cmd = [ADB, *args]
    p = subprocess.run(cmd, capture_output=True, text=True, timeout=timeout)
    out = (p.stdout or "") + (p.stderr or "")
    if check and p.returncode != 0:
        raise RuntimeError(f"adb {' '.join(args)} failed ({p.returncode}): {out}")
    return out


def record(name: str, ok: bool, detail: str = "") -> None:
    RESULTS.append((name, ok, detail))
    status = "PASS" if ok else "FAIL"
    print(f"[{status}] {name}" + (f" — {detail}" if detail else ""), flush=True)


def dump_ui(retries: int = 8, delay: float = 1.5) -> str:
    remote = "/sdcard/kabir_ui.xml"
    for attempt in range(retries):
        adb("shell", "rm", "-f", remote, check=False)
        adb("shell", "uiautomator", "dump", remote, check=False)
        with tempfile.TemporaryDirectory() as td:
            local = Path(td) / "ui.xml"
            adb("pull", remote, str(local), check=False)
            if local.exists():
                content = local.read_text(encoding="utf-8", errors="ignore")
                if "isn't responding" in content or "has stopped" in content:
                    hit = find_node(content, text="Close app") or find_node(content, text="OK")
                    if hit:
                        tap_xy(hit[0], hit[1])
                        time.sleep(1.0)
                        continue
                if "<node" in content:
                    return content
        if attempt + 1 < retries:
            time.sleep(delay)
    return ""


def find_node(xml: str, text: str | None = None, desc: str | None = None, partial: bool = True):
    # Returns (cx, cy) center of first matching node bounds
    attrs = []
    if text:
        esc = re.escape(text)
        attrs.append(rf'text="[^"]*{esc}[^"]*"' if partial else rf'text="{esc}"')
    if desc:
        esc = re.escape(desc)
        attrs.append(rf'content-desc="[^"]*{esc}[^"]*"' if partial else rf'content-desc="{esc}"')
    pattern = r'<node[^>]*' + ".*" + ".*"
    for m in re.finditer(r"<node\b[^>]*>", xml):
        tag = m.group(0)
        ok = True
        if text:
            tm = re.search(r'text="([^"]*)"', tag)
            val = tm.group(1) if tm else ""
            if partial:
                if text not in val:
                    ok = False
            elif val != text:
                ok = False
        if desc and ok:
            dm = re.search(r'content-desc="([^"]*)"', tag)
            val = dm.group(1) if dm else ""
            if partial:
                if desc not in val:
                    ok = False
            elif val != desc:
                ok = False
        if not ok:
            continue
        bm = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', tag)
        if not bm:
            continue
        x1, y1, x2, y2 = map(int, bm.groups())
        return (x1 + x2) // 2, (y1 + y2) // 2, tag
    return None


def visible_texts(xml: str) -> list[str]:
    return [value for value in re.findall(r'text="([^"]+)"', xml) if value.strip()][:8]


def has_text(xml: str, label: str) -> bool:
    return find_node(xml, text=label, partial=False) is not None


def app_picker(xml: str) -> bool:
    return has_text(xml, "Pick your most-used apps") and "Auto (Digital Wellbeing)" in xml


def persist_state() -> tuple[bool, list, list]:
    prefs = adb("shell", "run-as", PKG, "cat", "shared_prefs/launcher.xml", check=False)
    try:
        root = ET.fromstring(prefs)
        onboarded = root.find("./boolean[@name='onboard_v2']")
        return (onboarded is not None and onboarded.get("value") == "true",
                json.loads(root.findtext("./string[@name='workspace_v2']", "[]")),
                json.loads(root.findtext("./string[@name='dock_v2']", "[]")))
    except (ET.ParseError, ValueError):
        return False, [], []


def tap_exact(xml: str, label: str, description: bool = False) -> bool:
    node = find_node(xml, desc=label, partial=False) if description else find_node(xml, text=label, partial=False)
    if not node:
        return False
    tap_xy(node[0], node[1])
    return True


def wait_for_screen(xml, matches, attempts: int = 3) -> str:
    for _ in range(attempts):
        if matches(xml):
            break
        time.sleep(0.8)
        xml = dump_ui()
    return xml


def tap_xy(x: int, y: int) -> None:
    adb("shell", "input", "tap", str(x), str(y))


def tap_text(text: str, wait: float = 1.0) -> bool:
    time.sleep(0.35)
    xml = dump_ui()
    hit = find_node(xml, text=text)
    if not hit:
        return False
    tap_xy(hit[0], hit[1])
    time.sleep(wait)
    return True


def pidof() -> str:
    return adb("shell", "pidof", PKG, check=False).strip()


def launch(clear: bool = False) -> None:
    if clear:
        adb("shell", "pm", "clear", PKG, check=False)
        time.sleep(0.8)
    adb("shell", "am", "force-stop", PKG, check=False)
    time.sleep(0.3)
    adb("logcat", "-c", check=False)
    adb("shell", "am", "start", "-n", ACTIVITY)
    time.sleep(2.5)


def fatal_in_log() -> str:
    out = adb("logcat", "-d", check=False)
    lines = [ln for ln in out.splitlines() if "FATAL EXCEPTION" in ln or "AndroidRuntime" in ln and PKG in ln]
    # Keep stack after last FATAL
    if "FATAL EXCEPTION" not in out:
        return ""
    idx = out.rfind("FATAL EXCEPTION")
    return out[idx : idx + 1200]


def main() -> int:
    devices = adb("devices")
    if "emulator-" not in devices and "device" not in devices:
        record("device_connected", False, "no device/emulator")
        return 1
    record("device_connected", True, devices.splitlines()[1] if len(devices.splitlines()) > 1 else "ok")

    # Fresh install path
    launch(clear=True)
    time.sleep(1.0)
    p = pidof()
    crash = fatal_in_log()
    record("fresh_launch_no_crash", bool(p) and not crash, crash[:200] if crash else f"pid={p}")

    xml = dump_ui()
    record("ui_dump_available", bool(xml) and "<node" in xml, f"chars={len(xml)}")

    welcome = wait_for_screen(xml, lambda x: "Introducing KabirUI 6" in x)
    on_welcome = "Introducing KabirUI 6" in welcome and not has_text(welcome, "English")
    record("fresh_welcome_uses_system_language", on_welcome, str(visible_texts(welcome)))
    tap_exact(welcome, "Next")
    legal = wait_for_screen(dump_ui(), lambda x: has_text(x, "Before you continue"))
    record("terms_after_welcome", has_text(legal, "Before you continue"), str(visible_texts(legal)))
    if tap_exact(legal, "Agree to the Privacy Policy", description=True):
        legal = dump_ui()
    if tap_exact(legal, "Agree to the Terms of Use", description=True):
        legal = dump_ui()
    tap_exact(legal, "Agree and continue")

    picker = wait_for_screen(dump_ui(), app_picker)
    record("direct_app_picker_and_optional_auto_pick", app_picker(picker), str(visible_texts(picker)))
    # Continue the manual option without granting Usage Access.
    if app_picker(picker):
        nodes = ET.fromstring(picker).iter("node")
        row = next((n for n in nodes if n.get("resource-id") == "setup_first_app_row" and n.get("clickable") == "true"), None)
        if row is not None:
            box = [int(i) for i in re.findall(r"\d+", row.get("bounds", ""))]
            if len(box) == 4:
                tap_xy((box[0] + box[2]) // 2, (box[1] + box[3]) // 2)
    picker = dump_ui()
    tap_exact(picker, "Continue")

    city = wait_for_screen(dump_ui(), lambda x: has_text(x, "Weather city"))
    record("weather_city_before_home", has_text(city, "Use device location")
           and has_text(city, "Auto") and has_text(city, "Manual")
           and not has_text(city, "Refresh interval"), str(visible_texts(city)))
    # Keep this smoke run offline and never grant a location permission.
    tap_exact(city, "Do later")
    drawer = wait_for_screen(dump_ui(), lambda x: has_text(x, "App drawer"))
    record("drawer_layout_choices", all(has_text(drawer, name) for name in ("Grid", "List", "App Library")),
           str(visible_texts(drawer)))
    tap_exact(drawer, "Continue")
    all_set = wait_for_screen(dump_ui(), lambda x: has_text(x, "All set"), attempts=6)
    record("all_set_without_arranging_apps", has_text(all_set, "All set"), str(visible_texts(all_set)))
    tap_exact(all_set, "Continue")
    home = wait_for_screen(dump_ui(), lambda x: has_text(x, "Choose a city"), attempts=6)
    onboarded, items, dock = persist_state()
    weather = [item for item in items if item.get("kind") == "weather" and item.get("page") == 0]
    record("fresh_home_weather_visible", has_text(home, "Choose a city") and len(weather) == 1, str(visible_texts(home)))
    record("fresh_home_and_dock_saved", onboarded and bool(dock) and bool(dock[0]), f"dock count={len(dock)}")

    prefs = ET.fromstring(adb("shell", "run-as", PKG, "cat", "shared_prefs/launcher.xml"))
    icons = json.loads(prefs.findtext("./string[@name='icon_config']", "{}"))
    drawer_config = json.loads(prefs.findtext("./string[@name='app_drawer_config_v1']", "{}"))
    record("grid_is_default", drawer_config.get("view") == "GRID")
    labels = prefs.find("./boolean[@name='labels']")
    record("fresh_icon_size_and_hidden_home_labels", abs(icons.get("scale", 0) - 1.15) < .001
           and labels is not None and labels.get("value") == "false")
    record("everyday_widgets", {"clock", "weather", "battery"}.issubset(
        {item.get("kind") for item in items if item.get("page") == 0}))
    launch(clear=False)
    home = wait_for_screen(dump_ui(), lambda x: has_text(x, "Choose a city"), attempts=6)
    reopened, items_after, dock_after = persist_state()
    record("relaunch_keeps_home_layout_and_weather", reopened and items == items_after and dock == dock_after and has_text(home, "Choose a city"), str(visible_texts(home)))
    record("launcher_process_alive_after_setup", bool(pidof()))

    # Final crash check
    crash = fatal_in_log()
    record("no_fatal_at_end", not crash, crash[:240] if crash else "clean")

    print("\n=== SUMMARY ===", flush=True)
    fails = [r for r in RESULTS if not r[1]]
    for name, ok, detail in RESULTS:
        print(f"{'PASS' if ok else 'FAIL'}: {name}" + (f" ({detail})" if detail else ""))
    print(f"\n{len(RESULTS) - len(fails)}/{len(RESULTS)} passed", flush=True)
    return 1 if fails else 0


if __name__ == "__main__":
    sys.exit(main())
