"""
App Store creative assets in the app's picture-led look: the product page
header (21:9, 3840 x 1646) and the search results picture (3:2, 3840 x 2560).

Writes marketing/creative/out/<code>/header_a.html and search_a.html, drawn at
half size (CSS pixels); render.js saves them as PNG at twice that, and
fastlane/asc_creative.rb sends them. Apple's art safe areas (key artwork only
inside them; the rest may be cropped on some devices):
  header          1646 x 661 at x 1097, y 493
  search results  2168 x 1030 at x 836, y 765

The header has no sentence: one picture for every language. The search
results picture carries the first screenshot's headline and three screens of
the app in the language.

    python3 marketing/creative/store.py          every language
    python3 marketing/creative/store.py fr ja    these languages

build.py draws the older pictures and the Google Play feature graphic.
"""
import html
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / "screenshots"))
import store as shots  # noqa: E402  the screenshots' screens, colours and fonts

OUT = HERE / "out"
old = shots.old
INK, BLUE, SKY, SKY_LIGHT, CREAM, MIST, YELLOW = shots.INK, shots.BLUE, shots.SKY, shots.SKY_LIGHT, shots.CREAM, shots.MIST, shots.YELLOW
ICON = (shots.ASSETS / "AppIcon.appiconset" / "AppIcon.png").as_uri()

# The canvases in CSS pixels (half the PNG), and their safe areas.
SIZES = {"header": (1920, 823), "search": (1920, 1280)}
SAFE = {"header": (548.5, 246.5, 823, 330.5), "search": (418, 382.5, 1084, 515)}


def pill(word, x, y, rot, size=26, ground="#fff"):
    return (f'<span style="position: absolute; left: {x:.0f}px; top: {y:.0f}px; transform: translate(-50%, -50%) rotate({rot}deg); '
            f'padding: {size * 0.4:.0f}px {size * 0.8:.0f}px; border-radius: 999px; background: {ground}; color: {INK}; font-weight: 600; '
            f'font-size: {size}px; white-space: nowrap; box-shadow: 0 8px 18px rgba(0, 45, 120, .22)">{html.escape(word)}</span>')


def mascot(name, size, cx, ground):
    return (f'<img src="{old.asset(name)}" alt="" style="position: absolute; left: {cx - size / 2:.0f}px; top: {ground - size:.0f}px; '
            f'width: {size}px; height: {size}px; object-fit: contain">')


def sky(ground):
    """Small clouds high up and a bank of them along the bottom, all in the sky's own blue."""
    small = "".join(
        f'<i style="position: absolute; width: {w}px; height: {h}px; border-radius: {h / 2}px; background: {SKY_LIGHT}; left: {x}px; top: {y}px"></i>'
        for w, h, x, y in [(150, 52, 180, 120), (110, 40, 1560, 90), (130, 46, 1290, 210), (90, 34, 420, 300), (120, 42, 1720, 330)])
    bank = "".join(shots.circle(SKY_LIGHT, size, x, ground + dy) for size, x, dy in
                   [(420, -120, 60), (340, 230, 150), (380, 520, 190), (300, 860, 210), (360, 1100, 180), (340, 1400, 150), (420, 1650, 70)])
    return small + bank + f'<div style="position: absolute; left: 0; right: 0; top: {ground + 330}px; bottom: 0; background: {SKY_LIGHT}"></div>'


def assets(code):
    lang, v, lessons, words = shots.collect(code)
    tr, rtl = lang.tr, code in shots.RTL
    pages = {}

    # Header: Bovary in front of the sun, in a sky of words from many languages. Nothing to translate.
    W, H = SIZES["header"]
    sx, sy, sw, sh = SAFE["header"]
    cx, ground = W / 2, sy + sh - 4
    pages["header_a"] = ("header", f"""<div style="position: absolute; inset: 0; background: {SKY}"></div>
{sky(ground - 110)}
{shots.circle(YELLOW, 330, cx - 165, sy - 10)}
{mascot("mascot_cheer", 300, cx, ground)}
{pill("serendipity", cx - 265, sy + 70, -6)}
{pill("éphémère", cx + 262, sy + 52, 5)}
{pill("efímero", cx - 300, sy + 205, 4, 24, YELLOW)}
{pill("儚い", cx + 285, sy + 195, -5)}
{pill("Fernweh", cx - 170, sy + 292, -3, 22)}
{pill("saudade", cx + 178, sy + 288, 4, 22, YELLOW)}""")

    # Search results: the headline and the name on cream, three screens of the app beside them.
    W, H = SIZES["search"]
    sx, sy, sw, sh = SAFE["search"]
    first, second = lang.texts["s_word"].split("|")
    gap = "<br>"
    pages["search_a"] = ("search", f"""<div style="position: absolute; inset: 0; background: {CREAM}"></div>
{shots.circle(MIST, 700, 1250, -260)}{shots.circle(MIST, 520, -220, 900)}
<div dir="{"rtl" if rtl else "ltr"}" style="position: absolute; left: {sx + 26}px; top: {sy + 56}px; width: 420px; display: flex; flex-direction: column; gap: 34px">
<div data-fit="230" style="font-size: {36 if code == "ja" else 45}px; line-height: 1.06; font-weight: 700; letter-spacing: -0.02em">{html.escape(first)}{gap}<span style="color: {BLUE}">{html.escape(second)}</span></div>
<div dir="ltr" style="display: flex; align-items: center; gap: 16px; justify-content: {"flex-end" if rtl else "flex-start"}">
<img src="{ICON}" alt="" style="width: 68px; height: 68px; border-radius: 16px; box-shadow: 0 10px 24px rgba(0, 45, 120, .25)">
<span style="font-weight: 700; font-size: 34px">Bovary</span></div></div>
{shots.phone(shots.feed_screen(words[0], v, tr), sx + 478, sy + 70, 400, -5, rtl)}
{shots.phone(shots.quiz_screen(v, tr), sx + 880, sy + 70, 400, 5, rtl)}
{shots.phone(shots.lesson_screen(words[0], v, tr), sx + 672, sy + 36, 430, 0, rtl)}""")
    return pages


def main():
    for code in sys.argv[1:] or list(shots.LOCALES):
        folder = OUT / code
        folder.mkdir(parents=True, exist_ok=True)
        for old_page in folder.glob("*.html"):
            old_page.unlink()
        for name, (kind, body) in assets(code).items():
            width, height = SIZES[kind]
            (folder / f"{name}.html").write_text(shots.page(code, body, width, height))
        print(code, "-> header, search")


if __name__ == "__main__":
    main()
