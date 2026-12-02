#!/usr/bin/env python3
"""
Translate every values-*/strings_ui.xml equally from English values/strings.xml.

Primary engine: Google translate_a/t batch endpoint (no API key).
Fallback: MyMemory. Per-locale cache under work/i18n_resource_cache/.
"""
from __future__ import annotations

import argparse
import html
import json
import re
import socket
import threading
import time
import urllib.parse
import urllib.request
import xml.sax.saxutils as xml
from concurrent.futures import ThreadPoolExecutor, as_completed
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app/src/main/res"
CACHE = ROOT / "work/i18n_resource_cache"
STRING_RE = re.compile(
    r'<string\s+name="([^"]+)"[^>]*>(.*?)</string>',
    re.DOTALL,
)

from major_languages import translate_folders

_ORIGINAL_GETADDRINFO = socket.getaddrinfo


def _prefer_ipv4_for_google(host: object, port: object, family: int = 0, type: int = 0, proto: int = 0, flags: int = 0):
    """Avoid long IPv6 connection timeouts on hosts without a usable IPv6 route."""
    if isinstance(host, str) and host.rstrip(".").lower() == "translate.googleapis.com":
        family = socket.AF_INET
    return _ORIGINAL_GETADDRINFO(host, port, family, type, proto, flags)


socket.getaddrinfo = _prefer_ipv4_for_google

# Translate only checked-in locale packs. Romansh is handled separately by ALAS.
FOLDER_TL: dict[str, str] = translate_folders()

MM_TARGET = {
    "af": "af-ZA",
    "am": "am-ET",
    "ar": "ar-SA",
    "az": "az-AZ",
    "b+fil": "fil-PH",
    "be": "be-BY",
    "bg": "bg-BG",
    "bn": "bn-IN",
    "ca": "ca-ES",
    "cs": "cs-CZ",
    "da": "da-DK",
    "de": "de-DE",
    "el": "el-GR",
    "es": "es-ES",
    "et": "et-EE",
    "eu": "eu-ES",
    "fa": "fa-IR",
    "fi": "fi-FI",
    "fr": "fr-FR",
    "gl": "gl-ES",
    "gu": "gu-IN",
    "he": "he-IL",
    "hi": "hi-IN",
    "hr": "hr-HR",
    "hu": "hu-HU",
    "hy": "hy-AM",
    "in": "id-ID",
    "id": "id-ID",
    "is": "is-IS",
    "it": "it-IT",
    "ja": "ja-JP",
    "ka": "ka-GE",
    "kk": "kk-KZ",
    "km": "km-KH",
    "kn": "kn-IN",
    "ko": "ko-KR",
    "ky": "ky-KG",
    "lo": "lo-LA",
    "lt": "lt-LT",
    "lv": "lv-LV",
    "mk": "mk-MK",
    "ml": "ml-IN",
    "mn": "mn-MN",
    "mr": "mr-IN",
    "ms": "ms-MY",
    "my": "my-MM",
    "nb": "nb-NO",
    "no": "no-NO",
    "ne": "ne-NP",
    "nl": "nl-NL",
    "pa": "pa-IN",
    "pl": "pl-PL",
    "pt": "pt-PT",
    "ro": "ro-RO",
    "ru": "ru-RU",
    "si": "si-LK",
    "sk": "sk-SK",
    "sl": "sl-SI",
    "sq": "sq-AL",
    "sr": "sr-Cyrl-RS",
    "sv": "sv-SE",
    "sw": "sw-KE",
    "ta": "ta-IN",
    "te": "te-IN",
    "th": "th-TH",
    "tr": "tr-TR",
    "uk": "uk-UA",
    "ur": "ur-PK",
    "vi": "vi-VN",
    "zh-rCN": "zh-CN",
    "zh-rHK": "zh-TW",
    "zh-rTW": "zh-TW",
    "zu": "zu-ZA",
}

