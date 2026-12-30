"""The App Store screenshots in the app's picture-led look: eight pages per
language, written to marketing/screenshots/out/<code>/ for render.js, which
saves them as PNG (430 x 932 at 3x: 1290 x 2796).

  1 word      the feed: the word of the day and its picture
  2 story     a wall of pictures, one word on each
  3 speeches  Martin Luther King, and two of the speeches the app teaches
  4 lesson    a lesson being read
  5 practice  the quick quiz
  6 duel      two players facing each other
  7 streak    the statistics
  8 widget    the word of the day on the Home Screen

Where the texts come from:
- the lessons shown are the language's own (Bovary/lessons_<code>.json), with
  their pictures: shipped ones from the asset catalogue, the others from the
  storage the app fetches them from;
- the interface texts, the quiz and the widget come from build.py, which
  reads the app's strings and words;
- the headlines are the s_ keys of texts.json.

    python3 marketing/screenshots/store.py          every language
    python3 marketing/screenshots/store.py fr ja    only these

    python3 marketing/screenshots/store.py --play   the Google Play set

The Google Play set (play.py widens it to what Google Play accepts) leaves out
what the Android app does not have: the widget page.
"""
import html
import json
import re
import shutil
import sys

import build as old

APP, ASSETS, OUT, RTL, LOCALES = old.APP, old.ASSETS, old.OUT, old.RTL, old.LOCALES
ART = old.HERE / "art"
PICTURES = "https://ybufanypeamzxnsqsvzf.supabase.co/storage/v1/object/public/lessons/"
W, H = 430, 932
INK, MUTED, BLUE, BLUE_DARK, SKY, SKY_LIGHT = "#2D2C2B", "#5C5753", "#3259AE", "#22408A", "#3A62B8", "#6F8FD6"
CREAM, MIST, MIST_LIGHT, YELLOW, PINK = "#F9F4F2", "#DEE7F8", "#EEF3FC", "#FFB000", "#FFD3E4"
FONTS = ("https://fonts.googleapis.com/css2?family=Figtree:wght@400;500;600;700"
         "&family=Noto+Sans:wght@400;500;600;700&family=Noto+Sans+Arabic:wght@400;600;700"
         "&family=Noto+Sans+Hebrew:wght@400;600;700&family=Noto+Sans+JP:wght@400;500;700"
         "&family=Noto+Sans+KR:wght@400;500;700&family=Noto+Sans+SC:wght@400;500;700"
         "&family=Noto+Sans+TC:wght@400;500;700&display=swap")
SANS = "Figtree, 'Noto Sans', 'Noto Sans Arabic', 'Noto Sans Hebrew', var(--cjk), system-ui, sans-serif"
QUOTE = "Georgia, 'Times New Roman', 'Noto Sans Arabic', 'Noto Sans Hebrew', var(--cjk), serif"
# Chinese, Japanese and Korean share characters: each language draws them its own way.
CJK = {"ko": "'Noto Sans KR'", "zh-Hans": "'Noto Sans SC'", "zh-Hant": "'Noto Sans TC'"}

