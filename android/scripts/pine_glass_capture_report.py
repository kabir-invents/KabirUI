"""Package emulator captures with a contact sheet and a capture inventory."""
import argparse
import base64
import hashlib
from pathlib import Path
import textwrap

from PIL import Image, ImageDraw, ImageFont, ImageStat


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("directory", type=Path)
    parser.add_argument("--emit-review-thumbnails", action="store_true")
    args = parser.parse_args()
    core_captures = list(args.directory.glob("redesign-qa-*.png"))
    appearance_captures = list(args.directory.glob("completion-*.png"))
    captures = sorted(core_captures) + sorted(appearance_captures)
    digests = {}
    rows = ["# Emulator capture inventory", "", "| Capture | Dimensions | Automated flags |", "|---|---|---|"]
    thumb_width, thumb_height = 280, 625
    label_height = 48
    font = ImageFont.truetype("DejaVuSans.ttf", 13)
    sheet_path = args.directory / "contact-sheets"
    sheet_path.mkdir(exist_ok=True)

    for offset in range(0, len(captures), 8):
        batch = captures[offset:offset + 8]
        sheet = Image.new("RGB", (4 * thumb_width, 2 * (thumb_height + label_height)), "#151917")
        labels = ImageDraw.Draw(sheet)
        for i, path in enumerate(batch):
            name = path.stem.removeprefix("redesign-qa-")
            with Image.open(path) as capture:
                frame = capture.convert("RGB")
            dimensions = f"{frame.width} × {frame.height}"
            digest = hashlib.sha256(frame.tobytes()).hexdigest()
            flags = []
            if digest in digests:
                flags.append(f"Pixel-identical to {digests[digest]}")
            digests[digest] = name
            if max(ImageStat.Stat(frame).stddev) < 3:
                flags.append("Possible blank frame")
            rows.append(f"| {name} | {dimensions} | {', '.join(flags) or '—'} |")
            print(f"PINE_PAGE {name} {dimensions} {'; '.join(flags)}", flush=True)
            frame.thumbnail((thumb_width - 12, thumb_height))
            x = (i % 4) * thumb_width
            y = (i // 4) * (thumb_height + label_height)
            sheet.paste(frame, (x + (thumb_width - frame.width) // 2, y))
            labels.multiline_text((x + 8, y + thumb_height + 5), "\n".join(textwrap.wrap(name, 35)), font=font, fill="white")
        sheet_name = f"pages-{offset // 8 + 1:02d}.jpg"
        destination = sheet_path / sheet_name
        sheet.save(destination, quality=82, optimize=True)
        if args.emit_review_thumbnails:
            # The Actions API job log is a fallback when the artifact CDN is unreachable.
            encoded = base64.b64encode(destination.read_bytes()).decode("ascii")
            print(f"::group::Review thumbnail {sheet_name}")
            for index, start in enumerate(range(0, len(encoded), 4000)):
                print(f"PINE_REVIEW {sheet_name} {index} {encoded[start:start + 4000]}")
            print("::endgroup::")
    # Keep the real Home photo reviewable at device resolution through the same
    # log fallback as the contact sheets when the Actions artifact CDN is unavailable.
    home = args.directory / "redesign-qa-widgets-home-clock-reference.png"
    home_test = args.directory / "qaCaptureWidgetsOnHome.txt"
    if args.emit_review_thumbnails and home.is_file() and home_test.is_file() and "OK (1 test)" in home_test.read_text():
        from io import BytesIO
        photo = BytesIO()
        with Image.open(home) as capture:
            capture.convert("RGB").save(photo, format="WEBP", quality=92, method=6)
        data = photo.getvalue()
        print(f"HOME_PHOTO_SHA256 {hashlib.sha256(data).hexdigest()}")
        encoded = base64.b64encode(data).decode("ascii")
        print("::group::Verified Home photo")
        for start in range(0, len(encoded), 4000):
            print(f"HOME_PHOTO {start} {encoded[start:start + 4000]}")
        print("::endgroup::")
    rows.extend(["", f"Total captures: {len(captures)}.", "", "Automated flags cover pixel-identical and near-uniform frames. Loading, clipping, and legibility require visual inspection."])
    (args.directory / "capture-inventory.md").write_text("\n".join(rows) + "\n")
    if len(core_captures) < 64:
        raise SystemExit(f"Expected at least 64 captures from the existing inventory, found {len(core_captures)}")


if __name__ == "__main__":
    main()