SKIP = re.compile(r"^[\W\d_$%]+$", re.UNICODE)
PLACEHOLDER_RE = re.compile(
    r"\$[A-Za-z_][A-Za-z0-9_]*|%(?:\d+\$)?[-#+0]*(?:\d+)?(?:\.\d+)?[sdif]|%%"
)
PLACEHOLDERS = {
    "$c",
    "$r",
    "$count",
    "$appCount",
    "$appLabel",
    "$appName",
    "$title",
    "$name",
    "$query",
    "$letter",
    "$targetName",
}
NON_TRANSLATABLE_KEYS = {
    "base_url",
    "base_url_api_features",
    "battery",
    "id_undo",
    "itemkind_statusline",
    "kabir_invents",
    "kabirui_features_json",
    "kabirui_id_styles_json",
    "key_prefix_id",
    "parent_name",
    "www",
}
# Proper product names, standard protocol/format tokens, and persisted visual
# preset names that intentionally keep their English spelling in every locale.
UNCHANGED_BRAND_KEYS = {
    "app_name", "google", "google_news", "instagram", "kabirui", "kabirui_2",
    "kabirui_market", "play_store", "reuters", "settings_google_news",
    "settings_kabirui_market", "kabirinvents_com",
}
ALLOWED_IDENTICAL_KEYS = {
    "app", "apps", "contacts", "digital", "minimal", "widget", "widgets", "zoom",
    "moonwell", "spectral_sweep", "squircle", "sunline", "kabirui_apps_2", "analog", "blue",
    "center", "code", "cobalt", "coral", "format", "lavender", "manual", "mauve", "rose",
    "serif", "terracotta", "text", "accent", "accent_2", "dock", "phone", "camera", "contacts_2",
    "apps_2", "apps_3", "bluetooth_2", "str_private", "numeric", "stable", "private_offline", "style",
    "fahrenheit_f", "celsius_c", "welcome_label", "kabirui_12_45", "kabirui_market", "settings_kabirui_market",
    "kabir_set", "kabirui_style_pack", "wallpaper_studio", "daily_mode", "evening_mode", "focus_mode",
    "moon_empire", "rose_ink", "sans_serif", "feedback_submit_button",
    "center", "stable", "private_offline", "spectral_sweep", "squircle", "sunline",
    "communication", "compact", "message", "messages", "minutes", "palette", "pause", "version",
    "score", "note", "animations", "cursive", "date", "glacier", "latitude", "longitude", "olive",
}
LOCALE_EXACT_OVERRIDES: dict[str, dict[str, str]] = {
    "fi": {
        "universal_font": "Yleinen fontti",
    },
    "b+fil": {
        "album_art": "Larawan ng album",
        "countdown_board": "Lupon ng countdown",
        "icon_pack": "Pakete ng icon",
        "settings_adaptive_home": "Naaangkop na Home",
        "display_name": "Pangalan sa display",
        "home_screen": "Pangunahing screen",
        "layout_studio": "Studio ng layout",
        "daily_mode": "Pang-araw-araw na mode",
        "evening_mode": "Mode sa gabi",
        "focus_mode": "Mode ng pokus",
        "search_bar": "Bar ng paghahanap",
        "feedback_submit_button": "Magpadala ng feedback",
        "home_mode_label": "Mode ng home screen",
        "setup_home_spot": "Posisyon sa home $number",
        "widget_preview_accessibility": "$label na preview ng widget",
        "moon_empire": "Imperyo ng buwan",
        "rose_ink": "Tinta ng rosas",
        "sans_serif": "Sans serif",
        "wallpaper_studio": "Studio ng wallpaper",
    },
    "hr": {
        "layout_studio": "Studio rasporeda",
        "tier_frost_on": "Zamućena pretraga",
    },
    "no": {
        "layout_studio": "Oppsettsstudio",
        "hands_off": "Berøringsfri",
        "setup_dock_spot": "Dock-plass $number",
    },
    "sv": {
        "layout_studio": "Layoutstudio",
        "release_notes": "Versionsinformation",
        "hands_off": "Beröringsfri",
    },
    "my": {
        "storage_space_disk_memory": "သိုလှောင်မှုနေရာ ဒစ် မှတ်ဉာဏ်",
        "google_news_today_headlines_topics_swipe_optiona_c0b7ba98": "Google News ဒီနေ့ ခေါင်းစီးများ အကြောင်းအရာများ ပွတ်ဆွဲပါ ရွေးချယ်နိုင်သောအင်္ဂါရပ်",
    },
    "si": {
        "styles_presets_profiles_studios_layout_drawer_ic_3f4abe09": "විලාසිතා පෙරසිටුවීම් පැතිකඩ චිත්‍රාගාර පිරිසැලසුම ලාච්චුව නිරූපකය සෙවීම අභිනය පෙනුම",
    },
    "sk": {
        "export_import_restore_zip_backup_transfer": "exportovať importovať obnoviť ZIP zálohovanie prevod",
    },
}
VERBATIM_KEYS = {
    "a_z", "kabirui_apps", "date_e_target", "featureid", "n_a",
    "wi_fi", "wi_fi_2", "wifi", "wifi_2", "yyyy_mm_dd", "aa", "ap", "f", "m", "s", "t", "w", "local_01",
    "application_json", "bluetooth", "config", "http", "https", "utf_8",
    "d_m_yyyy", "dd_mm_yyyy", "eee_d_mmm", "eee_mmm_d", "eee_mmmm_d", "h_mm_a", "hh", "mm_ss", "yyyy_mm_dd_t_hh_mm",
    "a_za_z0_9_1_48", "applabel", "keepcategories", "recentcount", "showmostused", "optdouble", "webfirst",
    "contact_call_contactkey", "search_contact_call_contactkey", "search_contact_message_contactkey", "kabir_invents",
    "app_provider", "badgecounts", "badgeenabled", "beta", "beta_2", "beta_3", "collection_widget_kind",
    "collection_widget_edit_kind", "contact_message_contactkey", "drawer_page_page", "drawersortmode_most_used",
    "drawersortmode_newest", "kabirui_id_styles_json", "kabiruimarket", "recent_count_count", "studio_export_id",
    "studio_fine_tune_id", "studio_import_id", "studio_pack_status_id", "studio_profile_name_id", "studio_profiles_id",
    "studio_save_current_id", "studio_undo_id", "text_2", "textscale", "web_suggestion_it", "web_suggestion_suggestion",
    "web_suggestion_first_it", "web_suggestion_first_suggestion", "count_5_language_en_format_json", "locale_getdefault_format_now",
    "rainchancepercent", "settings_optional_feature_disable_pendingid", "settings_optional_feature_row_optionalfeatureid",
    "settings_optional_feature_toggle_optionalfeatureid", "showampm", "showcondition", "showdate", "showhourlyforecast",
    "showmetrics", "time24", "cloudcover", "dateformat", "detailscale", "homesetup", "admin1", "e", "h", "n", "ne",
    "nw", "se", "sw", "studio_profile_save_confirm_id",
    "to_folder_children_size", "to_power", "str_4", "rawquery_calculatorresult", "query_2", "c_apps",
    "n_1_0_json_optdouble",
    "headlines_section_topic_business", "headlines_section_topic_entertainment", "headlines_section_topic_science",
    "headlines_section_topic_technology", "headlines_section_topic_world", "n_1080p", "n_720p", "a_za_z0_9",
    "app_index", "appcount", "application_zip", "eee_dd_mmm_yyyy_hh_mm_ss_zzz", "eeee_mmm_d", "h_mm",
    "application_octet_stream", "image", "image_jpeg", "kabir_launcher_clean_jpg", "kabirui_backup_zip", "kabirui_1_0_android",
    "kabirui_3_1_android", "market_details_id_com_nothing_smartcenter", "optimized_shape_key", "sm_l705f",
    "tel_number", "tue_06_nov_2026_07_00_00_gmt", "tue_06_nov_2026_07_30_00_gmt",
    "tue_06_nov_2026_08_00_00_gmt", "user_agent", "wallpaper_tone_tone",
    "sample_birthday", "sample_bread", "sample_date", "sample_habit", "sample_link", "sample_map",
    "sample_note", "sample_note_2", "sample_read", "sample_reply", "sample_stack", "drawer_app",
    "asia_singapore",
}
NON_TRANSLATABLE_KEYS |= UNCHANGED_BRAND_KEYS | VERBATIM_KEYS
UNCHANGED_VERIFIED_KEY = "__kabirui_verified_identical__"
DUAL_VERIFIED_KEY = "__kabirui_dual_verified_identical__"
MYMEMORY_RATE_LOCK = threading.Lock()
MYMEMORY_NEXT_CALL = 0.0
MYMEMORY_MIN_INTERVAL_SECONDS = 0.30


