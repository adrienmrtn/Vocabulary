"""
App Store creative assets for the product page: the header (21:9, 3840 x 1646)
and the search results picture (3:2, 3840 x 2560).

Writes marketing/creative/out/<code>/<name>.html, drawn at half size (CSS
pixels); render.js saves them as PNG at twice that, the size App Store
Connect wants. Apple's art safe areas (key artwork only inside them):
  header          1646 x 661 at x 1097, y 493
  search results  2168 x 1030 at x 836, y 765
Everything outside is atmosphere: it may be cropped on some devices.

Also the Google Play feature graphic (1024 x 500, drawn at full size), in no
language: render.js saves it, and it is kept as
marketing/screenshots/featureGraphic.png, which play.py sends to Google Play.

    python3 marketing/creative/build.py          every language
    python3 marketing/creative/build.py fr ja    these languages
"""
import html
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / "screenshots"))
import build as shots  # noqa: E402  the screenshots' data, screens and fonts

OUT = HERE / "out"
TEAL, DEEP, MINT, PINK, INK = shots.TEAL, shots.DEEP, shots.MINT, shots.PINK, shots.INK
SERIF, SANS, HAND = shots.SERIF, shots.SANS, shots.HAND
ICON = (shots.ASSETS / "AppIcon.appiconset" / "AppIcon.png").as_uri()

# The canvases in CSS pixels (half the PNG), and their safe areas.
SIZES = {"header": (1920, 823), "search": (1920, 1280), "feature": (1024, 500)}
SAFE = {"header": (548.5, 246.5, 823, 330.5), "search": (418, 382.5, 1084, 515)}

# One word from each of a dozen languages: the sky behind the mascot.
SKY = ["éphémère", "serendipity", "efímero", "vemod", "儚い", "Fernweh", "saudade", "weemoed",
       "lucid", "effimero", "ponder", "ubuesque", "candid", "mímico", "zeal", "sisu", "hygge",
       "pérenne", "laconic", "Sehnsucht", "εφήμερος", "abscons", "vivid", "desassossego"]


def art(key, h, x, y, flip=False):
    w = round(h * shots.ART[key])
    flip_css = " transform: scaleX(-1);" if flip else ""
    return (f'<img src="{(shots.HERE / "art" / (key + ".png")).as_uri()}" alt="" style="position: absolute; '
            f'left: {x - w / 2:.1f}px; top: {y - h:.1f}px; width: {w}px; height: {h}px;{flip_css}">')


def shadow(cx, y, w, color):
    return (f'<div style="position: absolute; left: {cx - w / 2:.1f}px; top: {y - 10:.1f}px; width: {w}px; '
            f'height: 20px; border-radius: 50%; background: {color}; filter: blur(8px)"></div>')


def sky(width, height, color, seed=0, size=(30, 64)):
    """Handwritten words scattered over the whole canvas, in rows that never repeat a word side by side."""
    out, i = [], seed
    rows = max(4, round(height / 105))
    for r in range(rows):
        y = (r + 0.35) * height / rows
        x = -40 + (r % 2) * 90
        while x < width:
            word = SKY[i % len(SKY)]
            s = size[0] + (i * 37 % (size[1] - size[0]))
            rot = (i * 53 % 15) - 7
            out.append(f'<span style="position: absolute; left: {x}px; top: {y - s / 2:.0f}px; transform: rotate({rot}deg); '
                       f'font-family: {HAND}; font-size: {s}px; white-space: nowrap; color: {color}">{html.escape(word)}</span>')
            x += shots.width(word) * s * 0.52 + 70 + (i * 29 % 80)
            i += 7
    return "\n".join(out)


def chip(word, x, y, rot, size=26, fg=DEEP, bg="#FFFFFF"):
    return (f'<span style="position: absolute; left: {x}px; top: {y}px; transform: translate(-50%, -50%) rotate({rot}deg); '
            f'padding: {size * 0.42:.0f}px {size * 0.8:.0f}px; border-radius: 999px; background: {bg}; font-family: {SERIF}; '
            f'font-weight: 600; font-size: {size}px; white-space: nowrap; color: {fg}; '
            f'box-shadow: 0 8px 20px rgba(1, 60, 62, 0.28)">{html.escape(word)}</span>')


