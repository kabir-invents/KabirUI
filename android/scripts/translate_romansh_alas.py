#!/usr/bin/env python3
"""Translate the KabirUI string catalog into Rumantsch Grischun via ALAS.

ALAS accepts German as its source language. This helper therefore translates
English to German with Google's batch endpoint, then German to Romansh with
the public ALAS job API. Only the Romansh cache and resource XML are written.
"""
from __future__ import annotations

import argparse
import json
import re
import time
import urllib.error
import urllib.parse
import urllib.request
import xml.sax.saxutils as xml
from concurrent.futures import ThreadPoolExecutor, as_completed
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app/src/main/res"
SOURCE = RES / "values/strings.xml"
OUTPUT = RES / "values-rm/strings_ui.xml"
CACHE = ROOT / "work/i18n_resource_cache/rm.json"
ALAS_ROOT = "https://alas.liarumantscha.ch"
GOOGLE_BATCH_URL = "https://translate.googleapis.com/translate_a/t"
CONTEXT_VERSION_KEY = "__romansh_context_version__"
CONTEXT_VERSION = 3

STRING_RE = re.compile(r'<string\s+name="([^"]+)"[^>]*>(.*?)</string>', re.DOTALL)
PLACEHOLDER_RE = re.compile(
    r"\$[A-Za-z_][A-Za-z0-9_]*|%(?:\d+\$)?[-#+0]*(?:\d+)?(?:\.\d+)?[sdif]|%%"
)
SKIP_PUNCTUATION_RE = re.compile(r"^[\W\d_$%]+$", re.UNICODE)
URL_RE = re.compile(r"^(?:https?://|www\.)\S+$", re.IGNORECASE)
FILENAME_RE = re.compile(r"^[\w.-]+\.(?:json|xml|png|jpg|jpeg|svg|webp|apk|txt)$", re.IGNORECASE)
VERIFIED_IDENTICAL_KEY = "__kabirui_verified_identical__"
GERMAN_STAGE_KEY = "__stage_en_de__"
ALAS_PLAIN_KEYS = {
    "settings_font", "show_date", "use_this_layout", "label_new",
    "applications_uninstall_permissions", "query", "quick_note_voice_microphone_dictate_speech",
    "title", "quick", "style",
}
# These are formatting, code, or product tokens in the app's own lookup table.
# Preserve the source spelling exactly rather than translating a protocol label.
VERBATIM_KEYS = {
    "a_z", "kabirui_apps", "date_e_target", "featureid", "n_a",
    "wi_fi", "wi_fi_2", "wifi", "wifi_2", "yyyy_mm_dd",
    "aa", "ap", "f", "m", "s", "t", "w", "local_01",
    "application_json", "bluetooth", "config", "http", "https", "utf_8",
    "d_m_yyyy", "dd_mm_yyyy", "eee_d_mmm", "eee_mmm_d", "eee_mmmm_d",
    "h_mm_a", "hh", "mm_ss", "yyyy_mm_dd_t_hh_mm",
    "a_za_z0_9_1_48", "applabel", "keepcategories", "recentcount", "showmostused",
    "optdouble", "webfirst", "contact_call_contactkey", "search_contact_call_contactkey",
    "search_contact_message_contactkey", "kabir_invents",
    "app_provider", "badgecounts", "badgeenabled", "beta", "beta_2", "beta_3",
    "collection_widget_kind", "collection_widget_edit_kind", "contact_message_contactkey",
    "drawer_page_page", "drawersortmode_most_used", "drawersortmode_newest",
    "kabirinvents_com", "kabirui_2", "kabirui_id_styles_json", "kabiruimarket",
    "recent_count_count", "studio_export_id", "studio_fine_tune_id", "studio_import_id",
    "studio_pack_status_id", "studio_profile_name_id", "studio_profiles_id",
    "studio_save_current_id", "studio_undo_id", "text_2", "textscale",
    "web_suggestion_it", "web_suggestion_suggestion", "web_suggestion_first_it",
    "web_suggestion_first_suggestion", "count_5_language_en_format_json",
    "locale_getdefault_format_now", "rainchancepercent", "t_2", "settings_optional_feature_disable_pendingid",
    "settings_optional_feature_row_optionalfeatureid", "settings_optional_feature_toggle_optionalfeatureid",
    "showampm", "showcondition", "showdate", "showhourlyforecast", "showmetrics",
    "time24", "cloudcover", "dateformat", "detailscale", "homesetup", "www", "admin1",
    "e", "h", "n", "ne", "nw", "se", "sw", "studio_profile_save_confirm_id",
    "to_folder_children_size", "c_apps", "headlines_section_topic_business",
    "headlines_section_topic_entertainment", "headlines_section_topic_science",
    "headlines_section_topic_technology", "headlines_section_topic_world",
    "n_1080p", "n_720p", "a_za_z0_9", "app_index", "appcount",
    "eee_dd_mmm_yyyy_hh_mm_ss_zzz", "eeee_mmm_d", "h_mm", "href", "iconuri",
    "kabir_launcher_clean_jpg", "kabirui_backup_zip", "kabirui_1_0_android",
    "kabirui_3_1_android", "market_details_id_com_nothing_smartcenter", "maxitems",
    "pendingpage", "pubdate", "showcompleted", "showlabel", "sm_l705f", "spotify",
    "wallpaper_tone_tone", "widget_id", "to_json_optjsonobject", "to_listof",
    "r_string_wallpaper_colors_else_r_string_accent_color",
    "uistring_r_string_larger_touch_targets_else_uist_cb2ea163", "n_1_0_100_toint",
    "true_r_string_frosted_label_else_r_string_clear", "home_layout_columns_value",
    "home_layout_rows_value", "widgetcount", "tel_number", "wallpapermarket",
    "watch_ultra", "clock_face_minute", "clock_face_second",
}
ALLOWED_UNCHANGED_KEYS = VERBATIM_KEYS | {
    "app", "apps", "contacts", "digital", "minimal", "widget", "widgets", "zoom",
    "app_name", "settings_google_news", "google_news", "instagram", "kabirui",
    "kabirui_12_45", "kabirui_market", "play_store", "reuters", "settings_kabirui_market",
    "fahrenheit_f", "celsius_c", "moonwell", "spectral_sweep", "squircle", "sunline",
    "welcome_label", "kabirui_apps_2", "google", "analog", "blue", "center", "code", "cobalt",
    "coral", "format", "lavender", "manual", "mauve", "rose", "serif", "terracotta",
    "text", "accent", "accent_2", "dock", "phone", "camera", "contacts_2", "apps_2",
    "apps_3", "bluetooth_2", "str_private", "camera", "phone", "dock", "numeric",
    "camera_2", "phone_2", "dialer", "halo", "lilac", "original", "square", "square_2",
    # These are valid Rumantsch cognates/loanwords even when ALAS leaves German unchanged.
    "stable", "private_offline", "style",
}
# A standalone preposition is used as a range connector in hardcoded UI text.
# Keep the surrounding spaces because the caller composes it between values.
ROMANSH_CONTEXT_OVERRIDES = {
    "to": " fin ",
    # These common labels were returned unchanged by ALAS; use the known UI meaning.
    "settings_language": "Lingua",
    "setup_language_title": "Lingua",
    "settings_home_modes": "Modas da la pagina principala",
    "quick": "Spert",
    "add_tool": "Aggiuntar utensil",
    "create_backup": "Arcunar ina copia da segirezza",
    "loading_widgets": "Chargiar widgets…",
    "n_10_presets": "10 configuraziuns predefinidas",
    "quiet": "Senza moviment",
    "remove": "Allontanar",
    "remove_widget": "Allontanar il widget",
    "reset_this_app": "Reinizialisar questa app",
    "restore_from_backup": "Restaurar ina copia da segirezza",
    "show_details": "Mussar ils detagls",
    "widget_added": "Widget agiuntà",
    "widget_appearance": "Cumparsa dal widget",
    "widget_size": "Grondezza dal widget",
    "widget_title": "Titel dal widget",
    "effects_more": "Dapli",
    "unlock_hidden_apps": "Sblundar las apps zuppentadas",
    "location": "Lieu",
    "focus": "Concentraziun",
    "countdown": "Conter enavos",
    "update_available_version": "Actualisaziun disponibla: v",
    "date_yyyy_mm_dd": "Data · YYYY-MM-DD",
    "duration_minutes": "$count minutas",
    "app_drawer_and_widget_picker": "Menu d'apps e selecziunader da widgets",
    "app_details": "Detagls da l'app",
    "appcount_apps_added_to_your_home_screen": "$appCount apps èn vegnidas agiuntadas a tia pagina principala.",
    "layout": "Disposiziun",
    "no_music_apps_found": "Chattà naginas apps da musica.",
    "label_hold_to_manage": "$label, tegna premì per administrar",
    "app_categories": "Categorias d'apps",
    "hide_search": "Zuppentar la tschertga",
    "no_app_widgets_found": "Nagin widget d'app chattà.",
    "no_apps_match_this_search": "Nagina app correspunda a questa tschertga.",
    "no_widgets_match_your_search": "Nagin widget correspunda a tia tschertga.",
    "recently_added": "Agiuntà dacurt",
    "this_setup_could_not_be_saved": "Questa configuraziun n'ha betg pudì vegnir memorisada.",
    "this_style_pack_is_empty_or_too_large": "Quest pachet da stils è vid u memia grond.",
    "you_can_save_up_to_max_profiles_per_app_profiles_here": "Ti pos arcunar fin a $MAX_PROFILES_PER_APP profiels qua.",
    "settings_feature_turn_off": "Deactivar %1$s?",
    "settings_feature_change_error": "Impussibel d'actualisar %1$s. Emprova anc ina giada.",
    "turn_off_named_feature_question": "Deactivar $app?",
    "named_feature_turned_off": "La funcziun $app è vegnida deactivada.",
    "couldnt_update_named_app": "Impussibel d'actualisar $app. Emprova anc ina giada.",
    "folder_app_count": "Dumber d'apps: $count",
    "files_indexed_count": "$count datotecas indexadas",
    "pocket_item_empty_prompt": "Tocca Modifitgar per agiuntar $content.",
    "widget_count_label": "Dumber da widgets: $count",
    "app_widget_count": "Dumber da widgets: $count",
    "pocket_checklist_done_count": "$done da $total terminads",
    "setup_dock_spot": "Posiziun da la barra $number",
    "pocket_days_to_go_plural": "$count dis restants",
    "pocket_day_streak_singular": "Seria da $count dis",
    "pocket_app_stack_count": "Dumber d'apps: $count",
    "setup_selected_apps_limit": "$count da $max apps",
    "countdown_2": "Conter enavos",
    "focus_2": "Concentraziun",
    "countdown_widget": "Widget da countdown",
    "music_app": "App da musica",
    "music_widget": "Widget da musica",
    "other_widgets": "Auters widgets",
    "segments": "Partiziuns",
    "power_sweep": "Progress da la battaria",
    "clock_layout": "Disposiziun da l'ura",
    "hours": "uras",
    "left_2": "A sanestra",
    "missing_parenthesis": "Parentaisa mancanta",
    "moon_empire": "Imperi lunar",
    "note_2": "nota",
    "not_an_expression": "Quai n'è nagina expressiun.",
    "numeric": "numeric",
    "monospace": "Spaziatura fixa",
    "phone": "Telefon",
    "rainsoon": "plover bainprest",
    "text_color": "Colur dal text",
    "timer_widget": "Widget timer",
    "accent": "Colur d'accent",
    "accent_2": "colur d'accent",
    "start": "cumenzar ",
    "cloudy": "Nuvolus",
    "lavender": "Lavanda",
    "ocean": "Oceàn",
    "rose": "Rosa",
    "violet": "Violèt",
    "olive": "Oliva",
    "this_style_pack_is_empty_or_too_large": "Quest pachet da stils è vid u memia grond.",
    "app_labels": "Etichettas d'apps",
    "dialer": "App da telefon",
    "file_could_not_be_opened": "La datoteca n'ha betg pudì vegnir averta.",
    "link": "Colliaziun",
    "live_charge_and_charging_status": "Stadi da la battaria e da la chargia en temp real",
    "mono": "Monocrom",
    "mono_2": "monocrom",
    "orbit": "Orbita",
    "start_a_session_and_keep_your_completed_rounds": "Cumenza ina sessiun e salva ils rounds terminads.",
    "terms_of_use": "Cundiziuns d'utilisaziun",
    "warm": "Chaud",
    "warm_2": "chaud",
    "cool": "Fraid",
    "cool_2": "fraid",
    "home_mode_preview_summary": "$appCount apps · $widgetCount widgets · agen fund da maletg",
    "saved_profiles_count": "$count da 8 profiels memorisads",
    "wallpaper_dim_percent": "$percent% scurì",
    "release_channel_label": "Versiun $channel",
    "added": "Agiuntà",
    "channel": "Canal",
    "mode": "Modus",
    "page": "Pagina",
    "replaced": "Remplazzà",
    "skipped": "Sursaltà",
}
# ALAS translates short changelog tags more naturally with their implied noun.
# The UI displays only the adjective, so remove the context word afterward.
PLAIN_SUFFIXES_TO_TRIM = {"label_new": " versiun"}
GERMAN_CONTEXT_OVERRIDES = {
    # Google translates these short UI labels without their app context.
    # Use clearer German source phrases before the German-to-Romansh step.
    "settings_section_look": "Aussehen",
    "settings_section_wallpaper_style": "Hintergrundbild und Stil",
    "settings_resume_schedule": "Zeitplan fortsetzen",
    "back": "Zurück zur vorherigen Seite",
    "show_clock_widget": "Uhr-Widget einblenden",
    "settings_language_subtitle": "Sprache des Launchers",
    "settings_font": "Schriftart",
    "settings_preset_accessibility_sub": "Textgröße, Kontrast und gut erreichbare Schaltflächen",
    "language_search_placeholder": "Nach Sprachen suchen",
    "app_drawer_settings": "Einstellungen für das App-Menü",
    "app_library_styles": "Stile der App-Bibliothek",
    "app_suggestions": "Vorschläge für Apps",
    "gesture_profiles": "Profile für Gesten",
    "headlines_beside_home": "Nachrichten neben der Startseite",
    "no_kabirui_widgets_saved_here_yet": "Bis jetzt wurden hier noch keine KabirUI-Widgets gespeichert.",
    "recent": "Zuletzt verwendete Apps",
    "save_current": "Aktuelle Auswahl speichern",
    "show_date": "Datum anzeigen",
    "web_suggestions": "Suchvorschläge aus dem Web",
    "after_app_results": "Nachdem die App-Ergebnisse angezeigt wurden",
    "app_options": "Optionen für die App",
    "no_apps_in_this_category_yet": "In dieser Kategorie sind noch keine Apps.",
    "bold": "Fette Schrift",
    "home_features": "Funktionen auf der Startseite",
    "quick_note": "Kurze Notiz",
    "sort": "Ordnen",
    "style_saved": "Der Stil wurde gespeichert",
    "topic_chips_for_tech_world_and_more": "Themenauswahl für Technik, Welt und mehr",
    "tune_your_app_library": "App-Bibliothek anpassen",
    "frosted_label": "Mattglas",
    "widget_favorites_empty_title": "Bislang wurden keine Widgets gespeichert.",
    "edit_folder": "Die App-Gruppe bearbeiten",
    "use_this_layout": "Dieses Layout verwenden →",
    "home_pages": "Startseiten",
    "app_stacks": "App-Gruppen",
    "media_playback_controls_and_album_art": "Mediensteuerung und Albumcover",
    "flip_tiles": "Kacheln umdrehen",
    "edge_notes": "Notizen am Rand",
    "date_yyyy_mm_dd": "Datum · YYYY-MM-DD",
    "quick_note_widget_page_title": "Widget für eine kurze Notiz",
    "quick_note_widget_page_subtitle": "Gib eine Notiz ein oder diktiere sie.",
    "label_new": "Neue Version",
    "applications_uninstall_permissions": "Berechtigung zum Deinstallieren von Apps",
    "query": "Suchbegriff",
    "quick_note_voice_microphone_dictate_speech": "Kurze Notiz per Sprache und Mikrofon diktieren",
    "title": "Seitentitel",
    "agenda_tile": "Kachel für Kalendertermine",
    "beacon": "Leuchtsignal",
    "glass_chips": "Glasartige Filterchips",
    "link_board": "Tafel für Links",
    "matrix_meter": "Batterieanzeige im Matrix-Stil",
    "minute_sweep": "Minutenzeiger mit kontinuierlicher Bewegung",
    "mono_stack": "Monochrome Stapelansicht",
    "mono_terminal": "Monochromes Terminal",
    "power_dock": "Batterie-Dock",
    "quiet_blocks": "Dezente Blöcke",
    "quiet_gauge": "Dezente Messanzeige",
    "quiet_halo": "Dezenter Lichtkreis",
    "settings_language": "Sprache",
    "setup_language_title": "Sprache",
    "settings_home_modes": "Startbildschirm-Modi",
    "explore": "Entdecken",
    "links": "Gespeicherte Verknüpfungen",
    "add_tool": "Ein Werkzeug hinzufügen",
    "create_backup": "Eine Sicherungskopie speichern",
    "loading_widgets": "Widgets werden geladen…",
    "n_10_presets": "10 vordefinierte Konfigurationen",
    "quiet": "Keine Bewegung",
    "remove": "Entfernen",
    "remove_widget": "Das Widget entfernen",
    "reset_this_app": "Diese App zurücksetzen",
    "restore_from_backup": "Eine Sicherungskopie wiederherstellen",
    "show_details": "Die Details anzeigen",
    "widget_added": "Widget hinzugefügt",
    "widget_appearance": "Erscheinungsbild des Widgets",
    "widget_size": "Größe des Widgets",
    "widget_title": "Titel des Widgets",
    "effects_more": "Mehr",
    "unlock_hidden_apps": "Verborgene Apps einblenden",
    "no_music_apps_found": "Keine Musik-Apps gefunden.",
    "updates_and_more_from_kabir_invents": "Neuigkeiten und mehr von Kabir Invents.",
    "home_layout_styles": "Stile für das Layout des Startbildschirms",
    "invalid_kabirui_feature_preview_host": "Ungültiger Host für die KabirUI-Funktionsvorschau",
    "no_app_widgets_found": "Keine App-Widgets gefunden.",
    "no_app_widgets_saved_here_yet": "Hier wurden noch keine App-Widgets gespeichert.",
    "no_apps_match_this_search": "Keine Apps entsprechen dieser Suche.",
    "no_widgets_match_your_search": "Keine Widgets entsprechen deiner Suche.",
    "recently_added": "Kürzlich hinzugefügt",
    "save_this_style": "Diesen Stil speichern",
    "this_setup_could_not_be_saved": "Dieses Setup konnte nicht gespeichert werden.",
    "countdown_unit_day": "Tag",
    "countdown_unit_hour": "Stunde",
    "countdown_unit_minute": "Minute",
    "duration_minutes": "$count Minuten",
    "drawer_selected_count": "$count ausgewählt",
    "folder_app_count": "Apps: $count",
    "widget_count_label": "Widgets: $count",
    "update_available_version": "Update verfügbar: v",
    "location": "Ort",
    "focus": "Konzentration",
    "explore": "Entdecken",
    "links": "Gespeicherte Verknüpfungen",
}


