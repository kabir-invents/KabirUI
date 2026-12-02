#!/usr/bin/env python3
"""Priority display metadata plus the active translation folders.

The runtime language catalog lives in KabirLanguage.kt. Keep TRANSLATION_TARGETS
aligned with the checked-in values-* resource folders; Romansh uses its own
ALAS pipeline and is intentionally excluded here.
"""
from __future__ import annotations

from pathlib import Path

MAJOR_LANGUAGES: list[tuple[str, str, str, str, str | None, str | None]] = [
    ("en-US", "English (US)", "English (United States)", "🇺🇸", None, None),
    ("en-AU", "English (Australia)", "English (Australia)", "🇦🇺", None, None),
    ("en-CA", "English (Canada)", "English (Canada)", "🇨🇦", None, None),
    ("en-GB", "English (UK)", "English (United Kingdom)", "🇬🇧", None, None),
    ("en-IN", "English (India)", "English (India)", "🇮🇳", None, None),
    ("en-SG", "English (Singapore)", "English (Singapore)", "🇸🇬", None, None),
    ("en-ZA", "English (South Africa)", "English (South Africa)", "🇿🇦", None, None),
    ("af", "Afrikaans", "Afrikaans", "🇿🇦", "af", "af"),
    ("am", "አማርኛ", "Amharic", "🇪🇹", "am", "am"),
    ("de", "Deutsch", "German", "🇩🇪", "de", "de"),
    ("es", "Español", "Spanish", "🇪🇸", "es", "es"),
    ("fr", "Français", "French", "🇫🇷", "fr", "fr"),
    ("hi", "हिन्दी", "Hindi", "🇮🇳", "hi", "hi"),
    ("id", "Bahasa Indonesia", "Indonesian", "🇮🇩", "in", "id"),
    ("ja", "日本語", "Japanese", "🇯🇵", "ja", "ja"),
    ("ko", "한국어", "Korean", "🇰🇷", "ko", "ko"),
    ("pt", "Português", "Portuguese", "🇵🇹", "pt", "pt"),
    ("pt-BR", "Português (Brasil)", "Portuguese (Brazil)", "🇧🇷", "pt-rBR", "pt"),
    ("ru", "Русский", "Russian", "🇷🇺", "ru", "ru"),
    ("tr", "Türkçe", "Turkish", "🇹🇷", "tr", "tr"),
    ("vi", "Tiếng Việt", "Vietnamese", "🇻🇳", "vi", "vi"),
    ("zh-CN", "简体中文", "Chinese (Simplified)", "🇨🇳", "zh-rCN", "zh-CN"),
    ("zh-HK", "繁體中文（香港）", "Chinese (Hong Kong)", "🇭🇰", "zh-rHK", "zh-TW"),
    ("zh-TW", "繁體中文", "Chinese (Traditional)", "🇹🇼", "zh-rTW", "zh-TW"),
]


TRANSLATION_TARGETS: dict[str, str] = {
    "af": "af", "am": "am", "ar": "ar", "az": "az", "b+fil": "tl",
    "be": "be", "bg": "bg", "bn": "bn", "ca": "ca", "cs": "cs",
    "da": "da", "de": "de", "el": "el", "es": "es", "et": "et",
    "eu": "eu", "fa": "fa", "fi": "fi", "fr": "fr", "gl": "gl",
    "gu": "gu", "he": "iw", "hi": "hi", "hr": "hr", "hu": "hu",
    "hy": "hy", "in": "id", "is": "is", "it": "it", "ja": "ja",
    "ka": "ka", "kk": "kk", "km": "km", "kn": "kn", "ko": "ko",
    "ky": "ky", "lo": "lo", "lt": "lt", "lv": "lv", "mk": "mk",
    "ml": "ml", "mn": "mn", "mr": "mr", "ms": "ms", "my": "my",
    "ne": "ne", "nl": "nl", "no": "no", "pa": "pa", "pl": "pl",
    "pt": "pt", "pt-rBR": "pt", "ro": "ro", "ru": "ru", "si": "si",
    "sk": "sk", "sl": "sl", "sq": "sq", "sr": "sr", "sv": "sv",
    "sw": "sw", "ta": "ta", "te": "te", "th": "th", "tr": "tr",
    "uk": "uk", "ur": "ur", "vi": "vi", "zh-rCN": "zh-CN",
    "zh-rHK": "zh-TW", "zh-rTW": "zh-TW", "zu": "zu",
}


def translate_folders() -> dict[str, str]:
    """Return supported translator targets for locale packs present in the app."""
    resources = Path(__file__).resolve().parents[1] / "app/src/main/res"
    active = {
        path.parent.name.removeprefix("values-")
        for path in resources.glob("values-*/strings_ui.xml")
        if path.parent.name != "values-rm"
    }
    return {
        folder: TRANSLATION_TARGETS[folder]
        for folder in sorted(active)
        if folder in TRANSLATION_TARGETS
    }