def phone(inner, x, y, h, rot=0, ring="#10302F"):
    """A phone with one of the screenshots' screens, h pixels tall, its top-left at x, y."""
    w = h * 1170 / 2532 + 2 * h * 0.021
    border = h * 0.021
    scale = (h - 2 * border) / 844
    return (f'<div dir="ltr" style="position: absolute; left: {x:.1f}px; top: {y:.1f}px; width: {w:.1f}px; height: {h}px; '
            f'box-sizing: border-box; border: {border:.1f}px solid {ring}; border-radius: {h * 0.105:.1f}px; overflow: hidden; '
            f'background: #FFFFFF; transform: rotate({rot}deg); box-shadow: 0 {h * 0.04:.0f}px {h * 0.08:.0f}px rgba(1, 60, 62, 0.28)">'
            f'<div style="width: 390px; height: 844px; transform: scale({scale:.5f}); transform-origin: 0 0">{inner}</div></div>')


def headline(t, color, accent, hand_color, size, align="start"):
    first, second = t["word"].split("|")
    e = html.escape
    return (f'<h1 style="margin: 0; font-family: {SERIF}; font-weight: 800; font-size: {size}px; line-height: 1.08; '
            f'letter-spacing: -0.5px; color: {color}; text-align: {align}"><span class="fit">{e(first)}</span>'
            f'<span class="fit" style="color: {accent}">{e(second)}</span></h1>'
            f'<p class="fit2" style="margin: {size * 0.3:.0f}px 0 0; font-family: {HAND}; font-size: {size * 0.62:.0f}px; '
            f'line-height: 1.1; color: {hand_color}; text-align: {align}">{e(t["tagline"])}</p>')