def unescape_android(value: str) -> str:
    return (
        xml.unescape(value)
        .replace("\\'", "'")
        .replace('\\"', '"')
        .replace("\\n", "\n")
    )


def escape_android(value: str) -> str:
    value = value.replace("\\", "\\\\")
    value = xml.escape(value, {"'": "\\'", '"': '\\"'})
    return value.replace("\n", "\\n")


def parse_strings(path: Path) -> dict[str, str]:
    text = path.read_text(encoding="utf-8")
    return {name: unescape_android(body) for name, body in STRING_RE.findall(text)}


def is_non_linguistic(name: str, text: str) -> bool:
    stripped = text.strip()
    if not stripped or SKIP_PUNCTUATION_RE.fullmatch(stripped):
        return True
    if "$BASE_URL" in stripped or URL_RE.fullmatch(stripped) or FILENAME_RE.fullmatch(stripped):
        return True
    without_placeholders = PLACEHOLDER_RE.sub("", stripped).strip()
    return not re.search(r"[A-Za-zÀ-ÖØ-öø-ÿ]", without_placeholders)


def sentinel_map(name: str, order_index: int, source: str) -> tuple[str, list[tuple[str, str]]]:
    """Replace formatting tokens/newlines with stable markers for both engines."""
    markers: list[tuple[str, str]] = []
    occurrence = 0

    def placeholder(match: re.Match[str]) -> str:
        nonlocal occurrence
        marker = f"QKBRPH{order_index:04d}X{occurrence:02d}QZ"
        markers.append((marker, match.group(0)))
        occurrence += 1
        return marker

    prepared = PLACEHOLDER_RE.sub(placeholder, source)
    if "\n" in prepared:
        marker = f"QKBRNL{order_index:04d}QZ"
        prepared = prepared.replace("\n", f" {marker} ")
        markers.append((marker, "\n"))
    return prepared.replace("…", "...").replace("–", "-"), markers


