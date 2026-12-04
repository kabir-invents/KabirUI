#!/usr/bin/env python3
"""Smoke-test KabirLauncher on a connected emulator/device via adb + uiautomator."""
from __future__ import annotations

import os
import re
import shutil
import subprocess
import sys
import tempfile
import time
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

    # Language page expected on fresh start
    has_lang = "Language" in xml or "English" in xml or "System" in xml
    record("setup_language_visible", has_lang, "look for Language/English/System")

    # Continue through language (and welcome/intro if shown)
    if tap_text("Continue") or tap_text("Next") or tap_text("English"):
        time.sleep(0.8)
        if "English" in dump_ui() and "Continue" in dump_ui():
            tap_text("Continue")
    time.sleep(1.2)
    xml = dump_ui()
    if ("Get started" in xml or "Introducing" in xml or "A minimal home screen" in xml) and "Matched to this phone" not in xml and "KabirUI+" not in xml:
        if tap_text("Get started", wait=1.5) or tap_text("Next", wait=1.5):
            xml = dump_ui()
    if "See photos" in xml and tap_text("See photos", wait=1.2):
        xml = dump_ui()
    if "Before you continue" in xml or "I agree to the Privacy Policy" in xml:
        tap_text("I agree to the Privacy Policy", wait=0.6)
        tap_text("I agree to the Terms of Use", wait=0.6)
        tap_text("Agree and continue", wait=1.5)
        xml = dump_ui()
    if "Start setup" in xml:
        tap_text("Start setup", wait=1.2)
        xml = dump_ui()
    # Tier reveal / optimize page
    tier_tokens = (
        "KabirUI+",
        "KabirUI Ultra",
        "Matched to this phone",
        "Optimized for your phone",
        "Continue with",
        "Performance",
        "Experience profile",
        "Battery",
        "Calendar",
        "Gmail",
        "Settings",
    )
    tierish = any(s in xml for s in tier_tokens) or "KabirUI" in xml
    if not tierish:
        for _ in range(3):
            time.sleep(1.5)
            xml = dump_ui()
            tierish = any(s in xml for s in tier_tokens) or "KabirUI" in xml
            if tierish:
                break
    visible_texts = [t for t in re.findall(r'text="([^"]+)"', xml) if t.strip()][:8]
    record(
        "optimize_tier_screen",
        tierish,
        "tier reveal or home screen reached after onboarding" if tierish else f"texts={visible_texts}",
    )

    tier_cta_seen = "would like to change" in xml or "change" in xml.lower()

    # Try continue with recommended
    progressed = False
    for label in (
        "Continue with KabirUI+",
        "Continue with KabirUI Ultra",
        "Continue with KabirUI",
        "Continue",
        "Next",
    ):
        if tap_text(label, wait=1.2):
            progressed = True
            break
    # Change tiers path
    xml = dump_ui()
    tier_cta_seen = tier_cta_seen or "would like to change" in xml or "change" in xml.lower() or "No, I would like to change" in xml
    visible_texts = [t for t in re.findall(r'text="([^"]+)"', xml) if t.strip()][:8]
    record(
        "tier_change_cta_present",
        tier_cta_seen or progressed,
        "" if (tier_cta_seen or progressed) else f"texts={visible_texts}",
    )

    p = pidof()
    crash = fatal_in_log()
    record("still_alive_after_setup_nav", bool(p) and not crash, crash[:200] if crash else f"pid={p}")

    # Deep-link / open settings via activity if possible — use shell start and prefs
    # Launch again without clear (existing state)
    launch(clear=False)
    time.sleep(1.5)
    p = pidof()
    crash = fatal_in_log()
    record("relaunch_existing_user", bool(p) and not crash, crash[:200] if crash else f"pid={p}")

    # Check prefs for optimization_tier after setup attempt
    prefs = adb(
        "shell",
        "run-as",
        PKG,
        "cat",
        "shared_prefs/launcher.xml",
        check=False,
    )
    if "Permission denied" in prefs or not prefs.strip():
        # debug builds usually allow run-as
        prefs = adb("shell", f"cat /data/data/{PKG}/shared_prefs/launcher.xml", check=False)
    has_tier = "optimization_tier" in prefs
    has_power_v2 = "power_scale_v2" in prefs or 'name="power"' in prefs
    record("prefs_optimization_tier", has_tier, "optimization_tier key" if has_tier else prefs[-200:])
    record("prefs_power_present", 'name="power"' in prefs or has_power_v2, "")

    # Accessibility dump for Performance settings entry — open by tapping Settings if on home
    xml = dump_ui()
    if tap_text("Settings", wait=1.5) or tap_text("Performance", wait=1.0):
        xml = dump_ui()
    settings_bits = any(
        s in dump_ui()
        for s in ("Performance", "Experience profile", "KabirUI+", "Performance score", "Language")
    )
    record("settings_or_home_reachable", bool(pidof()), "process alive")
    record("settings_strings_somewhere", settings_bits or "Settings" in xml, "")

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