CSS = f"""
body {{ margin: 0 }}
#shot, #shot * {{ box-sizing: border-box }}
#shot {{ font-family: {SANS}; color: {INK} }}
.scr {{ width: 390px; height: 844px; background: #fff; display: flex; flex-direction: column; padding-top: 54px; position: relative; overflow: hidden }}
.bar {{ height: 44px; margin: 8px 24px 0; display: flex; align-items: center; gap: 12px; flex: none }}
.track {{ flex: 1; height: 8px; border-radius: 4px; background: #EFE8E3; overflow: hidden }}
.track i {{ display: block; height: 8px; border-radius: 4px; background: {BLUE} }}
.body {{ flex: 1; min-height: 0; padding: 12px 24px 8px; display: flex; flex-direction: column; gap: 16px; overflow: hidden }}
.foot {{ flex: none; padding: 0 24px 34px }}
h1 {{ margin: 0; font-size: 30px; line-height: 1.15; font-weight: 600; letter-spacing: -0.01em }}
p {{ margin: 0 }}
.btn {{ height: 56px; border-radius: 28px; background: {BLUE}; box-shadow: 0 3px 0 {BLUE_DARK}; color: #fff; font-size: 16px; font-weight: 600; display: flex; align-items: center; justify-content: center; margin-bottom: 3px }}
.tag {{ display: inline-block; align-self: flex-start; font-size: 13px; font-weight: 600; color: {INK}; background: {YELLOW}; border-radius: 99px; padding: 4px 10px }}
.row {{ display: flex; align-items: center; gap: 14px; min-height: 60px; padding: 10px 16px 10px 18px; border-radius: 16px; background: {CREAM}; border: 2px solid transparent; font-size: 16px; font-weight: 600; line-height: 1.25 }}
.row.on {{ background: {MIST_LIGHT}; border-color: {BLUE} }}
.row span:first-child {{ flex: 1 }}
.ck {{ width: 26px; height: 26px; flex: none; border-radius: 13px; border: 2px solid #E4DAD4; background: #fff; display: flex; align-items: center; justify-content: center }}
.on .ck {{ background: {BLUE}; border-color: {BLUE} }}
.card {{ background: {CREAM}; border-radius: 20px; padding: 16px }}
.cap {{ font-size: 13px; font-weight: 600; letter-spacing: .08em; text-transform: uppercase; color: {MUTED} }}
.tabbar {{ flex: none; height: 92px; border-top: 1px solid #EFE9E5; display: flex; padding: 6px 8px 0; background: #fff }}
.tabbar div {{ flex: 1; height: 52px; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 4px; font-size: 11px; font-weight: 500; color: #6B6661; white-space: nowrap }}
.tabbar div.on {{ color: {INK} }}
.sky {{ flex: none; height: 196px; margin-top: -54px; background: {SKY}; position: relative; overflow: hidden; clip-path: path("M0 0H390V170Q190 122 0 180Z") }}
.sky i {{ position: absolute; border-radius: 50%; background: {PINK} }}
.sky h1 {{ position: absolute; inset-inline-start: 24px; top: 84px; color: #fff }}
.head {{ word-break: keep-all; overflow-wrap: break-word; position: absolute; left: 26px; right: 26px; top: 64px; z-index: 3; text-align: center; font-size: 43px; line-height: 1.05; font-weight: 700; letter-spacing: -0.02em }}
.head:lang(ja) {{ word-break: auto-phrase; line-break: strict }}
"""

# Shrinks a headline until it holds in its box, then says the page is ready.
FIT = """<script>
document.fonts.ready.then(() => {
  for (const el of document.querySelectorAll('[data-fit]')) {
    const limit = parseFloat(el.dataset.fit);
    let size = parseFloat(getComputedStyle(el).fontSize);
    while (el.getBoundingClientRect().height > limit && size > 20) { size -= 1; el.style.fontSize = size + 'px'; }
  }
  document.body.dataset.ready = '1';
});
</script>"""

# Lessons whose picture does not suit a store page (a child being bathed).
LEFT_OUT = {"ro": {"duios"}}

e = html.escape


def picture(name):
    """A lesson's picture: the shipped file when the app has it, else the one in the storage."""
    if (ASSETS / f"{name}.imageset").exists():
        return old.asset(name)
    return PICTURES + name + ".jpg"


def art(name):
    return (ART / name).as_uri()


def rich(text):
    """The lessons' marks: **strong**, ==highlighted==, *italic*."""
    text = e(text, quote=False)
    text = re.sub(r"\*\*(.+?)\*\*", r'<b style="font-weight: 700">\1</b>', text)
    text = re.sub(r"==(.+?)==", rf'<span style="background: {MIST}; border-radius: 4px; padding: 0 3px">\1</span>', text)
    return re.sub(r"\*(.+?)\*", r"<i>\1</i>", text)


def icon(path, color=INK, size=20, stroke=2.4):
    return (f'<svg aria-hidden="true" width="{size}" height="{size}" viewBox="0 0 24 24" fill="none" stroke="{color}" '
            f'stroke-width="{stroke}" stroke-linecap="round" stroke-linejoin="round">{path}</svg>')