def german_context_with_markers(name: str, order_index: int, source: str, german: str) -> str:
    """Keep Android format placeholders intact in human-written German context."""
    _prepared, markers = sentinel_map(name, order_index, source)
    output = german
    for marker, original in markers:
        if original == "\n":
            continue
        if original not in output:
            raise ValueError(f"German context override for {name} dropped {original!r}")
        output = output.replace(original, marker, 1)
    return output


def restore_sentinels(text: str, markers: list[tuple[str, str]]) -> str:
    output = text
    for marker, original in markers:
        pattern = re.compile(re.escape(marker), re.IGNORECASE)
        matches = list(pattern.finditer(output))
        if len(matches) != 1:
            raise ValueError(f"Sentinel missing or duplicated: {marker}")
        output = pattern.sub(lambda _match, value=original: value, output, count=1)
    output = re.sub(r"[ \t]*\n[ \t]*", "\n", output)
    output = re.sub(r"(\S)\n([,.;:!?])\s*", r"\1\2\n", output)
    return output.replace("...", "…").strip()


def placeholders_match(source: str, translated: str) -> bool:
    return sorted(PLACEHOLDER_RE.findall(source)) == sorted(PLACEHOLDER_RE.findall(translated))


def normalized_phrase(value: str) -> str:
    return " ".join(value.split()).casefold()