def widget_style_names() -> set[str]:
    """Read persisted clock/battery preset labels, which are product names."""
    path = ROOT / "app/src/main/java/com/kabirinvents/kabirlauncher/WidgetStyleCatalog.kt"
    try:
        lines = path.read_text(encoding="utf-8").splitlines()
    except OSError:
        return set()
    found: set[str] = set()
    in_names = False
    for line in lines:
        if re.search(r"val (?:clockNames|batteryNames) = listOf\(", line):
            in_names = True
            continue
        if in_names and line.strip() == ")":
            in_names = False
            continue
        if in_names:
            match = re.match(r'\s*"((?:[^"\\]|\\.)*)"', line)
            if match:
                found.add(match.group(1))
    return found


WIDGET_STYLE_NAMES = widget_style_names()


def can_keep_identical(name: str, source: str, translated: str, *, second_engine_confirmed: bool = False) -> bool:
    """Allow unchanged output only for explicit tokens or confirmed cognates."""
    if translated != source:
        return False
    if should_skip_translation(name, source) or source.strip() in WIDGET_STYLE_NAMES:
        return True
    if name in ALLOWED_IDENTICAL_KEYS:
        return True
    if not second_engine_confirmed:
        return False
    # One-word cognates/loanwords (for example French "contacts" or "zoom")
    # can be legitimate. Never accept a whole unchanged sentence this way.
    readable = PLACEHOLDER_RE.sub("", source)
    words = re.findall(r"[A-Za-zÀ-ÖØ-öø-ÿ]+", readable)
    return len(words) <= 1