TICK = '<path d="M5 12.5l4.5 4.5L19 7.5"></path>'
CROSS = '<path d="M6 6l12 12M18 6L6 18"></path>'
HEART = '<path d="M12 20s-7-4.5-7-10a4 4 0 0 1 7-2.5A4 4 0 0 1 19 10c0 5.5-7 10-7 10z"></path>'
SHARE = '<path d="M12 15V4M8 8l4-4 4 4M5 13v6h14v-6"></path>'
TABS = [("Words", '<path d="M4 11l8-7 8 7v9h-5v-6H9v6H4z"></path>'),
        ("Explore", '<rect x="4" y="4" width="7" height="7" rx="1.5"></rect><rect x="13" y="4" width="7" height="7" rx="1.5"></rect>'
                    '<rect x="4" y="13" width="7" height="7" rx="1.5"></rect><rect x="13" y="13" width="7" height="7" rx="1.5"></rect>'),
        ("Practice", '<path d="M2 9l10-5 10 5-10 5z"></path><path d="M6 11.5V16c2 2 10 2 12 0v-4.5"></path>'),
        ("Duels", '<path d="M7 4h10v5a5 5 0 0 1-10 0z"></path><path d="M7 6H4c0 3 1 5 3.5 5M17 6h3c0 3-1 5-3.5 5M12 14v5M8 20h8"></path>'),
        ("Profile", '<circle cx="12" cy="8" r="4"></circle><path d="M4 21c1-4 4-6 8-6s7 2 8 6"></path>')]


def tabbar(tr, selected):
    return '<div class="tabbar">' + "".join(
        f'<div class="{"on" if i == selected else ""}">{icon(path, INK if i == selected else "#6B6661", 22, 2.4 if i == selected else 2)}'
        f'{e(tr(key))}</div>' for i, (key, path) in enumerate(TABS)) + "</div>"


def progress(share):
    return (f'<div class="bar">{icon(CROSS, INK, 20, 2.6)}<div class="track"><i style="width: {round(share * 100)}%"></i></div></div>')


def circle(color, size, x, y):
    return (f'<i style="position: absolute; width: {size}px; height: {size}px; border-radius: 50%; background: {color}; '
            f'left: {x}px; top: {y}px"></i>')


ISLAND = '<i style="position: absolute; z-index: 20; left: 135px; top: 12px; width: 120px; height: 34px; border-radius: 17px; background: #000"></i>'
ANDROID_CAMERA = '<i style="position: absolute; z-index: 20; left: 183px; top: 14px; width: 24px; height: 24px; border-radius: 12px; background: #000"></i>'


def phone(inner, x=None, top=268, height=709, rot=0, rtl=False):
    """A phone showing a 390 x 844 screen, height pixels tall."""
    scale = height / 844
    if x is None:
        x = (W - 390 * scale) / 2
    return (f'<div dir="{"rtl" if rtl else "ltr"}" style="position: absolute; left: {x:.0f}px; top: {top:.0f}px; width: 390px; height: 844px; '
            f'transform: scale({scale:.4f}) rotate({rot}deg); transform-origin: 0 0; border-radius: 52px; overflow: hidden; background: #fff; '
            f'box-shadow: 0 0 0 11px {INK}, 0 40px 70px rgba(0, 0, 0, .28)">'
            f'{ANDROID_CAMERA if "--play" in sys.argv else ISLAND}{inner}</div>')


def slashed(said, code):
    return said if code == "zh-Hant" else f"/{said}/"


def headline(text, code, color=INK, accent=BLUE, limit=170):
    first, second = text.split("|")
    gap = "<br>" if code in ("ja", "zh-Hans", "zh-Hant") else " "  # no spaces to break at
    return (f'<div class="head" lang="{code}" dir="{"rtl" if code in RTL else "ltr"}" data-fit="{limit}" style="color: {color}">{e(first)}{gap}'
            f'<span style="color: {accent}">{e(second)}</span></div>')


def board(ground, inner):
    return f'<div style="position: absolute; inset: 0; overflow: hidden; background: {ground}">{inner}</div>'


def title_size(word, big=46):
    return max(26, min(big, round(big * 9.5 / max(old.width(word), 1))))


# The screens.

