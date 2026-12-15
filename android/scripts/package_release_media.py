"""Package reviewed emulator PNGs and compose store cards from their real pixels."""

import argparse
from hashlib import sha256
from pathlib import Path
import shutil

from PIL import Image, ImageDraw, ImageFont, ImageOps, ImageStat

PHONE = (1080, 2340)
CAPTURES = [
    ("01-aurora-home", "Aurora Home", "home-01-default"),
    ("02-app-drawer", "App Drawer", "home-03-drawer"),
    ("03-quick-search", "Quick Search", "home-05-quick-search"),
    ("04-battery-widgets", "Battery widgets", "studios-widget-picker"),
    ("05-wallpaper-hub", "Wallpaper Hub", "studios-wallpaper-hub"),
    ("06-icon-customization", "Customize your icons", "glass-icons-apply-enabled"),
    ("07-settings", "Launcher Settings", "settings-root"),
]
EXCLUDED = {
    "home-02-largest-five-apps", "studios-home", "studios-motion", "wallpaper-hub",
    "wallpaper-market", "setup-22-tue-december-8",
    "glass-black-large-text", "glass-black-pressed", "glass-black-small-text",
    "glass-aurora-large-text", "glass-aurora-small-text",
}


def font(size, weight=500):
    face = ImageFont.truetype("android/app/src/main/res/font/geist_sans_variable.ttf", size)
    face.set_variation_by_axes([weight])
    return face


def rounded_paste(canvas, shot, x, y, width, radius):
    height = round(width * shot.height / shot.width)
    shot = shot.resize((width, height), Image.Resampling.LANCZOS)
    mask = Image.new("L", shot.size)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, width - 1, height - 1), radius, fill=255)
    canvas.paste(shot, (x, y), mask)
    ImageDraw.Draw(canvas).rounded_rectangle((x, y, x + width - 1, y + height - 1),
                                            radius, outline="#54726c", width=2)


def background(wallpaper, size, first, last):
    picture = ImageOps.fit(wallpaper, size, Image.Resampling.LANCZOS)
    width, height = size
    overlay = Image.new("RGB", size)
    draw = ImageDraw.Draw(overlay)
    for y in range(height):
        fraction = y / (height - 1)
        shade = tuple(round(a * (1 - fraction) + b * fraction) for a, b in zip(first, last))
        draw.line((0, y, width, y), fill=shade)
    return Image.blend(picture, overlay, .87)


def png(image, path):
    image.convert("RGB").save(path, optimize=True)
    with Image.open(path) as result:
        assert result.mode == "RGB" and result.size == image.size
    assert path.stat().st_size < 8_000_000


