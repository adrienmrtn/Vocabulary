"""Turns the screenshots that render.js draws in fastlane/screenshots, from
`build.py --play`, into Google Play phone screenshots, in fastlane/metadata/android/<locale>/
images/phoneScreenshots, where fastlane's upload_to_play_store looks for them.

Google Play refuses an image more than twice as tall as it is wide. Each
1290 x 2796 frame is therefore widened to 1398 x 2796: the frame is left as it
is and both sides are filled with its own background colour.

The feature graphic, marketing/screenshots/featureGraphic.png (1024 x 500), is
copied to images/featureGraphic.png of every language, and the app icon
(Bovary/Assets.xcassets/AppIcon.appiconset/AppIcon.png, the launcher icon
too), at 512 x 512, to images/icon.png: the listing's icon."""
import pathlib
import shutil
import sys

from PIL import Image

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
from build import NOT_ON_ANDROID  # noqa: E402

ROOT = pathlib.Path(__file__).resolve().parents[2]
SOURCE = ROOT / "fastlane" / "screenshots"
TARGET = ROOT / "fastlane" / "metadata" / "android"
FEATURE = pathlib.Path(__file__).resolve().parent / "featureGraphic.png"
ICON = ROOT / "Bovary" / "Assets.xcassets" / "AppIcon.appiconset" / "AppIcon.png"

# App Store Connect locale -> Google Play locale (the folders of fastlane/metadata/android)
LOCALES = {
    "ar-SA": "ar", "cs": "cs-CZ", "da": "da-DK", "de-DE": "de-DE", "el": "el-GR",
    "en-US": "en-US", "es-ES": "es-ES", "fi": "fi-FI", "fr-FR": "fr-FR", "he": "iw-IL",
    "hr": "hr", "hu": "hu-HU", "it": "it-IT", "ja": "ja-JP", "nl-NL": "nl-NL",
    "no": "no-NO", "pl": "pl-PL", "pt-BR": "pt-BR", "pt-PT": "pt-PT", "ro": "ro",
    "ru": "ru-RU", "sk": "sk", "sl-SI": "sl", "sv": "sv-SE", "tr": "tr-TR",
    "es-MX": "es-419", "ko": "ko-KR", "zh-Hans": "zh-CN", "zh-Hant": "zh-TW", "bg": "bg", "et": "et", "lv": "lv", "lt": "lt",
}


def background(image):
    """The median colour of the two outer columns on each side, at the top, where no picture reaches the edge."""
    width, height = image.size
    edge = [image.getpixel((x, y)) for y in range(0, height // 20, 2) for x in (0, 1, width - 2, width - 1)]
    return tuple(sorted(pixel[k] for pixel in edge)[len(edge) // 2] for k in range(3))


icon = Image.open(ICON).convert("RGB").resize((512, 512), Image.LANCZOS)

missing = []
for store, play in LOCALES.items():
    # Only what the Android app has (no levels, widget or league); Google Play takes at most eight.
    shots = [s for s in sorted((SOURCE / store).glob("*.png"))
             if s.stem.split("_", 1)[-1] not in NOT_ON_ANDROID][:8]
    if not shots:
        missing.append(store)
        continue
    out = TARGET / play / "images" / "phoneScreenshots"
    shutil.rmtree(out, ignore_errors=True)
    out.mkdir(parents=True)
    shutil.copyfile(FEATURE, out.parent / "featureGraphic.png")
    icon.save(out.parent / "icon.png", optimize=True)
    for number, shot in enumerate(shots, 1):
        image = Image.open(shot).convert("RGB")
        width, height = image.size
        canvas_width = max(width, -(-height // 2))
        canvas = Image.new("RGB", (canvas_width, height), background(image))
        canvas.paste(image, ((canvas_width - width) // 2, 0))
        canvas.save(out / f"{number}_{play}.png", optimize=True)
    print(store, "->", play, len(shots))

if missing:
    raise SystemExit("No screenshots for " + ", ".join(missing))