def feed_screen(lesson, v, tr):
    tag = old.upper(tr("Word of the day"), v["code"])
    said = f'<div style="font-size: 15px; color: {MUTED}; padding-top: 2px">{slashed(e(lesson["pronunciation"].strip("/ ")), v["code"])}</div>' \
        if lesson.get("pronunciation") else ""
    round_button = lambda path, y: (
        f'<span style="position: absolute; inset-inline-end: 16px; top: {y}px; width: 46px; height: 46px; border-radius: 23px; '
        f'background: #fff; box-shadow: 0 6px 14px rgba(0, 0, 0, .22); display: flex; align-items: center; justify-content: center">'
        f'{icon(path, INK, 20, 2.2)}</span>')
    return f"""<div class="scr" style="padding-top: 0">
<div style="position: relative; flex: none; height: 372px">
<img src="{picture(lesson["cover"])}" alt="" style="width: 390px; height: 372px; object-fit: cover; object-position: center 12%; clip-path: path('M0 0H390V346Q190 298 0 356Z')">
{round_button(HEART, 236)}{round_button(SHARE, 292)}</div>
<div class="body" style="padding-top: 0; gap: 8px">
<span class="tag" style="letter-spacing: .06em; font-size: 12px">{e(tag)}</span>
<div>
<h1 style="font-size: {title_size(lesson["title"])}px; line-height: 1.1">{e(lesson["title"])}</h1>{said}</div>
<p style="font-size: 16px; line-height: 1.45">{rich(lesson["hook"])}</p></div>
<div class="foot" style="padding-bottom: 14px"><div class="btn">{e(tr("Discover its story"))}</div></div>
{tabbar(tr, 0)}</div>"""


def lesson_screen(lesson, v, tr):
    steps = lesson["steps"]
    at = next(i for i, s in enumerate(steps) if s["type"] == "word")
    word = steps[at]
    texts = [s["text"] for s in steps[at + 1:] if s["type"] == "text"][:4]
    return f"""<div class="scr">{progress(.45)}
<div class="body" style="gap: 16px">
<img src="{picture(lesson["cover"])}" alt="" style="display: block; width: 100%; height: 150px; flex: none; object-fit: cover; object-position: center 12%; border-radius: 24px">
<div style="background: {MIST_LIGHT}; border-radius: 24px; padding: 18px 20px; display: flex; flex-direction: column; gap: 6px; flex: none">
<span class="cap" style="font-size: 11px; color: #22408A">{e(word.get("kicker", ""))}</span>
<span style="font-size: {title_size(word["word"], 42)}px; font-weight: 600; line-height: 1.15; color: {BLUE_DARK}">{e(word["word"])}</span>
<span style="font-size: 14px; color: {MUTED}">{e(word.get("meta", ""))}</span></div>
{"".join(f'<p style="font-size: 17px; line-height: 1.5">{rich(t)}</p>' for t in texts)}</div>
<div class="foot" style="position: relative"><i style="position: absolute; left: 0; right: 0; top: -60px; height: 60px; background: linear-gradient(rgba(255,255,255,0), #fff)"></i>
<div class="btn">{e(tr("Continue"))}</div></div></div>"""


def quiz_screen(v, tr):
    option = lambda text, on=False: (f'<div class="row{" on" if on else ""}"><span>{e(text)}</span>'
                                     f'<span class="ck">{icon(TICK, "#fff", 13, 3.4) if on else ""}</span></div>')
    return f"""<div class="scr">{progress(.6)}
<div class="body" style="gap: 14px">
<span class="tag">{e(v["quiz_tag"])}</span>
<p style="font-size: 17px; color: {MUTED}">{e(v["quiz_q"])}</p>
<div style="background: {MIST_LIGHT}; border-radius: 24px; padding: 20px; flex: none">
<div style="font-size: {title_size(v["quiz_lemma"], 44)}px; font-weight: 600; line-height: 1.15; color: {BLUE_DARK}">{e(v["quiz_lemma"])}</div>
<div style="font-size: 14px; color: {MUTED}; padding-top: 4px">{e(v["quiz_pos"])}</div></div>
<div style="display: flex; flex-direction: column; gap: 10px">{option(v["quiz_wrong1"])}{option(v["quiz_right"], True)}{option(v["quiz_wrong2"])}</div>
</div><div class="foot"><div class="btn">{e(v["exactly"])}</div></div></div>"""


