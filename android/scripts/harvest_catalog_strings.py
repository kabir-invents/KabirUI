#!/usr/bin/env python3
"""Harvest English catalog literals into values/strings.xml for uiText() lookup."""
from __future__ import annotations

import hashlib
import re
import xml.sax.saxutils as xml
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "app/src/main/java/com/kabirinvents/kabirlauncher"
STRINGS = ROOT / "app/src/main/res/values/strings.xml"

STRING_RE = re.compile(r'<string\s+name="([^"]+)"[^>]*>(.*?)</string>', re.DOTALL)
LIT = re.compile(r'"((?:[^"\\]|\\.)*)"')

TARGETS = [
    "KabirUiMarket.kt",
    "FeatureStudioApps.kt",
    "MotionStudio.kt",
    "PocketApps.kt",
    "DeviceSearch.kt",
    "HomeModesSettings.kt",
    "WidgetStyleCatalog.kt",
    "WidgetPicker.kt",
    "LauncherSettings.kt",
    "Launcher.kt",
    "AppDrawer.kt",
    "LauncherChangelog.kt",
    "HomeSetup.kt",
    "ClockSettings.kt",
    "ProductivityWidgets.kt",
    "BuiltInWidgetSettings.kt",
    "WidgetStyleCatalog.kt",
    "ClockWeather.kt",
    "LauncherBuiltInWidgets.kt",
    "MusicWidget.kt",
    "IntroFeaturePreviews.kt",
    "BatteryWidgetSettings.kt",
    "AppManagePopup.kt",
    "AppWidgetPreview.kt",
    "DeviceBatteryTrio.kt",
    "Folders.kt",
    "FocusedUi.kt",
    "GoogleFeed.kt",
    "HomeLayoutEditor.kt",
    "IconSettingsScreen.kt",
    "LegalConsent.kt",
    "LauncherSearch.kt",
    "MainActivity.kt",
    "OnboardingIntro.kt",
    "OptimizedWidgets.kt",
    "PocketWidgetAppearance.kt",
    "SetupPreview.kt",
    "WallpaperControls.kt",
    "WallpaperMarket.kt",
    "WeatherLocationEditor.kt",
]

SKIP = re.compile(
    r"^(https?://|content://|package:|android\.|com\.|kabirui://|"
    r"[a-z]+_[a-z0-9_]+$|"
    r"[A-Z0-9_]{3,}$|"
    r"%?\d*$|"
    r"\s*$)"
)
KOTLIN_FRAGMENT = re.compile(
    r"(?:\bR\.string\.|\bui(?:String|Text|Format)\s*\(|"
    r"\b(?:json|optDouble|optJSONObject|listOf)\s*\(|"
    r"\.toInt\s*\(|\bto\s+\(?[A-Za-z_][A-Za-z0-9_]*\.|"
    r"^\s*[,)]|\$[A-Za-z_][A-Za-z0-9_]*\s*[)}])"
)
CODE_SLOT_WORDS = {
    "added", "channel", "mode", "page", "replaced", "skipped", "value", "widgetCount",
    " to power)",
}


def unescape(s: str) -> str:
    return (
        s.replace("\\n", "\n")
        .replace("\\'", "'")
        .replace('\\"', '"')
        .replace("\\\\", "\\")
    )


def xml_escape_text(s: str) -> str:
    return xml.escape(s, {"'": "\\'", '"': '\\"'}).replace("\n", "\\n")


def parse_strings(path: Path) -> dict[str, str]:
    text = path.read_text(encoding="utf-8")
    out: dict[str, str] = {}
    for name, body in STRING_RE.findall(text):
        out[name] = xml.unescape(body).replace("\\'", "'").replace('\\"', '"').replace("\\n", "\n")
    return out


def slug(english: str) -> str:
    base = re.sub(r"[^a-z0-9]+", "_", english.lower()).strip("_")
    if not base:
        base = "str"
    if len(base) > 56:
        digest = hashlib.sha1(english.encode("utf-8")).hexdigest()[:8]
        base = base[:48].rstrip("_") + "_" + digest
    if base[0].isdigit():
        base = "n_" + base
    return base


def should_keep(inner: str) -> bool:
    if not inner or not inner.strip():
        return False
    if "${" in inner:
        return False
    plain = unescape(inner)
    if SKIP.match(plain):
        return False
    if KOTLIN_FRAGMENT.search(plain) or plain in CODE_SLOT_WORDS:
        return False
    if re.fullmatch(r"[a-z0-9_]+\$[A-Za-z_][A-Za-z0-9_]*", plain):
        return False
    if not re.search(r"[A-Za-z\u0080-\uffff]", plain):
        return False
    # Keep UI-ish text
    if " " in plain or plain[:1].isupper() or len(plain) >= 4:
        return True
    return False


def harvest() -> set[str]:
    found: set[str] = set()
    for name in TARGETS:
        path = JAVA / name
        if not path.exists():
            continue
        text = path.read_text(encoding="utf-8")
        for m in LIT.finditer(text):
            inner = m.group(1)
            if should_keep(inner):
                found.add(unescape(inner))
    return found


def main() -> None:
    by_name = parse_strings(STRINGS)
    reverse = {text: name for name, text in by_name.items()}
    needed: list[tuple[str, str]] = []
    used_names = set(by_name)

    for english in sorted(harvest(), key=lambda s: (s.lower(), s)):
        if english in reverse:
            continue
        name = slug(english)
        n = 2
        while name in used_names:
            name = f"{slug(english)}_{n}"
            n += 1
        used_names.add(name)
        needed.append((name, english))

    if not needed:
        print("No new strings to add")
        return

    block = "\n".join(
        f'    <string name="{name}">{xml_escape_text(english)}</string>'
        for name, english in needed
    )
    text = STRINGS.read_text(encoding="utf-8")
    if "</resources>" not in text:
        raise SystemExit("strings.xml missing </resources>")
    STRINGS.write_text(
        text.replace("</resources>", block + "\n</resources>", 1),
        encoding="utf-8",
    )
    print(f"Added {len(needed)} strings to values/strings.xml")


if __name__ == "__main__":
    main()