def make_contact_sheets(paths, target):
    chip_width, chip_height = 240, 560
    for start in range(0, len(paths), 12):
        items = paths[start:start + 12]
        rows = (len(items) + 3) // 4
        sheet = Image.new("RGB", (4 * chip_width, rows * chip_height), "#121a1e")
        draw = ImageDraw.Draw(sheet)
        for index, path in enumerate(items):
            x = (index % 4) * chip_width
            y = (index // 4) * chip_height
            with Image.open(path) as image:
                thumbnail = ImageOps.contain(image.convert("RGB"), (216, 510))
            sheet.paste(thumbnail, (x + (chip_width - thumbnail.width) // 2, y + 7))
            draw.text((x + 12, y + 525), path.stem, font=font(13), fill="#e5f3f1")
        sheet.save(target / f"contact-{start // 12 + 1:02d}.jpg", quality=91)


def select_raw(capture_dir, raw):
    excluded = []
    digests = set()
    items = []
    paths = sorted(capture_dir.glob("*.png"), key=lambda path: (not path.name.startswith("redesign-qa-"), path.name))
    for path in paths:
        name = path.stem.removeprefix("redesign-qa-")
        if name == path.stem and name not in {
            "completion-grouped-settings-results", "completion-changelog-battery-false",
            "completion-changelog-drawer-false", "completion-changelog-look-false",
        }:
            continue
        if name in EXCLUDED or name.startswith("setup-22-"):
            excluded.append((name, "repeat or capture-only state"))
            continue
        with Image.open(path) as source:
            image = source.convert("RGB")
            digest = sha256(image.tobytes()).hexdigest()
            if image.size != PHONE or digest in digests or max(ImageStat.Stat(image).stddev) < 3:
                excluded.append((name, "dimensions, duplicate pixels, or blank frame"))
                continue
            digests.add(digest)
        target = raw / f"{name}.png"
        shutil.copyfile(path, target)
        items.append(target)
    required = {source for _, _, source in CAPTURES} | {
        "home-04-drawer-search", "home-battery-classic", "phone-search-01-idle",
        "phone-search-03-matches", "phone-search-04-no-local-match",
        "intro-01-language", "intro-03-welcome", "intro-09-photo-search",
        "setup-01-choice", "setup-02-pick-apps", "setup-03-arrange", "setup-06-battery",
        "setup-07-weather", "setup-14-weather-city", "setup-15-other-widgets",
        "setup-20-notification-badges", "setup-21-search-wallpapers",
        "review-final-home", "setup-30-all-set", "setup-31-default-launcher",
        "studios-wallpaper-collection", "studios-wallpaper-detail", "settings-motion",
        "studios-motion-fine-tune", "settings-backup", "review-backup", "changelog",
    }
    missing = required - {path.stem for path in items}
    if missing:
        raise SystemExit(f"Missing release captures: {', '.join(sorted(missing))}")
    return items, excluded


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("capture_dir", type=Path)
    parser.add_argument("out", type=Path)
    parser.add_argument("sha")
    args = parser.parse_args()
    assert (args.capture_dir / "source-sha.txt").read_text().strip() == args.sha
    version = (args.capture_dir / "app-version.txt").read_text()
    assert "versionCode=26 " in version and "versionName=6.0.0" in version
    raw, play, preview = [args.out / name for name in ("raw", "play", "preview")]
    for directory in (raw, play, preview):
        directory.mkdir(parents=True)

    items, excluded = select_raw(args.capture_dir, raw)
    index = [f"# KabirUI 6.0.0 · code 26", "", f"Android API 35 emulator · {args.sha}", "",
             "Original 1080 × 2340 PNGs, captured with system status icons suppressed.", "",
             "| File | Dimensions |", "|---|---|"]
    index.extend(f"| {path.name} | 1080 × 2340 |" for path in items)
    index.extend(["", "## Omitted frames", ""])
    index.extend(f"- {name}: {reason}" for name, reason in excluded)
    index.extend(["", "The set covers the main guided setup path and launcher screens.",
                  "OEM dialogs, branch-only setup paths and feature-specific permission dialogs were outside this capture pass."])
    (raw / "INDEX.md").write_text("\n".join(index) + "\n")
    make_contact_sheets(items, raw)

    path = Path("android/app/src/main/assets-app/wallpapers/aurora.webp")
    with Image.open(path) as source:
        wallpaper = source.convert("RGB")
    cards = []
    for name, heading, source in CAPTURES:
        art = background(wallpaper, (1080, 1920), (17, 39, 48), (5, 14, 24))
        draw = ImageDraw.Draw(art)
        draw.text((540, 120), heading, font=font(83, 660), anchor="mm", fill="#f3fbf8")
        draw.rounded_rectangle((510, 188, 570, 193), 3, fill="#a8e0ca")
        with Image.open(raw / f"{source}.png") as shot:
            rounded_paste(art, shot.convert("RGB"), 166, 230, 748, 35)
        output = play / f"{name}.png"
        png(art, output)
        cards.append(output)

    graphic = background(wallpaper, (1024, 500), (17, 43, 56), (12, 23, 42))
    draw = ImageDraw.Draw(graphic)
    draw.text((75, 246), "KabirUI 6", font=font(94, 690), anchor="lm", fill="#f3fbf8")
    draw.rounded_rectangle((80, 306, 161, 310), 2, fill="#a8e0ca")
    with Image.open(raw / "home-01-default.png") as shot:
        rounded_paste(graphic, shot.convert("RGB"), 560, 31, 191, 17)
    with Image.open(raw / "studios-widget-picker.png") as shot:
        rounded_paste(graphic, shot.convert("RGB"), 773, 64, 179, 17)
    png(graphic, play / "feature-graphic.png")

    sheet = Image.new("RGB", (1260, 942), "#111a20")
    sheet.paste(ImageOps.contain(graphic, (1024, 500)), (118, 20))
    for i, path in enumerate(cards):
        with Image.open(path) as card:
            miniature = ImageOps.contain(card.convert("RGB"), (164, 330))
        sheet.paste(miniature, (18 + 178 * i, 555))
    sheet.save(preview / "KabirUI-6-store-preview.jpg", quality=92)
    with Image.open(preview / "KabirUI-6-store-preview.jpg") as check:
        assert check.size == (1260, 942)

    (play / "SOURCE.md").write_text(
        f"Emulator source SHA: {args.sha}\n\n"
        "KabirUI 6.0.0, version code 26. The frames are real Android emulator captures.\n\n"
        + "\n".join(f"- {name}.png ← {source}.png" for name, _, source in CAPTURES)
        + "\n- feature-graphic.png ← bundled Aurora, Aurora Home and Widget Picker.\n"
    )
    for path in sorted(play.glob("*.png")):
        with Image.open(path) as image:
            print(f"{path.name} {image.width}x{image.height} {image.mode} {path.stat().st_size} bytes")
    print(f"Curated captures: {len(items)}")


if __name__ == "__main__":
    main()