def assets(lang, v):
    t, rtl = lang.texts, lang.code in shots.RTL
    if lang.code == "fr":
        t = {k: shots.nobreak(x) for k, x in t.items()}
    pages = {}

    # Header A: Bovary in a sky of words from every language, on teal. No sentence, nothing to translate.
    W, H = SIZES["header"]
    sx, sy, sw, sh = SAFE["header"]
    cx, ground = W / 2, sy + sh - 6
    pages["header_a"] = f"""<div style="position: absolute; inset: 0; background: radial-gradient(ellipse at 50% 55%, #2DB3A4 0%, {TEAL} 45%, {DEEP} 100%)"></div>
{sky(W, H, "rgba(255, 255, 255, 0.13)")}
{shadow(cx, ground, 190, "rgba(0, 45, 47, 0.45)")}
{art("hero", 300, cx, ground)}
{chip("serendipity", cx - 265, sy + 70, -6)}
{chip("éphémère", cx + 262, sy + 52, 5)}
{chip("efímero", cx - 300, sy + 215, 4)}
{chip("儚い", cx + 285, sy + 200, -5)}
{chip("Fernweh", cx - 165, sy + 300, -3, 22, "#FFFFFF", PINK)}
{chip("saudade", cx + 175, sy + 296, 4, 22, "#FFFFFF", "#7761F4")}"""

    # Header B: the app itself, three phones fanned out on mint, Bovary thinking beside them.
    ph = 300
    pages["header_b"] = f"""<div style="position: absolute; inset: 0; background: {MINT}"></div>
{sky(W, H, "rgba(32, 157, 144, 0.16)", seed=3)}
<div style="position: absolute; left: 0; right: 0; bottom: 0; height: {H - ground + 6:.0f}px; background: rgba(32, 157, 144, 0.10)"></div>
{phone(shots.screen("expression", v), cx - 250, sy + 30, ph, -7)}
{phone(shots.screen("game", v), cx + 110, sy + 30, ph, 7)}
{phone(shots.screen("quiz", v), cx - 70, sy + 10, ph + 20, 0)}
{shadow(cx - 330, ground, 120, "rgba(1, 85, 89, 0.25)")}
{art("think", 230, cx - 335, ground)}
{shadow(cx + 345, ground, 110, "rgba(1, 85, 89, 0.25)")}
{art("point", 200, cx + 350, ground, flip=True)}"""

    # Search A: the brand board laid wide. Headline on the left, Bovary and the quiz on the right.
    W, H = SIZES["search"]
    sx, sy, sw, sh = SAFE["search"]
    ground = sy + sh - 8
    pages["search_a"] = f"""<div style="position: absolute; inset: 0; background: radial-gradient(ellipse at 62% 50%, #2DB3A4 0%, {TEAL} 50%, {DEEP} 100%)"></div>
{sky(W, H, "rgba(255, 255, 255, 0.12)", seed=5)}
<div dir="{"rtl" if rtl else "ltr"}" style="position: absolute; left: {sx + 26}px; top: {sy + 40}px; width: 500px">
<div style="display: flex; align-items: center; gap: 18px; margin-bottom: 34px">
<img src="{ICON}" alt="" style="width: 92px; height: 92px; border-radius: 22px; box-shadow: 0 10px 24px rgba(1, 50, 52, 0.35)">
<span style="font-family: 'Roboto Slab', serif; font-weight: 700; font-size: 42px; color: #FFFFFF" dir="ltr">Bovary</span>
</div>
{headline(t, "#FFFFFF", "#FFFFFF", MINT, 66)}
</div>
{phone(shots.screen("quiz", v), sx + 600, sy + 18, 478, 4, DEEP)}
{shadow(sx + 930, ground, 160, "rgba(0, 45, 47, 0.45)")}
{art("hero", 300, sx + 935, ground)}
{chip(v["chips"][0], sx + 925, sy + 62, 6)}
{chip(v["chips"][1], sx + 960, sy + 150, -5)}"""

    # Search B: white, the headline over three screens of the app, Bovary pointing at them.
    ph = 400
    pages["search_b"] = f"""<div style="position: absolute; inset: 0; background: #FFFFFF"></div>
{sky(W, H, "rgba(32, 157, 144, 0.10)", seed=11)}
<div style="position: absolute; left: {sx + 26}px; top: {sy + 50}px; width: 400px">
{headline(t, DEEP, TEAL, PINK, 54)}
<div style="display: flex; align-items: center; gap: 14px; margin-top: 40px">
<img src="{ICON}" alt="" style="width: 64px; height: 64px; border-radius: 15px; box-shadow: 0 8px 18px rgba(1, 85, 89, 0.22)">
<span style="font-family: 'Roboto Slab', serif; font-weight: 700; font-size: 32px; color: {DEEP}" dir="ltr">Bovary</span>
</div>
</div>
{phone(shots.screen("expression", v), sx + 470, sy + 72, ph, -5)}
{phone(shots.screen("quiz", v), sx + 662, sy + 38, ph + 30, 0)}
{phone(shots.screen("topics", v), sx + 860, sy + 72, ph, 5)}"""
    # Google Play feature graphic: the icon and the name on teal, Bovary among words of every language.
    W, H = SIZES["feature"]
    cx, ground = 760, H - 34
    pages["feature_a"] = f"""<div style="position: absolute; inset: 0; background: radial-gradient(ellipse at 70% 55%, #2DB3A4 0%, {TEAL} 48%, {DEEP} 100%)"></div>
{sky(W, H, "rgba(255, 255, 255, 0.12)", seed=2, size=(22, 40))}
<div dir="ltr" style="position: absolute; left: 86px; top: 0; bottom: 0; display: flex; align-items: center; gap: 26px">
<img src="{ICON}" alt="" style="width: 148px; height: 148px; border-radius: 34px; box-shadow: 0 14px 30px rgba(1, 50, 52, 0.38)">
<span style="font-family: 'Roboto Slab', serif; font-weight: 700; font-size: 82px; color: #FFFFFF">Bovary</span>
</div>
{shadow(cx, ground, 150, "rgba(0, 45, 47, 0.45)")}
{art("hero", 330, cx, ground)}
{chip("serendipity", cx - 160, 92, -6, 22)}
{chip("éphémère", cx + 150, 70, 5, 22)}
{chip("儚い", cx + 172, 250, -5, 22)}
{chip("saudade", cx - 168, 382, 4, 20, "#FFFFFF", PINK)}
{chip("Fernweh", cx + 176, 410, 3, 20, "#FFFFFF", "#7761F4")}"""
    return {k: (k.split("_")[0], body) for k, body in pages.items()}


def page(code, kind, body):
    W, H = SIZES[kind]
    return f"""<!doctype html>
<html lang="{code}" dir="ltr">
<head>
<meta charset="utf-8">
<link rel="stylesheet" href="{html.escape(shots.FONTS)}">
<style>
body {{ margin: 0 }}
.sl {{ font-family: {SERIF} }}
.hw {{ font-family: {HAND} }}
.fit {{ display: block; white-space: nowrap; overflow: hidden }}
</style>
</head>
<body>
<div id="shot" style="width: {W}px; height: {H}px; position: relative; overflow: hidden; font-family: {SANS}">
{body}
</div>
{shots.FIT}
</body>
</html>
"""


def main():
    for code in sys.argv[1:] or list(shots.LOCALES):
        lang = shots.Language(code)
        v = shots.collect(lang)
        folder = OUT / code
        folder.mkdir(parents=True, exist_ok=True)
        for name, (kind, body) in assets(lang, v).items():
            # The header has no words to translate: drawn once, in English, for every language.
            # The B proposals are kept in English only.
            if code != "en" and name != "search_a":
                continue
            (folder / f"{name}.html").write_text(page(code, kind, body))
        print(code, "->", folder)


if __name__ == "__main__":
    main()