def stats_screen(v, tr):
    days = "".join(
        f'<div style="flex: 1; display: flex; flex-direction: column; align-items: center; gap: 8px">'
        f'<span style="font-size: 11px; font-weight: 600; color: {MUTED}">{e(v[f"d{i}"])}</span>'
        f'<span style="width: 30px; height: 30px; border-radius: 15px; display: flex; align-items: center; justify-content: center; '
        f'background: {BLUE}">{icon(TICK, "#fff", 14, 3)}</span></div>' for i in range(1, 8))
    figure = lambda value, label, name: (
        f'<div style="border-radius: 18px; background: {CREAM}; padding: 12px 10px; display: flex; align-items: center; gap: 10px; min-width: 0">'
        f'<span style="width: 44px; height: 44px; flex: none; border-radius: 22px; background: {MIST}; display: flex; align-items: center; '
        f'justify-content: center"><img src="{old.asset(name)}" alt="" style="width: 34px; height: 34px; object-fit: contain"></span>'
        f'<span style="min-width: 0"><b style="display: block; font-size: 20px; line-height: 1.1">{e(str(value))}</b>'
        f'<span style="display: block; font-size: 12px; line-height: 1.2; padding-top: 2px">{e(tr(label))}</span></span></div>')
    figures = [(tr("%@ min", 312), "Time learning", "obj_lorgnette"), (1840, "XP earned", "bonus_boost"), (96, "Words learned", "obj_openbook"),
               (31, "Lessons read", "obj_book"), (42, "Words anchored", "obj_idea"), (12, "Goals reached", "bonus_trophy")]
    week = [46, 62, 38, 80, 58, 96, 74]
    bars = "".join(f'<div style="flex: 1; height: {h}px; border-radius: 6px; background: {BLUE if i == 6 else "#BFCDEB"}"></div>'
                   for i, h in enumerate(week))
    return f"""<div class="scr">
<div class="body" style="gap: 12px; padding: 18px 18px 0"><h1 style="font-size: 26px; padding: 0 4px 4px">{e(tr("Statistics"))}</h1>
<div class="card" style="display: flex; flex-direction: column; gap: 16px; flex: none">
<div style="display: flex; align-items: center; gap: 14px"><img src="{old.asset("obj_flame")}" alt="" style="width: 58px; height: 64px; object-fit: contain">
<div><span class="cap" style="color: #C24E00">{e(tr("Your streak"))}</span><div style="font-size: 34px; font-weight: 700; line-height: 1.1">{e(v["streak_days"])}</div></div></div>
<div style="display: flex">{days}</div></div>
<div style="display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; flex: none">{"".join(figure(*f) for f in figures[1:5])}{figure(*figures[0])}{figure(*figures[5])}</div>
<div class="card" style="flex: none"><span class="cap" style="font-size: 12px; color: {BLUE}">{e(tr("This week"))}</span>
<div style="font-size: 24px; font-weight: 700; padding: 2px 0 12px">454 XP</div>
<div style="display: flex; gap: 10px; align-items: flex-end; height: 100px">{bars}</div></div></div>{tabbar(tr, 4)}</div>"""