def translation_is_unchanged(
    name: str,
    translated: str,
    source: str,
    german: str | None,
    order_index: int,
) -> bool:
    """Reject unchanged source/German for meaningful labels; accept declared terms only."""
    if name in ALLOWED_UNCHANGED_KEYS or is_non_linguistic(name, source):
        return False
    normalized = normalized_phrase(translated)
    if normalized == normalized_phrase(source):
        return True
    if isinstance(german, str):
        _prepared, markers = sentinel_map(name, order_index, source)
        try:
            german_restored = restore_sentinels(german, markers) if markers else german
        except ValueError:
            german_restored = german
        if normalized == normalized_phrase(german_restored):
            return True
    return False


def marker_preserved(text: str, marker: str) -> bool:
    return len(re.findall(re.escape(marker), text, re.IGNORECASE)) == 1


def atomic_cache_write(cache: dict[str, object]) -> None:
    CACHE.parent.mkdir(parents=True, exist_ok=True)
    temp = CACHE.with_suffix(".json.tmp")
    temp.write_text(json.dumps(cache, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    temp.replace(CACHE)


def request_json(url: str, *, data: bytes | None = None, headers: dict[str, str] | None = None,
                 timeout: int = 40, method: str | None = None) -> tuple[int, dict[str, object]]:
    req = urllib.request.Request(
        url,
        data=data,
        headers={"User-Agent": "Mozilla/5.0 KabirUI-Romansh-i18n", **(headers or {})},
        method=method,
    )
    with urllib.request.urlopen(req, timeout=timeout) as response:
        payload = json.loads(response.read().decode("utf-8"))
        return response.status, payload


def google_to_german(texts: list[str]) -> list[str]:
    params = [("client", "dict-chrome-ex"), ("sl", "en"), ("tl", "de")]
    params.extend(("q", text) for text in texts)
    url = GOOGLE_BATCH_URL + "?" + urllib.parse.urlencode(params)
    _status, data = request_json(url, timeout=45)
    if isinstance(data, list) and len(data) == len(texts) and all(isinstance(item, str) for item in data):
        return data
    raise ValueError(f"Unexpected Google batch response for {len(texts)} strings")


def submit_alas(text: str) -> str:
    body = json.dumps({
        "text": text,
        "source_lang": "de",
        "target_lang": "rm-rumgr",
    }, ensure_ascii=False).encode("utf-8")
    headers = {
        "Content-Type": "application/json",
        "Origin": ALAS_ROOT,
        "Referer": ALAS_ROOT + "/",
    }
    _status, data = request_json(
        ALAS_ROOT + "/api/translate",
        data=body,
        headers=headers,
        timeout=45,
        method="POST",
    )
    job_id = data.get("translate_job_id")
    if not isinstance(job_id, str) or not job_id:
        if data.get("status") == "finished" and isinstance(data.get("translation"), str):
            return str(data["translation"])
        raise ValueError(f"ALAS did not return a translation job id: {data}")
    deadline = time.monotonic() + 180
    pause = 0.8
    while time.monotonic() < deadline:
        _status, result = request_json(ALAS_ROOT + "/api/translate/" + job_id, timeout=30)
        state = result.get("status")
        if state == "finished" and isinstance(result.get("translation"), str):
            return str(result["translation"])
        if state in {"failed", "error"}:
            raise ValueError(f"ALAS job failed: {result.get('error')}")
        time.sleep(pause)
        pause = min(pause * 1.35, 3.5)
    raise TimeoutError(f"ALAS job timed out: {job_id}")


def make_alas_batch(records: list[tuple[str, int, str, list[tuple[str, str]]]]) -> tuple[str, dict[str, tuple[str, str, list[tuple[str, str]]]]]:
    nonce = str(int(time.time() * 1000))[-8:]
    blocks: list[str] = []
    sentinels: dict[str, tuple[str, str, list[tuple[str, str]]]] = {}
    for local_index, (name, order_index, german, markers) in enumerate(records):
        start = f"QKAL{nonce}{local_index:02d}SZX"
        end = f"QKAL{nonce}{local_index:02d}EZX"
        sentinels[name] = (start, end, markers)
        blocks.extend((start, german, end))
    return "\n".join(blocks), sentinels


def split_alas_translation(
    translation: str,
    records: list[tuple[str, int, str, list[tuple[str, str]]]],
    sentinels: dict[str, tuple[str, str, list[tuple[str, str]]]],
) -> dict[str, str]:
    result: dict[str, str] = {}
    for name, _order_index, _german, _markers in records:
        start, end, markers = sentinels[name]
        starts = list(re.finditer(re.escape(start), translation, re.IGNORECASE))
        ends = list(re.finditer(re.escape(end), translation, re.IGNORECASE))
        if len(starts) != 1 or len(ends) != 1 or starts[0].end() > ends[0].start():
            raise ValueError(f"ALAS changed block sentinels for {name}")
        segment = translation[starts[0].end():ends[0].start()].strip("\r\n \t")
        result[name] = restore_sentinels(segment, markers)
    return result


def translate_alas_group(
    records: list[tuple[str, int, str, list[tuple[str, str]]]],
    attempts: int,
) -> tuple[dict[str, str], list[str]]:
    """Translate one newline-delimited group, splitting if a marker is damaged."""
    for attempt in range(attempts):
        try:
            bundled, sentinels = make_alas_batch(records)
            translation = submit_alas(bundled)
            return split_alas_translation(translation, records, sentinels), []
        except Exception as error:
            if attempt + 1 < attempts:
                wait = min(2 ** attempt, 10)
                print(f"    ALAS retry ({len(records)} strings): {error}; sleep {wait}s", flush=True)
                time.sleep(wait)
    if len(records) > 1:
        midpoint = len(records) // 2
        left, left_failed = translate_alas_group(records[:midpoint], attempts)
        right, right_failed = translate_alas_group(records[midpoint:], attempts)
        left.update(right)
        return left, left_failed + right_failed
    name = records[0][0]
    return {}, [name]


def translate_alas_plain(
    name: str,
    german: str,
    source: str,
    markers: list[tuple[str, str]],
    attempts: int,
) -> tuple[dict[str, str], list[str]]:
    """Translate context-sensitive short labels without batch sentinels."""
    if markers:
        return {}, [name]
    for attempt in range(attempts):
        try:
            translated = submit_alas(german).strip()
            if translated.casefold() == german.strip().casefold():
                raise ValueError("ALAS returned the German source unchanged")
            if not placeholders_match(source, translated):
                raise ValueError("ALAS changed Android placeholders")
            return {name: translated}, []
        except Exception as error:
            if attempt + 1 < attempts:
                wait = min(2 ** attempt, 10)
                print(f"    ALAS retry plain ({name}): {error}; sleep {wait}s", flush=True)
                time.sleep(wait)
    return {}, [name]


def chunk_names(names: list[str], prepared: dict[str, str], *, max_items: int, max_chars: int) -> list[list[str]]:
    chunks: list[list[str]] = []
    current: list[str] = []
    length = 0
    for name in names:
        item_len = len(prepared[name])
        if current and (len(current) >= max_items or length + item_len > max_chars):
            chunks.append(current)
            current = []
            length = 0
        current.append(name)
        length += item_len
    if current:
        chunks.append(current)
    return chunks


def write_locale(pairs: dict[str, str], order: list[str]) -> None:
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
        "    <!-- KabirUI UI catalog (Rumantsch Grischun) -->",
    ]
    lines.extend(
        element(name, pairs[name])
        for name in order
    )
    lines.extend(("</resources>", ""))
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT.write_text("\n".join(lines), encoding="utf-8")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--google-workers", type=int, default=4)
    parser.add_argument("--alas-workers", type=int, default=3)
    parser.add_argument("--delay", type=float, default=0.1)
    parser.add_argument("--attempts", type=int, default=4)
    parser.add_argument("--passes", type=int, default=5)
    parser.add_argument("--cache-only", action="store_true", help="Update the cache without writing locale XML")
    args = parser.parse_args()

    english = parse_strings(SOURCE)
    order = list(english)
    indexes = {name: index for index, name in enumerate(order)}
    cache: dict[str, object] = {}
    if CACHE.exists():
        try:
            cache = json.loads(CACHE.read_text(encoding="utf-8"))
        except Exception as error:
            print(f"Ignoring unreadable cache and starting fresh: {error}", flush=True)
            cache = {}

    context_version_changed = cache.get(CONTEXT_VERSION_KEY) != CONTEXT_VERSION
    cache[CONTEXT_VERSION_KEY] = CONTEXT_VERSION

    verified_unchanged = set(cache.get(VERIFIED_IDENTICAL_KEY, []))
    german_cache = cache.get(GERMAN_STAGE_KEY, {})
    if not isinstance(german_cache, dict):
        german_cache = {}
    final_cache = {
        name: str(cache[name])
        for name in order
        if isinstance(cache.get(name), str)
        and placeholders_match(english[name], str(cache[name]))
        and (str(cache[name]) != english[name] or name in verified_unchanged or is_non_linguistic(name, english[name]))
    }
    for name in list(final_cache):
        german = german_cache.get(name) if isinstance(german_cache.get(name), str) else None
        if translation_is_unchanged(name, final_cache[name], english[name], german, indexes[name]):
            final_cache.pop(name, None)
    for name, german in GERMAN_CONTEXT_OVERRIDES.items():
        if name not in english:
            continue
        context_german = german_context_with_markers(name, indexes[name], english[name], german)
        same_as_german = (
            name in ALAS_PLAIN_KEYS
            and isinstance(final_cache.get(name), str)
            and final_cache[name].strip().casefold() == context_german.strip().casefold()
        )
        if context_version_changed or german_cache.get(name) != context_german or same_as_german:
            german_cache[name] = context_german
            final_cache.pop(name, None)
    for name in VERBATIM_KEYS:
        if name in english:
            final_cache[name] = english[name]
            verified_unchanged.add(name)
    for name, romansh in ROMANSH_CONTEXT_OVERRIDES.items():
        if name in english:
            final_cache[name] = romansh
            verified_unchanged.discard(name)
    for name in order:
        if name in cache and name not in final_cache:
            cache.pop(name, None)
    for name in order:
        if is_non_linguistic(name, english[name]):
            final_cache[name] = english[name]
            verified_unchanged.add(name)

    prepared: dict[str, str] = {}
    markers_by_name: dict[str, list[tuple[str, str]]] = {}
    for name in order:
        prepared[name], markers_by_name[name] = sentinel_map(name, indexes[name], english[name])

    print(f"English strings: {len(english)}; valid cached Romansh: {len(final_cache)}", flush=True)
    unresolved_german: list[str] = []
    unresolved_romansh: list[str] = []

    for pass_number in range(1, args.passes + 1):
        print(f"Pass {pass_number}/{args.passes}", flush=True)

        german_pending = [
            name for name in order
            if name not in final_cache
            and (not isinstance(german_cache.get(name), str)
                 or any(not marker_preserved(german_cache[name], marker) for marker, _original in markers_by_name[name]))
        ]
        if german_pending:
            german_chunks = chunk_names(german_pending, prepared, max_items=30, max_chars=3600)
            print(f"  English to German: {len(german_pending)} strings in {len(german_chunks)} batches", flush=True)
            with ThreadPoolExecutor(max_workers=max(1, args.google_workers)) as pool:
                future_map = {
                    pool.submit(
                        _retry_google_batch,
                        [prepared[name] for name in names],
                        args.attempts,
                    ): names
                    for names in german_chunks
                }
                done = 0
                for future in as_completed(future_map):
                    names = future_map[future]
                    try:
                        translated = future.result()
                        for name, german in zip(names, translated):
                            if all(marker_preserved(german, marker) for marker, _original in markers_by_name[name]):
                                german_cache[name] = german
                            else:
                                german_cache.pop(name, None)
                        done += len(names)
                    except Exception as error:
                        unresolved_german.extend(names)
                        print(f"  WARN German batch unresolved ({len(names)}): {error}", flush=True)
                    if done and done % 120 == 0:
                        cache[GERMAN_STAGE_KEY] = german_cache
                        cache[VERIFIED_IDENTICAL_KEY] = sorted(verified_unchanged)
                        atomic_cache_write({**cache, **final_cache})
                    if args.delay > 0:
                        time.sleep(args.delay)
            cache[GERMAN_STAGE_KEY] = german_cache
            cache[VERIFIED_IDENTICAL_KEY] = sorted(verified_unchanged)
            atomic_cache_write({**cache, **final_cache})

        alas_pending = [
            name for name in order
            if name not in final_cache and isinstance(german_cache.get(name), str)
        ]
        unresolved_romansh = []
        if alas_pending:
            print(f"  German to Romansh: {len(alas_pending)} strings", flush=True)
            records_by_chunk: list[list[tuple[str, int, str, list[tuple[str, str]]]]] = []
            plain_names = [name for name in alas_pending if name in ALAS_PLAIN_KEYS]
            batch_names = [name for name in alas_pending if name not in ALAS_PLAIN_KEYS]
            for name in plain_names:
                records_by_chunk.append([
                    (name, indexes[name], str(german_cache[name]), markers_by_name[name])
                ])
            for names in chunk_names(batch_names, german_cache, max_items=12, max_chars=3600):
                records_by_chunk.append([
                    (name, indexes[name], str(german_cache[name]), markers_by_name[name])
                    for name in names
                ])
            with ThreadPoolExecutor(max_workers=max(1, args.alas_workers)) as pool:
                future_map = {}
                for records in records_by_chunk:
                    if len(records) == 1 and records[0][0] in ALAS_PLAIN_KEYS:
                        name = records[0][0]
                        future = pool.submit(
                            translate_alas_plain,
                            name,
                            records[0][2],
                            english[name],
                            records[0][3],
                            args.attempts,
                        )
                    else:
                        future = pool.submit(translate_alas_group, records, args.attempts)
                    future_map[future] = records
                completed = 0
                for future in as_completed(future_map):
                    records = future_map[future]
                    try:
                        translations, failed = future.result()
                        unresolved_romansh.extend(failed)
                        for name, translated in translations.items():
                            suffix = PLAIN_SUFFIXES_TO_TRIM.get(name)
                            if suffix and translated.casefold().endswith(suffix.casefold()):
                                translated = translated[:-len(suffix)].rstrip()
                            german = german_cache.get(name)
                            if translation_is_unchanged(
                                name, translated, english[name], str(german) if isinstance(german, str) else None,
                                indexes[name],
                            ):
                                unresolved_romansh.append(name)
                                print(
                                    f"  WARN Romansh unchanged source rejected ({name}): {translated!r}",
                                    flush=True,
                                )
                                continue
                            if placeholders_match(english[name], translated):
                                final_cache[name] = translated
                                if translated == english[name]:
                                    verified_unchanged.add(name)
                                else:
                                    verified_unchanged.discard(name)
                            else:
                                unresolved_romansh.append(name)
                        completed += len(records)
                    except Exception as error:
                        unresolved_romansh.extend(name for name, *_rest in records)
                        print(f"  WARN Romansh batch unresolved ({len(records)}): {error}", flush=True)
                    if completed and completed % 36 == 0:
                        cache[GERMAN_STAGE_KEY] = german_cache
                        cache[VERIFIED_IDENTICAL_KEY] = sorted(verified_unchanged)
                        atomic_cache_write({**cache, **final_cache})
                    if args.delay > 0:
                        time.sleep(args.delay)

        cache[GERMAN_STAGE_KEY] = german_cache
        cache[VERIFIED_IDENTICAL_KEY] = sorted(verified_unchanged)
        atomic_cache_write({**cache, **final_cache})
        print(
            f"  Cached Romansh {len(final_cache)}/{len(english)}; "
            f"German pending {len(set(unresolved_german))}; Romansh pending {len(set(unresolved_romansh))}",
            flush=True,
        )
        if len(final_cache) == len(english):
            break
        if pass_number < args.passes:
            time.sleep(min(10, 2 * pass_number))

    missing = [name for name in order if name not in final_cache]
    if missing:
        print(f"UNRESOLVED {len(missing)}/{len(english)} strings; output XML was not written.", flush=True)
        for name in missing[:80]:
            print(f"  {name}: {english[name]!r}", flush=True)
        cache[GERMAN_STAGE_KEY] = german_cache
        cache[VERIFIED_IDENTICAL_KEY] = sorted(verified_unchanged)
        atomic_cache_write({**cache, **final_cache})
        return 2

    final_pairs = {name: final_cache[name] for name in order}
    invalid_placeholders = [name for name in order if not placeholders_match(english[name], final_pairs[name])]
    if invalid_placeholders:
        print(f"UNRESOLVED placeholder validation: {invalid_placeholders[:80]}", flush=True)
        return 3

    unchanged = [
        name for name in order
        if translation_is_unchanged(
            name,
            final_pairs[name],
            english[name],
            str(german_cache[name]) if isinstance(german_cache.get(name), str) else None,
            indexes[name],
        )
    ]
    if unchanged:
        print(f"UNRESOLVED unchanged English/German results: {len(unchanged)}", flush=True)
        for name in unchanged[:80]:
            print(
                f"  {name}: English={english[name]!r}; Romansh={final_pairs[name]!r}; "
                f"German={german_cache.get(name)!r}",
                flush=True,
            )
        return 4

    cache[GERMAN_STAGE_KEY] = german_cache
    cache[VERIFIED_IDENTICAL_KEY] = sorted(verified_unchanged)
    atomic_cache_write({**cache, **final_pairs})
    if args.cache_only:
        print(f"CACHE COMPLETE: {len(final_pairs)} Romansh strings cached; locale XML was not written.", flush=True)
        return 0

    write_locale(final_pairs, order)
    print(f"COMPLETE: {OUTPUT} has {len(final_pairs)} strings, all Android placeholders preserved.", flush=True)
    return 0


def _retry_google_batch(texts: list[str], attempts: int) -> list[str]:
    last_error: Exception | None = None
    for attempt in range(attempts):
        try:
            return google_to_german(texts)
        except Exception as error:
            last_error = error
            if attempt + 1 < attempts:
                wait = min(2 ** attempt, 15)
                print(f"    Google batch retry ({len(texts)} strings): {error}; sleep {wait}s", flush=True)
                time.sleep(wait)
    raise RuntimeError(f"Google to German failed: {last_error}")


if __name__ == "__main__":
    raise SystemExit(main())