def always_keep_identical(name: str, source: str) -> bool:
    return should_skip_translation(name, source) or source.strip() in WIDGET_STYLE_NAMES


def locale_exact_override(folder: str, name: str) -> str | None:
    return LOCALE_EXACT_OVERRIDES.get(folder, {}).get(name)


def unescape(s: str) -> str:
    return xml.unescape(s).replace("\\'", "'").replace('\\"', '"').replace("\\n", "\n")


def escape_android(s: str) -> str:
    s = s.replace("\\", "\\\\")
    s = xml.escape(s, {"'": "\\'", '"': '\\"'})
    return s.replace("\n", "\\n")


def parse_file(path: Path) -> dict[str, str]:
    return {n: unescape(b) for n, b in STRING_RE.findall(path.read_text(encoding="utf-8"))}


def protect_placeholders(text: str) -> tuple[str, list[str]]:
    found: list[str] = []

    def repl(m: re.Match[str]) -> str:
        found.append(m.group(0))
        return f"KBRPHX{len(found) - 1}XKBR"

    return PLACEHOLDER_RE.sub(repl, text), found


def restore_protected(text: str, found: list[str]) -> str:
    out = text
    for i, ph in enumerate(found):
        token = f"KBRPHX{i}XKBR"
        # MT may mangle brackets/spaces
        variants = [
            token,
            token.lower(),
            f"KBR PHX {i} XKBR",
            f"[PH{i}]",
            f"(PH{i})",
            f"PH{i}",
            f"⟦ PH{i} ⟧",
        ]
        replaced = False
        for v in variants:
            if v in out:
                out = out.replace(v, ph, 1)
                replaced = True
                break
        if not replaced:
            out, count = re.subn(
                rf"KBR\s*PHX\s*{i}\s*X\s*KBR",
                lambda _m: ph,
                out,
                count=1,
                flags=re.IGNORECASE,
            )
            replaced = count > 0
        if not replaced:
            # Some MT engines convert our protected token into NLLB's unknown-token
            # spelling. Recover the original placeholder by its stable index.
            out, count = re.subn(rf"⁇\s*{i}\s*⁇", lambda _m: ph, out, count=1)
            replaced = count > 0
        if not replaced:
            # keep appending so UI format still works
            out = f"{out} {ph}".strip()
    out = re.sub(r"KBR\s*PHX\s*\d+\s*X\s*KBR|⁇\s*\d+\s*⁇|⟦\s*PH\d+\s*⟧", "", out, flags=re.IGNORECASE)
    out = re.sub(r"[ \t]{2,}", " ", out).strip()
    return out


def should_skip_translation(name: str, text: str) -> bool:
    stripped = text.strip()
    if name in NON_TRANSLATABLE_KEYS or not stripped or stripped in PLACEHOLDERS or SKIP.match(stripped):
        return True
    if "$BASE_URL" in stripped or re.match(r"^(?:https?://|www\.|@)[^\s]+$", stripped, re.IGNORECASE):
        return True
    if re.search(r"\.(?:json|xml|apk|zip)(?:$|\?)", stripped, re.IGNORECASE):
        return True
    without_placeholders = PLACEHOLDER_RE.sub("", stripped)
    return not any(char.isalpha() for char in without_placeholders)


def error_summary(error: Exception) -> str:
    """Keep provider exceptions concise; some expose their full language catalog."""
    first_line = str(error).splitlines()[0] if str(error).splitlines() else type(error).__name__
    return f"{type(error).__name__}: {first_line[:180]}"


def needs_translation_repair(source: str, translated: str) -> bool:
    """Flag machine-translation artifacts and lost Android formatting tokens."""
    return (
        not translated.strip()
        or "⁇" in translated
        or "⟦" in translated
        or sorted(PLACEHOLDER_RE.findall(source)) != sorted(PLACEHOLDER_RE.findall(translated))
    )