def duel_screen(v):
    """The two players facing each other: the sky above, white below."""
    code = "es" if v["code"] == "es-419" else v["code"]
    text = {key: row.get(v["code"]) or row.get(code) or row["en"]
            for key, row in json.loads((APP / "Duels" / "duel_strings.json").read_text()).items()}
    def player(avatar, name, ground, trophies, color):
        return (f'<div style="display: flex; flex-direction: column; align-items: center; gap: 12px; color: {color}">'
                f'<img src="{old.asset(avatar)}" alt="" style="width: 128px; height: 128px; border-radius: 64px; object-fit: cover; '
                f'border: 5px solid {YELLOW}; background: {ground}">'
                f'<span dir="ltr" style="font-size: 24px; font-weight: 700">@{name}</span>'
                f'<span style="display: flex; align-items: center; gap: 6px; font-size: 18px; font-weight: 600">'
                f'<img src="{old.asset("obj_trophy")}" alt="" style="height: 24px">{trophies}</span></div>')
    return f"""<div class="scr" style="padding-top: 0">
<div style="position: relative; flex: none; height: 424px; background: {SKY}; clip-path: path('M0 0H390V396Q190 440 0 392Z')">
<i style="position: absolute; width: 86px; height: 30px; border-radius: 15px; background: {SKY_LIGHT}; left: 292px; top: 96px"></i>
<i style="position: absolute; width: 60px; height: 24px; border-radius: 12px; background: {SKY_LIGHT}; left: 24px; top: 250px"></i>
<div style="padding: 66px 20px 26px; text-align: center; color: #fff; font-size: 26px; font-weight: 700">{e(text["duel.match.found"])}</div>
{player("char_bovary", "emma", MIST, 1240, "#fff")}</div>
<div style="position: absolute; left: 153px; top: 372px; width: 84px; height: 84px; border-radius: 42px; background: {YELLOW}; border: 5px solid #fff; box-shadow: 0 5px 0 #D98F00; display: flex; align-items: center; justify-content: center; font-size: 30px; font-weight: 700">VS</div>
<div style="flex: 1; padding-top: 64px">{player("char_austen", "jane", "#F9A8D4", 1265, INK)}</div>
<div style="text-align: center; font-size: 24px; font-weight: 700; color: {BLUE}; padding: 0 24px 120px">{e(text["duel.friend.ready"])}</div></div>"""


def home_screen(v):
    lemma, meaning = v["widget_small"]
    tile = lambda color: (f'<span style="width: 68px; height: 68px; border-radius: 17px; background: {color}; '
                          f'box-shadow: 0 6px 12px rgba(0, 0, 0, .15)"></span>')
    colors = ["#FF6B61", YELLOW, "#1B8C86", "#6B2A8C", "#DDEB5A", "#FF8FBC", "#fff", INK]
    widget = (f'<div style="width: 158px; height: 158px; border-radius: 30px; background: {BLUE}; color: #fff; padding: 16px; display: flex; '
              f'flex-direction: column; gap: 5px; box-shadow: 0 10px 22px rgba(0, 0, 0, .2); overflow: hidden">'
              f'<span style="font-size: 10px; font-weight: 700; letter-spacing: .08em; opacity: .8">{e(v["widget_heading"])}</span>'
              f'<span style="font-size: {title_size(lemma, 25)}px; font-weight: 700">{e(lemma)}</span>'
              f'<span style="font-size: 13px; line-height: 1.3">{e(meaning)}</span></div>')
    return f"""<div class="scr" style="background: url({art("wallpaper.jpg")}) center/cover; padding-top: 0">
<div dir="ltr" style="padding-top: 96px; text-align: center; color: #fff; font-size: 92px; font-weight: 700; line-height: 1; text-shadow: 0 2px 8px rgba(0, 0, 0, .25)">9:41</div>
<div style="padding: 44px 26px; display: grid; grid-template-columns: repeat(4, 68px); justify-content: space-between; gap: 22px 0">
<div style="grid-column: 1 / 3; grid-row: 1 / 3">{widget}</div>{"".join(tile(c) for c in colors[:3])}
<img src="{(ASSETS / "AppIcon.appiconset" / "AppIcon.png").as_uri()}" alt="" style="width: 68px; height: 68px; border-radius: 17px; box-shadow: 0 6px 12px rgba(0, 0, 0, .15)">
{"".join(tile(c) for c in colors[3:])}</div></div>"""


# The boards.

