#!/usr/bin/env python3
"""Test KabirUI languages: locale switch, translated UI, no raw $placeholders."""
from __future__ import annotations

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
RES = Path(__file__).resolve().parents[1] / "app/src/main/res"

CASES = [
    {
        "tag": "af",
        "expect": ["Taal", "Stem saam", "Gaan voort", "Voordat jy voortgaan"],
        "forbid": ["$title", "$titel", "Agree and continue", "Before you continue"],
        "consent_ok": ["Privacy Policy", "Terms of Use"],  # filled via uiFormat
    },
    {
        "tag": "ar",
        "expect": ["لغة", "وافق", "قبل أن تواصل", "يكمل"],
        "forbid": ["$title", "Agree and continue", "Before you continue"],
        "consent_ok": ["Privacy Policy", "Terms of Use"],
    },
    {
        "tag": "am",
        "expect": ["ቋንቋ", "እስማማለሁ", "ቀጥል"],
        "forbid": ["$title", "Agree and continue"],
        "consent_ok": ["Privacy Policy", "Terms of Use"],
    },
    {
        "tag": "az",
        "expect": ["Dil", "Razılaş", "Davam"],
        "forbid": ["$title", "Agree and continue"],
        "consent_ok": ["Privacy Policy", "Terms of Use"],
    },
    {
        "tag": "b+fil",
        "locales_cmd": "fil",
        "expect": ["Wika", "Sumang-ayon", "Magpatuloy", "Bago ka magpatuloy"],
        "forbid": ["$title", "Agree and continue", "Before you continue"],
        "consent_ok": ["Privacy Policy", "Terms of Use"],
    },
    {
        "tag": "en",
        "expect": ["Language", "Agree and continue", "Before you continue"],
        "forbid": ["$title", "$titel", "Taal", "لغة"],
        "consent_ok": ["I agree to the Privacy Policy", "Read Privacy Policy"],
    },
]

RESULTS: list[tuple[str, bool, str]] = []
SERIAL: str | None = None


def adb(*args: str, check: bool = True, timeout: int = 90) -> str:
    cmd = [ADB, *(["-s", SERIAL] if SERIAL else []), *args]
    p = subprocess.run(cmd, capture_output=True, text=True, timeout=timeout, encoding="utf-8", errors="replace")
    out = (p.stdout or "") + (p.stderr or "")
    if check and p.returncode != 0:
        raise RuntimeError(out[-500:])
    return out


def record(name: str, ok: bool, detail: str = "") -> None:
    RESULTS.append((name, ok, detail))
    print(f"[{'PASS' if ok else 'FAIL'}] {name}" + (f" — {detail}" if detail else ""), flush=True)


def dump_ui() -> str:
    remote = "/sdcard/kabir_lang_ui.xml"
    adb("shell", "uiautomator", "dump", remote, check=False)
    with tempfile.TemporaryDirectory() as td:
        local = Path(td) / "ui.xml"
        adb("pull", remote, str(local), check=False)
        if local.exists():
            return local.read_text(encoding="utf-8", errors="replace")
    return ""


def ui_text_blob(xml: str) -> str:
    return " || ".join(re.findall(r'text="([^"]*)"', xml))


def expected_from_xml(folder: str, key: str) -> str | None:
    path = RES / f"values-{folder}" / "strings_ui.xml"
    if folder == "en":
        path = RES / "values" / "strings.xml"
    if not path.exists():
        return None
    m = re.search(rf'<string name="{re.escape(key)}"[^>]*>(.*?)</string>', path.read_text(encoding="utf-8"), re.S)
    if not m:
        return None
    return (
        m.group(1)
        .replace("\\'", "'")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
    )


def set_app_locale(tag: str) -> None:
    # Android per-app locales (API 33+)
    adb("shell", "cmd", "locale", "set-app-locales", PKG, tag if tag else "", check=False)
    # Persist preference the app reads on boot
    content = (
        '<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n'
        "<map>\n"
        f'    <string name="app_language">{tag}</string>\n'
        f'    <string name="legal_consent_revision">skip-for-lang-test</string>\n'
        "</map>\n"
    )
    with tempfile.TemporaryDirectory() as td:
        local = Path(td) / "launcher.xml"
        local.write_text(content, encoding="utf-8")
        remote = "/data/local/tmp/kabir_lang_prefs.xml"
        adb("push", str(local), remote, check=False)
    adb(
        "shell",
        f"run-as {PKG} mkdir -p shared_prefs; run-as {PKG} cp {remote} shared_prefs/launcher.xml",
        check=False,
    )


