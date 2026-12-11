"""Exercise two ordinary, same-key APKs offline on the disposable Actions emulator."""
import json
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path
from zipfile import ZipFile

from emu_smoke_test import ADB, ACTIVITY, PKG, adb, dump_ui, find_node, launch, tap_xy

old, new, output = map(Path, sys.argv[1:])
output.mkdir(parents=True, exist_ok=True)


def capture(name):
    with (output / (name + ".png")).open("wb") as target:
        subprocess.run([ADB, "exec-out", "screencap", "-p"], stdout=target, check=True)


def locate_any(labels, scroll=False, return_center=False):
    for attempt in range(5):
        xml = dump_ui()
        for label in labels:
            hit = find_node(xml, text=label, partial=False) or find_node(xml, desc=label, partial=False)
            if hit:
                return hit[:2] if return_center else label
        if scroll and attempt >= 1:
            adb("shell", "input", "swipe", "530", "1640", "530", "920", "300")
    raise AssertionError(f"Missing {labels!r}: {re.findall('text="([^"]+)"', xml)}")


def locate(label, scroll=False):
    return locate_any((label,), scroll, return_center=True)


def tap(label, scroll=False):
    print(f"Tap {label}", flush=True)
    tap_xy(*locate(label, scroll))
    time.sleep(.6)


def wait_for_ime():
    for _ in range(15):
        if "mInputShown=true" in adb("shell", "dumpsys", "input_method"):
            time.sleep(.6)
            return
        time.sleep(.3)
    raise AssertionError("Search did not open the IME")


def return_home():
    adb("shell", "input", "keyevent", "KEYCODE_HOME")
    _, y = locate("Search")
    assert y > 1750, f"Home search pill did not return: y={y}"


def edit_home():
    return_home()
    adb("shell", "input", "swipe", "541", "1790", "541", "1790", "900")


def workspace():
    xml = ET.fromstring(adb("shell", "run-as", PKG, "cat", "shared_prefs/launcher.xml"))
    prefs = {node.get("name"): node.text or node.get("value") for node in xml}
    return {key: prefs[key] for key in ("workspace_v2", "dock_v2", "wallpaper_style")}


def wallpaper_id():
    state = adb("shell", "dumpsys", "wallpaper")
    section = state.partition('System wallpaper state:')[2].partition('Lock wallpaper state:')[0]
    ids = re.findall(r'User 0: id=(\d+):', section)
    assert ids, state[:1200]
    return ids[0]


def setup(label):
    print(f"Setup through MainActivity: {label}", flush=True)
    launch()
    locate("Continue")
    capture(label + "-setup")
    if label == "baseline":
        for action in ("Continue", "Next", "Continue", "I agree to the Privacy Policy",
                       "I agree to the Terms of Use", "Agree and continue", "Continue",
                       "Continue", "Start setup", "Choose myself"):
            tap(action, scroll=action.startswith("I agree") or action == "Agree and continue")
        for app in ("Calendar", "Camera", "Chrome", "Clock", "Contacts"):
            hit = find_node(dump_ui(), text=app, partial=False)
            if hit:
                tap_xy(*hit[:2])
                break
        else:
            raise AssertionError("No visible app in setup")
        tap("Arrange apps")
        tap("Use this layout", scroll=True)
        for screen in ("Clock widget", "Battery widget"):
            locate(screen)
            tap("Next")
        locate("Weather widget")
        tap("Next")
        # The installed APK goes through all six clock and all five icon pages. Check
        # each title so a missed tap cannot move the rest of the test out of sync.
        for screen in ("Time format", "Clock details", "Weather", "Text color", "Clock layout"):
            locate(screen)
            tap("Next")
        locate("Clock typeface")
        tap("Continue")
        for screen in ("Weather city", "Other widgets", "Icon shape", "Icon size", "App labels", "Icon pack"):
            locate(screen)
            tap("Next")
        locate("Notification badges")
        tap("Continue")
        locate("Wallpaper Market")
        tap("Continue")
        locate("Make changes")
        tap("Apply")
        # New installs prompt to become Home before showing the summary.
        first = locate_any(("Do later", "All set"))
        if first == "Do later":
            tap("Do later")
            locate("All set")
        tap("Continue")
    else:
        tap("Continue")
        tap("Next")
        for action in ("I agree to the Privacy Policy", "I agree to the Terms of Use", "Agree and continue"):
            tap(action, scroll=True)
        locate("Home screen preview")
        capture(label + "-preview")
        if label == "custom":
            tap("Choose apps")
            locate("Pick your apps")
            tap("Done")
            locate("Home screen preview")
        tap("Finish setup")
        gate = locate_any(("Do later", "Search"))
        if gate == "Do later":
            tap("Do later")
        screen = dump_ui()
        assert not find_node(screen, text="All set", partial=False), "Quick setup must not add a second completion page"
        assert any(i["kind"] == "app" for i in json.loads(workspace()["workspace_v2"]))
    adb("shell", "cmd", "package", "set-home-activity", ACTIVITY)
    adb("shell", "input", "keyevent", "KEYCODE_HOME")
    center = locate("Search")
    (output / (label + "-pill.json")).write_text(json.dumps(center))
    capture(label + "-home")


try:
    adb("shell", "wm", "size", "1080x2340")
    adb("shell", "wm", "density", "440")
    adb("shell", "cmd", "connectivity", "airplane-mode", "enable")
    adb("shell", "svc", "wifi", "disable")
    adb("shell", "svc", "data", "disable")
    with ZipFile(new) as package:
        asset = "assets/wallpapers/aurora.webp"
        assert package.read(asset) == Path("android/app/src/main/assets-app/wallpapers/aurora.webp").read_bytes()
    adb("install", str(old))
    original_wallpaper = wallpaper_id()
    setup("baseline")
    before = workspace()
    assert not any(i["kind"] == "weather" for i in json.loads(before["workspace_v2"]))
    assert wallpaper_id() == original_wallpaper
    adb("install", "-r", str(new))
    launch()
    locate("Search")
    assert workspace() == before and wallpaper_id() == original_wallpaper
    capture("upgrade-home")
    adb("uninstall", PKG)
    adb("install", str(new))
    setup("fresh")
    assert wallpaper_id() == original_wallpaper
    assert any(i["kind"] == "weather" for i in json.loads(workspace()["workspace_v2"]))
    adb("shell", "dumpsys", "battery", "unplug")
    adb("shell", "cmd", "power", "set-mode", "1")
    time.sleep(1)
    locate("Search")
    capture("fresh-home-power-save")
    adb("shell", "cmd", "power", "set-mode", "0")
    adb("shell", "dumpsys", "battery", "reset")
    tap("Choose a city in widget settings")
    locate("City and temperature unit")
    capture("fresh-weather-settings")
    adb("shell", "input", "keyevent", "4")
    tap("Search")
    wait_for_ime()
    capture("fresh-search-ime")
    tap("Show more")
    locate("Show less")
    for _ in range(15):
        if "mInputShown=true" not in adb("shell", "dumpsys", "input_method"):
            break
        time.sleep(.3)
    else:
        raise AssertionError("Expanded app list left the keyboard open")
    _, field_y = locate("Search")
    assert field_y > 1750, f"Search field is not anchored near the bottom: {field_y}"
    capture("fresh-search-more")
    tap("Show less")
    locate("Show more")
    tap("Search")
    wait_for_ime()
    adb("shell", "input", "text", "cal")
    locate("Calendar")
    capture("fresh-search-results")
    # Wait for Home to be visible before swiping; a swipe while the keyboard
    # or search-dismiss gesture still owns the touch would hit the wrong UI.
    return_home()
    adb("shell", "input", "swipe", "540", "1640", "540", "680", "350")
    _, drawer_search_y = locate("Search apps")
    assert drawer_search_y < 600, f"App Library search is not at the top: {drawer_search_y}"
    suggestions_x, suggestions_y = locate("Suggestions")
    recent_x, recent_y = locate("Recently added")
    assert suggestions_x < recent_x and abs(suggestions_y - recent_y) < 160, "App Library first row is not two columns"
    capture("fresh-drawer")
    tap("Suggestions")
    locate("Back")
    capture("fresh-drawer-folder")
    tap("Back")
    locate("App drawer actions")
    tap("Search apps")
    wait_for_ime()
    adb("shell", "input", "text", "cal")
    locate("Calendar")
    capture("fresh-drawer-ime")
    edit_home()
    tap("Widgets")
    locate("Built-in")
    capture("fresh-widget-store")
    tap("Search apps and widgets")
    wait_for_ime()
    adb("shell", "input", "text", "battery")
    time.sleep(.6)
    capture("fresh-widget-store-ime")
    edit_home()
    tap("Settings")
    locate("Home screen")
    capture("fresh-settings")
    adb("shell", "pm", "clear", PKG)
    setup("custom")
    assert any(i["kind"] == "weather" for i in json.loads(workspace()["workspace_v2"]))
    print("PASS short offline setup, optional app selection, package asset, in-place upgrade, system wallpaper, Weather tap, keyboard and drawer")
except Exception:
    capture("failure")
    raise
finally:
    adb("shell", "cmd", "connectivity", "airplane-mode", "disable")
    adb("shell", "svc", "wifi", "enable")
    adb("shell", "svc", "data", "enable")