def speeches_board(lessons, t, code, rtl):
    by_id = {x["id"]: x for x in lessons}
    sticker = ("filter: drop-shadow(3px 0 0 #fff) drop-shadow(-3px 0 0 #fff) drop-shadow(0 3px 0 #fff) drop-shadow(0 -3px 0 #fff) "
               "drop-shadow(0 12px 16px rgba(0, 0, 0, .2))")

    def card(lesson_id, cut):
        lesson = by_id[lesson_id]
        return (f'<div dir="{"rtl" if rtl else "ltr"}" style="display: flex; gap: 12px; align-items: center; background: #fff; border-radius: 22px; '
                f'padding: 12px 16px 12px 12px; box-shadow: 0 8px 18px rgba(34, 64, 138, .18)">'
                f'<span style="width: 58px; height: 58px; border-radius: 18px; flex: none; background: {MIST}; overflow: hidden; display: flex; '
                f'align-items: flex-end; justify-content: center"><img src="{old.asset(cut)}" alt="" style="height: 62px"></span>'
                f'<span style="display: flex; flex-direction: column; gap: 3px; min-width: 0">'
                f'<span style="font-family: {QUOTE}; font-style: italic; font-size: 17px; line-height: 1.2; display: -webkit-box; '
                f'-webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden">{e(lesson["title"])}</span>'
                f'<span style="font-size: 13px; font-weight: 600; color: {MUTED}">{e(lesson["hand"])}</span></span></div>')

    return board(SKY, f"""<i style="position: absolute; width: 86px; height: 30px; border-radius: 15px; background: {SKY_LIGHT}; left: -20px; top: 40px"></i>
{headline(t["s_speeches"], code, "#fff", YELLOW)}
{circle(YELLOW, 300, 65, 250)}{circle(SKY_LIGHT, 220, -110, 470)}{circle(SKY_LIGHT, 200, 330, 500)}{circle(SKY_LIGHT, 260, 90, 560)}
<img src="{old.asset("cut_king")}" alt="" style="position: absolute; left: 50%; margin-left: -150px; top: 262px; height: 400px; {sticker}">
<div dir="ltr" style="position: absolute; z-index: 5; left: 226px; top: 262px; transform: rotate(5deg); background: #fff; border-radius: 20px; padding: 10px 16px; font-family: {QUOTE}; font-style: italic; font-size: 21px; box-shadow: 0 8px 18px rgba(0, 0, 0, .18)">“I have a dream.”</div>
<span dir="ltr" class="tag" style="position: absolute; z-index: 6; left: 36px; top: 604px; font-size: 14px; padding: 5px 12px">Martin Luther King · 1963</span>
<div style="position: absolute; left: 0; right: 0; top: 650px; bottom: 0; background: linear-gradient(rgba(58, 98, 184, 0), {SKY} 70%); z-index: 6"></div>
<div style="position: absolute; left: 22px; right: 22px; top: 668px; display: flex; flex-direction: column; gap: 10px; z-index: 7">{card("lincoln-gettysburg", "cut_lincoln")}{card("truth-akron", "cut_truth")}</div>
<div dir="{"rtl" if rtl else "ltr"}" data-fit="44" style="position: absolute; left: 20px; right: 20px; top: 876px; text-align: center; z-index: 8; color: #fff; font-size: 17px; font-weight: 600; line-height: 1.25">{e(t["s_speeches_line"])}</div>""")


def wall_board(words, t, code):
    tiles = "".join(
        f'<div style="position: relative; height: 228px; border-radius: 24px; overflow: hidden; background: {MIST} url({picture(x["cover"])}) center 25%/cover; '
        f'box-shadow: 0 10px 24px rgba(45, 44, 43, .22)"><span class="tag" style="position: absolute; left: 10px; bottom: 10px; background: #fff; '
        f'font-size: 15px; padding: 5px 12px; max-width: 170px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis">{e(x["title"])}</span></div>'
        for x in [x for x in words if x["cover"]][:9])
    return board(CREAM, f"""{headline(t["s_story"], code)}
<div dir="ltr" style="position: absolute; left: -88px; top: 300px; width: 606px; display: grid; grid-template-columns: repeat(3, 1fr); gap: 14px; transform: rotate(-8deg); transform-origin: 50% 0">{tiles}</div>""")


def lessons_of(code):
    return json.loads((APP / f"lessons_{code}.json").read_text())


def collect(code):
    """Everything the boards show, in one language."""
    lang = old.Language(code)
    v = old.collect(lang)
    v["code"] = code
    lessons = lessons_of(code)
    words = [x for x in lessons if x["kind"] == "word" and x["id"] not in LEFT_OUT.get(code, ())]
    return lang, v, lessons, words