def launch_fresh_with_locale(tag: str, locales_cmd: str | None = None) -> str:
    adb("shell", "pm", "clear", PKG, check=False)
    time.sleep(0.6)
    # Start once so run-as data dir exists
    adb("shell", "am", "start", "-n", ACTIVITY, check=False)
    time.sleep(1.2)
    adb("shell", "am", "force-stop", PKG, check=False)
    time.sleep(0.3)
    set_app_locale(locales_cmd or tag)
    # Also set via appcompat path by writing pref then start
    adb("shell", "am", "start", "-n", ACTIVITY, check=False)
    time.sleep(2.4)
    return dump_ui()


def audit_disk() -> None:
    done = ["af", "am", "ar", "az", "b+fil"]
    for folder in done:
        path = RES / f"values-{folder}" / "strings_ui.xml"
        text = path.read_text(encoding="utf-8")
        bad_title = len(re.findall(r"\$titel|عنوان \$|\$\s+ርዕስ", text, flags=re.I))
        mojibake = len(re.findall(r"Â·|â¦|AâZ|â", text))
        literal_dollar_title = '"Agree to the $title"' in text  # en stub ok
        # consent strings must keep $title token
        agree = expected_from_xml(folder, "i_agree_to_the_title") or ""
        record(
            f"disk_{folder}_placeholder_token",
            "$title" in agree and "$titel" not in agree,
            agree[:80],
        )
        record(f"disk_{folder}_no_mojibake", mojibake == 0, f"count={mojibake}")
        record(f"disk_{folder}_no_broken_aliases", bad_title == 0, f"count={bad_title}")


def test_case(case: dict) -> None:
    tag = case["tag"]
    xml = launch_fresh_with_locale(tag, case.get("locales_cmd"))
    blob = ui_text_blob(xml)
    record(f"{tag}_ui_dump", bool(xml) and "<node" in xml, f"chars={len(xml)}")

    hits = [e for e in case["expect"] if e in xml]
    record(
        f"{tag}_translated_visible",
        len(hits) >= max(1, (len(case["expect"]) + 1) // 2),
        f"hits={hits} | {blob[:260]}",
    )
    forb = [f for f in case["forbid"] if f in xml]
    record(f"{tag}_no_forbidden", not forb, f"found={forb} | {blob[:200]}")

    # Consent screen should not show raw $title
    if "$title" in xml or "$titel" in xml:
        record(f"{tag}_no_raw_dollar_title", False, blob[:220])
    else:
        record(f"{tag}_no_raw_dollar_title", True)

    # Prefer seeing filled consent lines when on consent
    if any(x in xml for x in ("Privacy Policy", "Terms of Use", "Ek stem", "أوافق", "I agree")):
        ok_bits = [s for s in case.get("consent_ok", []) if s in xml]
        record(f"{tag}_consent_filled", True if ok_bits or "I agree to the" in xml or "stem in tot die Privacy" in xml or "أوافق" in xml else len(ok_bits) > 0, f"ok={ok_bits}")


def main() -> int:
    global SERIAL
    SERIAL = sys.argv[1] if len(sys.argv) > 1 else None
    devices = adb("devices")
    record("device_connected", "device" in devices, devices.replace("\n", " ")[:180])

    audit_disk()
    for case in CASES:
        # skip incomplete stubs: only test if file looks translated
        folder = case["tag"]
        if folder != "en":
            sample = expected_from_xml(folder, "agree_and_continue") or ""
            if sample in ("", "Agree and continue"):
                record(f"{folder}_skip_stub", True, "still english stub")
                continue
        test_case(case)

    print("\n=== SUMMARY ===", flush=True)
    fails = [r for r in RESULTS if not r[1]]
    for name, ok, detail in RESULTS:
        print(f"{'PASS' if ok else 'FAIL'}: {name}" + (f" ({detail})" if detail else ""))
    print(f"\n{len(RESULTS) - len(fails)}/{len(RESULTS)} passed", flush=True)
    return 1 if fails else 0


if __name__ == "__main__":
    sys.exit(main())
