"""Writes the store texts of every language from marketing/listing/<code>.json:

- App Store: fastlane/metadata/<locale>/ name, subtitle, keywords, promotional
  text, description, release notes, support and privacy pages;
- Google Play: fastlane/metadata/android/<locale>/ title, short description,
  full description and release notes (no widget there: the Android app has none).

    python3 marketing/listing_build.py

Nothing is sent: `fastlane ios upload_texts` and the Play listing workflow do.
"""
import json
from pathlib import Path

HERE = Path(__file__).resolve().parent
OUT = HERE.parent / "fastlane" / "metadata"
TERMS = "https://vikstudios.com/bovary/terms"
PRIVACY = "https://vikstudios.com/bovary"
SUPPORT = "https://vikstudios.com/bovary/support"
SITE = "https://bovary-app.com"

# The app's language -> (App Store locales, Google Play locale). The App Store
# has no page in Bulgarian, Estonian, Latvian or Lithuanian.
LOCALES = {
    "en": (["en-US", "en-GB", "en-AU", "en-CA"], "en-US"), "fr": (["fr-FR"], "fr-FR"), "es": (["es-ES"], "es-ES"),
    "es-419": (["es-MX"], "es-419"), "it": (["it"], "it-IT"), "de": (["de-DE"], "de-DE"),
    "pt-BR": (["pt-BR"], "pt-BR"), "pt-PT": (["pt-PT"], "pt-PT"), "nl": (["nl-NL"], "nl-NL"),
    "sv": (["sv"], "sv-SE"), "da": (["da"], "da-DK"), "nb": (["no"], "no-NO"), "fi": (["fi"], "fi-FI"),
    "et": ([], "et"), "lv": ([], "lv"), "lt": ([], "lt"), "pl": (["pl"], "pl-PL"), "cs": (["cs"], "cs-CZ"),
    "sk": (["sk"], "sk"), "sl": (["sl-SI"], "sl"), "hr": (["hr"], "hr"), "bg": ([], "bg"), "hu": (["hu"], "hu-HU"),
    "ro": (["ro"], "ro"), "el": (["el"], "el-GR"), "ru": (["ru"], "ru-RU"), "tr": (["tr"], "tr-TR"),
    "ar": (["ar-SA"], "ar"), "he": (["he"], "iw-IL"), "ja": (["ja"], "ja-JP"), "ko": (["ko"], "ko-KR"),
    "zh-Hans": (["zh-Hans"], "zh-CN"), "zh-Hant": (["zh-Hant"], "zh-TW"),
}


def description(t, ios, colon=":"):
    bullets = t["bullets"] + ([t["ios_extra"]] if ios else [])
    parts = [t["intro"], t["bullets_title"], "\n".join("• " + b for b in bullets), t["free"],
             t["ios_sub"] if ios else t["play_sub"], f"{t['terms']}{colon} {TERMS}\n{t['privacy']}{colon} {PRIVACY}"]
    return "\n\n".join(p.strip() for p in parts)


def notes(t, limit):
    """What's new, one line each, as many as fit."""
    lines = []
    for line in t["whats_new"]:
        if len("\n".join(lines + ["• " + line])) <= limit:
            lines.append("• " + line)
    return "\n".join(lines)


def write(folder, files):
    """files: name -> (text, longest the store accepts)."""
    folder.mkdir(parents=True, exist_ok=True)
    for name, (text, limit) in files.items():
        text = text.strip()
        assert text and len(text) <= limit, (folder.name, name, len(text), limit)
        (folder / f"{name}.txt").write_text(text + "\n", encoding="utf-8")


def main():
    for code, (apple, play) in LOCALES.items():
        t = json.loads((HERE / "listing" / f"{code}.json").read_text(encoding="utf-8"))
        colon = "\u00a0:" if code == "fr" else ":"
        android = description(t, False, colon)
        assert "App Store" not in android and "Apple" not in android and "widget" not in android.lower(), code
        assert "Google" not in description(t, True), code
        for locale in apple:
            write(OUT / locale, {
                "name": (t["name"], 30), "subtitle": (t["subtitle"], 30), "keywords": (t["keywords"], 100),
                "promotional_text": (t["promo"], 170), "description": (description(t, True, colon), 4000),
                "release_notes": (notes(t, 4000), 4000), "support_url": (SUPPORT, 255),
                "privacy_url": (PRIVACY, 255), "marketing_url": (SITE, 255),
            })
        write(OUT / "android" / play, {
            "title": (t["play_title"], 30), "short_description": (t["play_short"], 80),
            "full_description": (android, 4000),
        })
        write(OUT / "android" / play / "changelogs", {"default": (notes(t, 500), 500)})
    print(len(LOCALES), "languages:", sum(len(a) for a, _ in LOCALES.values()), "App Store pages,", len(LOCALES), "on Google Play")


if __name__ == "__main__":
    main()