def screens(code):
    lang, v, lessons, words = collect(code)
    return {"feed": feed_screen(words[0], v, lang.tr), "lesson": lesson_screen(words[0], v, lang.tr),
            "quiz": quiz_screen(v, lang.tr), "stats": stats_screen(v, lang.tr), "home": home_screen(v)}


def boards(code, play=False):
    lang, v, lessons, words = collect(code)
    t, rtl, tr = lang.texts, code in RTL, lang.tr
    drop = lambda name, x, y, size, rot=0: (f'<img src="{old.asset(name)}" alt="" style="position: absolute; z-index: 4; left: {x}px; top: {y}px; '
                                            f'width: {size}px; height: {size}px; object-fit: contain; transform: rotate({rot}deg)">')
    made = {
        "word": board(SKY, f"""<i style="position: absolute; width: 86px; height: 30px; border-radius: 15px; background: {SKY_LIGHT}; left: 318px; top: 34px"></i>
<i style="position: absolute; width: 60px; height: 24px; border-radius: 12px; background: {SKY_LIGHT}; left: -14px; top: 150px"></i>
{circle(SKY_LIGHT, 190, -90, 560)}{circle(SKY_LIGHT, 170, 350, 640)}{headline(t["s_word"], code, "#fff", YELLOW)}{phone(feed_screen(words[0], v, tr), rtl=rtl)}"""),
        "story": wall_board(words, t, code),
        "speeches": speeches_board(lessons, t, code, rtl),
        "lesson": board(MIST, f"""{circle("#fff", 220, 300, 170)}{circle("#fff", 160, -70, 120)}{headline(t["s_lesson"], code)}{phone(lesson_screen(words[0], v, tr), rtl=rtl)}"""),
        "practice": board(CREAM, f"""{circle(MIST, 260, 280, 120)}{circle(MIST, 180, -80, 200)}{headline(t["s_practice"], code, limit=120)}
{drop("mascot_cheer", 300, 176, 110, 8)}{phone(quiz_screen(v, tr), top=262, rtl=rtl)}"""),
        "duel": board(SKY, f"""{circle(SKY_LIGHT, 200, -90, 520)}{circle(SKY_LIGHT, 170, 340, 610)}{headline(t["s_duel"], code, "#fff", YELLOW)}
{phone(duel_screen(v), rtl=rtl)}"""),
        "streak": board(MIST, f"""{circle("#fff", 200, -80, 140)}{circle("#fff", 150, 340, 60)}{headline(t["s_streak"], code)}{phone(stats_screen(v, tr), rtl=rtl)}"""),
        "widget": board(CREAM, f"""{circle(MIST, 240, 280, 130)}{circle(MIST, 170, -70, 190)}{headline(t["s_widget"], code)}{phone(home_screen(v), rtl=rtl)}"""),
    }
    if play:
        # The Android app has no Home Screen widget.
        del made["widget"]
    return made


def page(code, body, width=W, height=H):
    return f"""<!doctype html>
<html lang="{code}" dir="ltr">
<head>
<meta charset="utf-8">
<link rel="stylesheet" href="{html.escape(FONTS)}">
<style>:root {{ --cjk: {CJK.get(code, "'Noto Sans JP'")} }}{CSS}</style>
</head>
<body>
<div id="shot" style="width: {width}px; height: {height}px; position: relative; overflow: hidden">
{body}
</div>
{FIT}
</body>
</html>
"""


def main():
    play = "--play" in sys.argv
    # The App Store has no page in the languages of PLAY_ONLY.
    every = [c for c in LOCALES if play or c not in old.PLAY_ONLY]
    for code in [a for a in sys.argv[1:] if a != "--play"] or every:
        folder = OUT / code
        shutil.rmtree(folder, ignore_errors=True)
        folder.mkdir(parents=True)
        made = boards(code, play)
        for index, (name, body) in enumerate(made.items(), 1):
            (folder / f"{index:02}_{name}.html").write_text(page(code, body))
        print(code, "->", LOCALES[code], "|", len(made), "pages")


if __name__ == "__main__":
    main()