def write_locale(path: Path, locale_tag: str, pairs: dict[str, str], order: list[str]) -> None:
    # Preserve literal percent signs used by KabirUI named-slot strings.
    import xml.etree.ElementTree as ET
    base = Path(__file__).resolve().parents[1] / "app/src/main/res/values/strings.xml"
    literal = {e.get("name") for e in ET.parse(base).getroot() if e.get("formatted") == "false"}
    def element(name, value):
        attribute = ' formatted="false"' if name in literal else ""
        return f'    <string name="{name}"{attribute}>{escape_android(value)}</string>'
    lines = [
        '<?xml version="1.0" encoding="utf-8"?>',
        "<resources>",
        f"    <!-- UI catalog ({locale_tag}) — Android resource translations -->",
    ]
    seen = set()
    for name in order:
        if name not in pairs:
            continue
        seen.add(name)
        lines.append(element(name, pairs[name]))
    for name, text in sorted(pairs.items()):
        if name not in seen:
            lines.append(element(name, text))
    lines.append("</resources>")
    lines.append("")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text("\n".join(lines), encoding="utf-8")


def gtx_translate_batch(texts: list[str], tl: str) -> list[str]:
    """Translate multiple strings in one Google web request."""
    params = [("client", "dict-chrome-ex"), ("sl", "en"), ("tl", tl)]
    params.extend(("q", text) for text in texts)
    url = "https://translate.googleapis.com/translate_a/t?" + urllib.parse.urlencode(params)
    req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0 KabirUI-i18n"})
    with urllib.request.urlopen(req, timeout=40) as r:
        data = json.loads(r.read().decode("utf-8"))
    if isinstance(data, list) and len(data) == len(texts) and all(isinstance(item, str) for item in data):
        return data
    raise ValueError(f"Unexpected batch translation response for {len(texts)} strings")


def gtx_translate_one(text: str, tl: str) -> str:
    """Retry a batch-identical label alone in sentence case, not product-title case."""
    prepared, found = prepare_translation(text)
    parts = re.split(r"(KBRPHX\d+XKBR)", prepared)
    normalized = "".join(part if re.fullmatch(r"KBRPHX\d+XKBR", part) else part.lower() for part in parts)
    result = gtx_translate_batch([normalized], tl)
    if not result:
        return text
    translated = finish_translation(result[0], found)
    if text[:1].isupper() and translated:
        translated = translated[:1].upper() + translated[1:]
    return translated


def prepare_translation(text: str) -> tuple[str, list[str]]:
    protected, found = protect_placeholders(text)
    return protected.replace("…", "...").replace("–", "-"), found


def finish_translation(text: str, found: list[str]) -> str:
    return restore_protected(text, found).replace("...", "…")


def write_cache(path: Path, cache: dict[str, object]) -> None:
    temp = path.with_suffix(".json.tmp")
    temp.write_text(json.dumps(cache, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    temp.replace(path)


def mymemory_translate(text: str, target: str) -> str:
    global MYMEMORY_NEXT_CALL
    with MYMEMORY_RATE_LOCK:
        now = time.monotonic()
        wait = max(0.0, MYMEMORY_NEXT_CALL - now)
        if wait:
            time.sleep(wait)
        MYMEMORY_NEXT_CALL = time.monotonic() + MYMEMORY_MIN_INTERVAL_SECONDS
    query = urllib.parse.urlencode({"q": text, "langpair": f"en-US|{target}"})
    req = urllib.request.Request(
        f"https://api.mymemory.translated.net/get?{query}",
        headers={"User-Agent": "Mozilla/5.0 KabirUI-i18n"},
    )
    try:
        with urllib.request.urlopen(req, timeout=25) as response:
            payload = json.loads(response.read().decode("utf-8"))
    except Exception as error:
        if getattr(error, "code", None) == 429:
            return text
        raise
    translated = payload.get("responseData", {}).get("translatedText", "")
    return html.unescape(translated).strip() if isinstance(translated, str) and translated.strip() else text


def translate_one(text: str, tl: str, folder: str) -> str:
    if not text.strip() or text.strip() in PLACEHOLDERS or SKIP.match(text.strip()):
        return text
    protected, found = prepare_translation(text)
    for attempt in range(5):
        try:
            out = gtx_translate(protected, tl)
            if out and out.strip():
                return finish_translation(out, found)
        except Exception as e:
            wait = 1.5 + attempt * 2
            print(f"    gtx fail ({folder}): {error_summary(e)}; sleep {wait}s", flush=True)
            time.sleep(wait)
    try:
        out = mymemory_translate(protected, MM_TARGET.get(folder, "en-US"))
        if out and out.strip():
            out = restore_protected(out, found)
            out = out.replace("...", "…")
            return out
    except Exception as e:
        print(f"    mymemory fail ({folder}): {error_summary(e)}", flush=True)
    return ""


def translate_one_mymemory(text: str, folder: str) -> str:
    """Translate one damaged entry through MyMemory, protecting UI placeholders."""
    if not text.strip() or text.strip() in PLACEHOLDERS or SKIP.match(text.strip()):
        return text
    protected, found = prepare_translation(text)
    target = MM_TARGET.get(folder)
    if not target:
        return text
    for attempt in range(3):
        try:
            out = mymemory_translate(protected, target)
            if out and out.strip():
                out = finish_translation(out, found)
                if not needs_translation_repair(text, out):
                    return out
        except Exception as e:
            print(f"    MyMemory fail ({folder}): {error_summary(e)}; attempt {attempt + 1}/3", flush=True)
            if attempt < 2:
                time.sleep(1 + attempt)
    return text


def process_locale(
    folder_suffix: str,
    tl: str,
    english: dict[str, str],
    order: list[str],
    force: bool,
    delay: float,
    repair_broken: bool = False,
    mymemory_only: bool = False,
) -> tuple[str, int, int, int]:
    out_path = RES / f"values-{folder_suffix}" / "strings_ui.xml"
    CACHE.mkdir(parents=True, exist_ok=True)
    cache_path = CACHE / f"{folder_suffix}.json"
    cache: dict[str, str] = {}
    verified_unchanged: set[str] = set()
    dual_verified_unchanged: set[str] = set()
    if cache_path.exists() and not force:
        cache = json.loads(cache_path.read_text(encoding="utf-8"))
        verified_unchanged = set(cache.get(UNCHANGED_VERIFIED_KEY, []))
        dual_verified_unchanged = set(cache.get(DUAL_VERIFIED_KEY, []))
        for name, translated in list(cache.items()):
            if name in {UNCHANGED_VERIFIED_KEY, DUAL_VERIFIED_KEY}:
                continue
            source = english.get(name)
            if source is None:
                continue
            if needs_translation_repair(source, str(translated)):
                cache.pop(name, None)
                verified_unchanged.discard(name)
                dual_verified_unchanged.discard(name)
            elif translated == source and not can_keep_identical(
                name, source, str(translated), second_engine_confirmed=name in dual_verified_unchanged
            ):
                cache.pop(name, None)
                verified_unchanged.discard(name)
                dual_verified_unchanged.discard(name)

    if out_path.exists() and not force:
        existing = parse_file(out_path)
        for name, text in existing.items():
            en = english.get(name)
            if en is not None and text != en and not needs_translation_repair(en, text) and name not in cache:
                cache[name] = text

    pending = [
        n for n in order
        if n in english and (
            n not in cache
            or (repair_broken and needs_translation_repair(english[n], str(cache.get(n, ""))))
        )
    ]
    total = sum(1 for n in order if n in english)
    print(f"{folder_suffix}/{tl}: {len(cache)}/{total} done, {len(pending)} pending", flush=True)

    skipped = [n for n in pending if should_skip_translation(n, english[n])]
    for name in skipped:
        cache[name] = english[name]
        verified_unchanged.add(name)
    translatable = [n for n in pending if n not in set(skipped)]
    done = 0
    unresolved = 0

    if mymemory_only:
        for index, name in enumerate(translatable, 1):
            translated = translate_one_mymemory(english[name], folder_suffix)
            if (
                translated
                and translated != english[name]
                and not needs_translation_repair(english[name], translated)
            ):
                cache[name] = translated
                verified_unchanged.discard(name)
                dual_verified_unchanged.discard(name)
            elif always_keep_identical(name, english[name]) and translated == english[name]:
                cache[name] = english[name]
                verified_unchanged.add(name)
                dual_verified_unchanged.discard(name)
            elif translated == english[name] and locale_exact_override(folder_suffix, name):
                cache[name] = locale_exact_override(folder_suffix, name) or english[name]
                verified_unchanged.discard(name)
                dual_verified_unchanged.discard(name)
            elif translated == english[name] and can_keep_identical(
                name, english[name], translated, second_engine_confirmed=False
            ):
                cache[name] = translated
                verified_unchanged.add(name)
                dual_verified_unchanged.add(name)
            else:
                cache.pop(name, None)
                verified_unchanged.discard(name)
                dual_verified_unchanged.discard(name)
                unresolved += 1
                reason = "unchanged English result" if translated == english[name] else "translation missing or damaged"
                print(f"  WARN {folder_suffix}/{name}: {reason}", flush=True)
            if index % 25 == 0 or index == len(translatable):
                cache[UNCHANGED_VERIFIED_KEY] = sorted(verified_unchanged)
                cache[DUAL_VERIFIED_KEY] = sorted(dual_verified_unchanged)
                write_cache(cache_path, cache)
                print(f"  {folder_suffix}: {index}/{len(translatable)} strings", flush=True)
            if delay > 0:
                time.sleep(delay)

    # Keep request URLs compact while making each request useful. Google accepts
    # repeated q parameters and returns one translated string per input string.
    batches: list[list[str]] = []
    batch: list[str] = []
    batch_chars = 0
    for name in ([] if mymemory_only else translatable):
        protected, _ = prepare_translation(english[name])
        size = len(urllib.parse.quote(protected, safe=""))
        if batch and (len(batch) >= 30 or batch_chars + size > 3800):
            batches.append(batch)
            batch = []
            batch_chars = 0
        batch.append(name)
        batch_chars += size
    if batch:
        batches.append(batch)

    for batch_index, names in enumerate(batches, 1):
        prepared = [prepare_translation(english[name]) for name in names]
        payload = [text for text, _found in prepared]
        result: list[str] | None = None
        for attempt in range(7):
            try:
                result = gtx_translate_batch(payload, tl)
                break
            except Exception as e:
                if attempt == 6:
                    print(f"  WARN {folder_suffix} batch {batch_index}/{len(batches)} failed: {error_summary(e)}", flush=True)
                    break
                wait = min(2 ** attempt, 45)
                print(f"    batch retry ({folder_suffix}): {error_summary(e)}; sleep {wait}s", flush=True)
                time.sleep(wait)

        if result is not None:
            for name, translated, (_source, found) in zip(names, result, prepared):
                final = finish_translation(translated, found)
                if (
                    final.strip()
                    and final != english[name]
                    and not needs_translation_repair(english[name], final)
                ):
                    cache[name] = final
                    verified_unchanged.discard(name)
                    dual_verified_unchanged.discard(name)
                elif final == english[name] and locale_exact_override(folder_suffix, name):
                    cache[name] = locale_exact_override(folder_suffix, name) or english[name]
                    verified_unchanged.discard(name)
                    dual_verified_unchanged.discard(name)
                elif final == english[name] and can_keep_identical(
                    name, english[name], final, second_engine_confirmed=False
                ):
                    cache[name] = final
                    verified_unchanged.add(name)
                    dual_verified_unchanged.add(name)
                else:
                    retried_google = ""
                    if final == english[name]:
                        try:
                            retried_google = gtx_translate_one(english[name], tl)
                        except Exception as e:
                            print(f"    single retry ({folder_suffix}/{name}): {error_summary(e)}", flush=True)
                    if retried_google and retried_google != english[name] and not needs_translation_repair(english[name], retried_google):
                        cache[name] = retried_google
                        verified_unchanged.discard(name)
                        dual_verified_unchanged.discard(name)
                        continue
                    fallback = translate_one_mymemory(english[name], folder_suffix)
                    if fallback and fallback != english[name] and not needs_translation_repair(english[name], fallback):
                        cache[name] = fallback
                        verified_unchanged.discard(name)
                        dual_verified_unchanged.discard(name)
                    elif fallback == english[name] and locale_exact_override(folder_suffix, name):
                        cache[name] = locale_exact_override(folder_suffix, name) or english[name]
                        verified_unchanged.discard(name)
                        dual_verified_unchanged.discard(name)
                    elif fallback == english[name] and can_keep_identical(
                        name, english[name], fallback, second_engine_confirmed=True
                    ):
                        cache[name] = fallback
                        verified_unchanged.add(name)
                        dual_verified_unchanged.add(name)
                    else:
                        cache.pop(name, None)
                        verified_unchanged.discard(name)
                        dual_verified_unchanged.discard(name)
                        unresolved += 1
                        reason = "unchanged English result" if final == english[name] else "translation missing or damaged"
                        print(f"  WARN {folder_suffix}/{name}: {reason}", flush=True)
        else:
            for name in names:
                fallback = translate_one_mymemory(english[name], folder_suffix)
                if fallback and fallback != english[name] and not needs_translation_repair(english[name], fallback):
                    cache[name] = fallback
                    verified_unchanged.discard(name)
                    dual_verified_unchanged.discard(name)
                elif fallback == english[name] and locale_exact_override(folder_suffix, name):
                    cache[name] = locale_exact_override(folder_suffix, name) or english[name]
                    verified_unchanged.discard(name)
                    dual_verified_unchanged.discard(name)
                elif fallback == english[name] and can_keep_identical(
                    name, english[name], fallback, second_engine_confirmed=False
                ):
                    cache[name] = fallback
                    verified_unchanged.add(name)
                    dual_verified_unchanged.add(name)
                elif fallback == english[name] and always_keep_identical(name, english[name]):
                    cache[name] = fallback
                    verified_unchanged.add(name)
                    dual_verified_unchanged.discard(name)
                else:
                    cache.pop(name, None)
                    verified_unchanged.discard(name)
                    dual_verified_unchanged.discard(name)
                    unresolved += 1
        done += len(names)
        if batch_index % 4 == 0 or batch_index == len(batches):
            cache[UNCHANGED_VERIFIED_KEY] = sorted(verified_unchanged)
            cache[DUAL_VERIFIED_KEY] = sorted(dual_verified_unchanged)
            write_cache(cache_path, cache)
            print(f"  {folder_suffix}: {done}/{len(translatable)} strings", flush=True)
        if delay > 0:
            time.sleep(delay)

    cache[UNCHANGED_VERIFIED_KEY] = sorted(verified_unchanged)
    cache[DUAL_VERIFIED_KEY] = sorted(dual_verified_unchanged)
    write_cache(cache_path, cache)
    merged = {n: cache.get(n, english[n]) for n in order if n in english}
    write_locale(out_path, folder_suffix, merged, order)
    translated_count = sum(
        1 for name, text in merged.items()
        if text != english.get(name)
        or should_skip_translation(name, text)
        or name in verified_unchanged
        or can_keep_identical(name, english.get(name, ""), text, second_engine_confirmed=name in dual_verified_unchanged)
    )
    fallback_count = sum(
        1 for name in english
        if merged.get(name) == english[name]
        and name not in verified_unchanged
        and not should_skip_translation(name, english[name])
        and not can_keep_identical(name, english[name], merged.get(name, ""), second_engine_confirmed=name in dual_verified_unchanged)
    )
    print(f"DONE {folder_suffix}: {translated_count}/{len(merged)} translated, {fallback_count} English fallbacks", flush=True)
    return folder_suffix, translated_count, len(merged), unresolved


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("locales", nargs="*")
    ap.add_argument("--force", action="store_true")
    ap.add_argument("--repair-broken", action="store_true", help="retranslate missing strings, damaged markers, and lost placeholders")
    ap.add_argument("--mymemory-only", action="store_true", help="skip Google Translate and use the MyMemory fallback")
    ap.add_argument("--delay", type=float, default=0.08)
    ap.add_argument("--workers", type=int, default=3)
    args = ap.parse_args()

    english_all = parse_file(RES / "values/strings.xml")
    sample_ui = next(RES.glob("values-*/strings_ui.xml"), None)
    if sample_ui:
        order = list(parse_file(sample_ui).keys())
        for name in english_all:
            if name not in order:
                order.append(name)
        english = {n: english_all[n] for n in order if n in english_all}
    else:
        order = list(english_all.keys())
        english = english_all

    targets = args.locales or list(FOLDER_TL.keys())
    jobs = [(s, FOLDER_TL[s]) for s in targets if s in FOLDER_TL]
    print(f"Locales: {len(jobs)}, strings: {len(english)}, workers: {args.workers}, repair_broken: {args.repair_broken}, mymemory_only: {args.mymemory_only}", flush=True)

    round_number = 0
    pending_jobs = jobs
    while pending_jobs:
        round_number += 1
        print(f"Starting translation pass {round_number}, locales: {len(pending_jobs)}", flush=True)
        if args.workers <= 1:
            results = [
                process_locale(suffix, tl, english, order, args.force if round_number == 1 else False,
                               args.delay, args.repair_broken, args.mymemory_only)
                for suffix, tl in pending_jobs
            ]
        else:
            with ThreadPoolExecutor(max_workers=args.workers) as ex:
                futs = [
                    ex.submit(process_locale, suffix, tl, english, order,
                              args.force if round_number == 1 else False,
                              args.delay, args.repair_broken, args.mymemory_only)
                    for suffix, tl in pending_jobs
                ]
                results = [fut.result() for fut in as_completed(futs)]
        pending_jobs = [
            (suffix, FOLDER_TL[suffix])
            for suffix, _translated, _total, unresolved in results
            if unresolved > 0
        ]
        if pending_jobs:
            print(f"{sum(1 for _ in pending_jobs)} locale(s) still have unresolved strings; retrying", flush=True)
            time.sleep(min(30, 3 * round_number))

    print("ALL LOCALES COMPLETE", flush=True)


if __name__ == "__main__":
    main()
