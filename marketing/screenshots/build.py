"""Writes the App Store screenshots of every language as HTML pages, one per
screenshot, in marketing/screenshots/out/<code>/; render.js saves them as PNG.

Each page is 430 x 932 and is saved at 3x (1290 x 2796): a headline, a phone
showing one of the app's screens and Bovary, the ink drop, beside it.

Where the texts come from:
- the phone screens (screens/*.html) take the app's interface texts
  (Bovary/strings_<code>.json), its words (Bovary/words_<code>.json) and its
  expressions (Bovary/expressions_<code>.json);
- the headlines and the handwritten lines are in texts.json;
- the widget's name is in BovaryWidget/texts.json.

    python3 marketing/screenshots/build.py          every language
    python3 marketing/screenshots/build.py fr ja    only these
    python3 marketing/screenshots/build.py --play   the Google Play set

The Google Play set (play.py turns it into the Play screenshots) leaves out
what the Android app does not have: the levels, the widget, the league, and
the league and medals of the statistics screen.
"""
import html
import json
import re
import shutil
import sys
import unicodedata
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
APP = ROOT / "Bovary"
ASSETS = APP / "Assets.xcassets"
OUT = HERE / "out"

# The app's language codes and their App Store Connect locales.
LOCALES = {
    "en": "en-US", "fr": "fr-FR", "es": "es-ES", "it": "it", "de": "de-DE",
    "pt-BR": "pt-BR", "pt-PT": "pt-PT", "nl": "nl-NL", "sv": "sv", "da": "da",
    "nb": "no", "fi": "fi", "pl": "pl", "cs": "cs", "sk": "sk", "sl": "sl-SI",
    "hr": "hr", "hu": "hu", "ro": "ro", "el": "el", "ru": "ru", "tr": "tr",
    "ar": "ar-SA", "he": "he", "ja": "ja", "ko": "ko", "zh-Hans": "zh-Hans", "zh-Hant": "zh-Hant",
    "es-419": "es-MX",
    # Google Play only: the App Store has no page in these languages.
    "bg": "bg", "et": "et", "lv": "lv", "lt": "lt",
}
PLAY_ONLY = {"bg", "et", "lv", "lt"}
RTL = {"ar", "he"}
UNSPACED = {"ja", "zh-Hans", "zh-Hant"}

# The screenshots, in their App Store order.
SHOTS = ["brand", "guess", "stories", "games", "levels", "widget", "streak", "league", "topics"]
# Not in the Android app: never on Google Play.
NOT_ON_ANDROID = {"levels", "widget", "league"}
PLAY_SHOTS = [s for s in SHOTS if s not in NOT_ON_ANDROID]

# The people of the weekly league; the fourth is the reader.
NAMES = {
    "en": "Camille Hugo Léa Morgan Noah Inès Sacha",
    "fr": "Camille Hugo Léa Morgan Noah Inès Sacha",
    "es": "Lucía Mateo Sofía Álex Daniel Carmen Pablo",
    "it": "Giulia Marco Sofia Alex Luca Chiara Matteo",
    "de": "Lena Jonas Mia Alex Felix Hannah Paul",
    "pt-BR": "Ana Pedro Júlia Alex Lucas Beatriz Gabriel",
    "pt-PT": "Inês Tiago Mariana Alex Rodrigo Beatriz Duarte",
    "nl": "Emma Daan Sanne Alex Lucas Fenna Bram",
    "sv": "Elsa Oskar Maja Alex Hugo Alva Liam",
    "da": "Freja Magnus Ida Alex Oscar Clara William",
    "nb": "Nora Jakob Ingrid Alex Emil Sofie Filip",
    "fi": "Aino Eino Helmi Alex Leo Sofia Väinö",
    "pl": "Zuzanna Jakub Maja Alex Antoni Zofia Szymon",
    "cs": "Eliška Jakub Tereza Alex Tomáš Anna Matyáš",
    "sk": "Sofia Jakub Ema Alex Samuel Nina Adam",
    "sl": "Zala Luka Ema Alex Jakob Mia Nik",
    "hr": "Mia Luka Lucija Alex Ivan Petra Jakov",
    "hu": "Hanna Bence Zsófia Alex Máté Luca Levente",
    "ro": "Ioana Andrei Maria Alex Luca Elena Matei",
    "el": "Ελένη Γιώργος Μαρία Άλεξ Νίκος Σοφία Δημήτρης",
    "ru": "Анна Максим София Саша Артём Мария Иван",
    "tr": "Zeynep Emir Elif Deniz Yusuf Defne Kerem",
    "ar": "ليلى يوسف مريم سامي عمر نور آدم",
    "he": "נועה איתי מאיה אלכס יונתן תמר אריאל",
    "ja": "さくら 蓮 結衣 葵 陽翔 美咲 大和",
    "ko": "서연 민준 지우 하늘 도윤 수아 지호",
    "zh-Hans": "雨桐 浩宇 欣怡 子涵 梓轩 诗涵 宇航",
    "zh-Hant": "怡君 承恩 詠晴 家豪 雅婷 宇軒 品妍",
    "es-419": "Valentina Santiago Camila Álex Mateo Lucía Diego",
    "bg": "Мария Георги Елена Алекс Никола София Димитър",
    "et": "Mia Rasmus Liisa Alex Oskar Eliise Kaspar",
    "lv": "Anna Roberts Elza Alekss Gustavs Marta Jānis",
    "lt": "Emilija Lukas Austėja Aleksas Jonas Gabija Matas",
}

# English keeps the words of the screenshots drawn by hand for it.
ENGLISH = {
    "quiz": ("tenacious", "adjective · /təˈneɪʃəs/", "Not giving up easily; very determined",
             "Honest and direct, even when it is uncomfortable", "Lasting for a very short time"),
    "expression": ("19th century", "Bite the bullet", "Why would anyone clamp their teeth on a bullet?",
                   ["To face something painful or unpleasant with courage", "To speak without thinking first",
                    "To give up just before the end"], "why would anyone bite a bullet?"),
    "game": ("candid", ["frank", "weary", "fleeting", "serene"]),
    "gap": ("“The ", " reporter kept calling until the mayor finally agreed to an interview.”",
            ["candid", "tenacious", "wistful", "serene"], "Think of someone who never lets go…"),
    "stats": ["serene", "candid", "vivid", "ponder"],
    "chips": ["serendipity", "laconic", "ephemeral", "candid"],
    "field": ["candid", "vivid", "ponder", "lucid", "zeal", "serene", "witty"],
    "widgets": (("ephemeral", "Lasting for a very short time"),
                ("serendipity", "/ˌsɛrənˈdɪpɪti/ · noun", "The luck of making pleasant discoveries by chance")),
    "counts": {"emotions": 103, "character": 126, "persuasion": 37, "debate": 57, "business": 72,
               "literature": 53, "science": 55, "nature": 52, "travel": 30, "society": 75},
}

TEAL, DEEP, MINT, PINK, INK = "#209D90", "#015559", "#E3FAF7", "#E0408F", "#16302F"
W, H, GROUND = 430, 932, 862
PW, PTOP = 290, 246  # the phone's width and top
SCREEN_W = PW - 18
SCREEN_H = round(SCREEN_W * 2532 / 1170)
SCALE = SCREEN_W / 390  # the screens are drawn at 390 x 844

# The mascot's pictures and their width / height.
ART = {"hero": 479 / 543, "think": 442 / 621, "detective": 546 / 626, "run": 754 / 598, "hearts": 624 / 785,
       "flame": 528 / 733, "trophy": 464 / 720, "globe": 628 / 534, "point": 682 / 804}

FONTS = ("https://fonts.googleapis.com/css2?family=Roboto+Slab:wght@500;600;700;800"
         "&family=Roboto:wght@400;500;700&family=Caveat+Brush&family=Caveat:wght@600"
         "&family=Comfortaa:wght@600&family=Aref+Ruqaa:wght@700&family=Amatic+SC:wght@700&family=Yomogi"
         "&family=Noto+Kufi+Arabic:wght@500;700&family=Noto+Sans+Arabic:wght@400;500;700"
         "&family=Frank+Ruhl+Libre:wght@500;700&family=Noto+Sans+Hebrew:wght@400;500;700"
         "&family=Noto+Serif+JP:wght@500;700&family=Noto+Sans+JP:wght@400;500;700&display=block")
SERIF = "'Roboto Slab', 'Noto Kufi Arabic', 'Frank Ruhl Libre', 'Noto Serif JP', Georgia, serif"
SANS = "Roboto, 'Noto Sans Arabic', 'Noto Sans Hebrew', 'Noto Sans JP', system-ui, sans-serif"
HAND = "'Caveat Brush', Caveat, Comfortaa, 'Aref Ruqaa', 'Amatic SC', Yomogi, cursive"


def width(text):
    """Rough width in Latin letters: full-width characters count double."""
    return sum(2 if unicodedata.east_asian_width(c) in "WF" else 1 for c in text)


def upper(text, code):
    if code == "tr":
        text = text.replace("i", "İ")
    return text.upper()


def asset(name):
    folder = ASSETS / f"{name}.imageset"
    files = [i["filename"] for i in json.loads((folder / "Contents.json").read_text())["images"] if "filename" in i]
    return (folder / files[0]).as_uri()


class Language:
    def __init__(self, code):
        self.code = code
        self.strings = {} if code == "en" else json.loads((APP / f"strings_{code}.json").read_text())
        self.words = json.loads((APP / ("words.json" if code == "en" else f"words_{code}.json")).read_text())
        self.expressions = json.loads((APP / f"expressions_{code}.json").read_text())
        self.texts = json.loads((HERE / "texts.json").read_text())[code]
        widget = json.loads((ROOT / "BovaryWidget" / "texts.json").read_text())
        self.widget_name = widget.get(code, widget["en"])["name"]
        self.taken = set()

    def tr(self, key, *values):
        text = self.strings.get(key, key)
        # A translation may name the values in another order: %1$@, %2$@.
        for number, value in enumerate(values, 1):
            text = re.sub(rf"%{number}\$(?:@|lld)", str(value), text)
            text = text.replace("%@", str(value), 1)
        return text

    def word(self, test, what):
        for word in self.words:
            if word["lemma"] not in self.taken and " " not in word["lemma"] and test(word):
                self.taken.add(word["lemma"])
                return word
        raise SystemExit(f"{self.code}: no word fits the {what}")

    def lemmas(self, count, test, what):
        return [self.word(test, what)["lemma"] for _ in range(count)]


def short(meaning, limit):
    """A meaning cut at its first comma or semicolon when it is long."""
    meaning = meaning.strip().rstrip(".。")
    if width(meaning) <= limit:
        return meaning
    for mark in (";", ",", "،", "、", " — "):
        head = meaning.split(mark)[0].strip()
        if 12 <= width(head) <= limit:
            return head
    return None


def slashed(said, code):
    """A pronunciation between slashes, except in Taiwan's own signs."""
    return said if code == "zh-Hant" else f"/{said}/"


def contains(sentence, lemma, code):
    if code in UNSPACED:
        return lemma in sentence
    return re.search(r"(?<!\w)" + re.escape(lemma) + r"(?!\w)", sentence, re.I)


def collect(lang):
    """Everything the screens and the boards show, in one language."""
    code, tr = lang.code, lang.tr
    v = {"tab_words": tr("Words"), "tab_topics": tr("Topics"), "tab_practice": tr("Practice"),
         "tab_stats": tr("Stats"), "tab_profile": tr("Profile")}

    # Guess: the feed's quick quiz.
    if code == "en":
        lemma, pos, right, wrong1, wrong2 = ENGLISH["quiz"]
        lang.taken.add(lemma)
    else:
        word = lang.word(lambda w: width(w["lemma"]) <= 11 and width(w["definition"]) <= 44 and w.get("ipa"), "quiz")
        lemma, right = word["lemma"], word["definition"].rstrip(".。")
        pos = f"{word['part_of_speech']} · {slashed(word['ipa'], code)}"
        others = [lang.word(lambda w: 18 <= width(w["definition"]) <= 46, "quiz option")["definition"].rstrip(".。")
                  for _ in range(2)]
        wrong1, wrong2 = others
    v.update(quiz_tag=upper(tr("Quick quiz"), code), quiz_q=tr("What do you think this word means?"),
             quiz_lemma=lemma, quiz_pos=pos, quiz_right=right, quiz_wrong1=wrong1, quiz_wrong2=wrong2,
             exactly=tr("Exactly!"))

    # Stories: an expression and its quiz.
    if code == "en":
        era, expression, hook, meanings, hand = ENGLISH["expression"]
    else:
        def fits(item):
            return width(item["expression"]) <= 26 and width(item["hook"]) <= 64 and short(item["meaning"], 62)
        item = next((e for e in lang.expressions if e["level"] == 1 and fits(e)), None) \
            or next(e for e in lang.expressions if fits(e))
        others = [short(e["meaning"], 62) for e in lang.expressions if e is not item and short(e["meaning"], 62)]
        era, expression, hook = item["era"], item["expression"], item["hook"]
        meanings = [short(item["meaning"], 62), others[0], others[1]]
        hand = hook
    levels = {1: "Everyday", 2: "Refined", 3: "Rare"}
    level = 1 if code == "en" else item["level"]
    v.update(expr_tag=upper(tr("Expression"), code), expr_level=tr(levels.get(level, "Everyday")),
             expr_era=upper(era, code), expr=expression, expr_hook=hook, expr_q=tr("What do you think it means?"),
             expr_m1=meanings[0], expr_m2=meanings[1], expr_m3=meanings[2], read_story=tr("Read the story"))
    v["stories_hand"] = hand

    # Games: Sprint, closest in meaning.
    if code == "en":
        game, options = ENGLISH["game"]
        lang.taken.update([game] + options)
    else:
        def synonym(w):
            return next((s for s in w.get("synonyms", []) if " " not in s and width(s) <= 12), None)
        word = lang.word(lambda w: width(w["lemma"]) <= 11 and synonym(w), "game")
        game = word["lemma"]
        avoid = set(word.get("synonyms", []))
        options = [synonym(word)] + lang.lemmas(
            3, lambda w: width(w["lemma"]) <= 12 and w["lemma"] not in avoid
            and w["part_of_speech"] == word["part_of_speech"], "game option")
    v.update(sprint=tr("Sprint"), closest=tr("Closest in meaning to"), game_lemma=game,
             game_o1=options[0], game_o2=options[1], game_o3=options[2], game_o4=options[3])

    # Levels: which word fills the gap?
    if code == "en":
        before, after, options, hint = ENGLISH["gap"]
    else:
        word = lang.word(lambda w: width(w["lemma"]) <= 12 and width(w["example"]) <= 92
                         and contains(w["example"], w["lemma"], code), "level")
        found = contains(word["example"], word["lemma"], code)
        at = word["example"].find(word["lemma"]) if code in UNSPACED else found.start()
        before, after = word["example"][:at], word["example"][at + len(word["lemma"]):]
        others = lang.lemmas(3, lambda w: width(w["lemma"]) <= 12
                             and w["part_of_speech"] == word["part_of_speech"], "level option")
        options = [others[0], word["lemma"], others[1], others[2]]
        hint = word["definition"].rstrip(".。") + "…"
    v.update(level_tag=upper(tr("Level %@", 4), code) + " · 4/8", gap_q=tr("Which word fills the gap?"),
             gap_before=before, gap_after=after, gap_o1=options[0], gap_o2=options[1], gap_o3=options[2],
             gap_o4=options[3], gap_hint=hint)

    # Streak: the stats screen.
    stats = ENGLISH["stats"] if code == "en" else lang.lemmas(4, lambda w: width(w["lemma"]) <= 8, "stats")
    lamp = tr("Lamp")
    v.update(stats_title=tr("Word stats"), stats_w1=stats[0], stats_w2=stats[1], stats_w3=stats[2],
             stats_w4=stats[3], streak_tag=upper(tr("Your streak"), code), streak_days=tr("%@ days", 12),
             read=tr("Read"), favorited=tr("Favorited"), saved=tr("Saved"), league=tr("League"),
             see_all="" if code != "en" else "See all", tier_name=lamp if code != "en" else "Lamp league",
             tier_line=tr("Tier %@ of %@", 3, 6) + " · " + tr("%@ days left", 4), your_rank=tr("your rank"),
             medals=tr("Medals"), take_test=tr("Take a test"), take_test_sub=tr("Ten questions, a mix of all games"))
    for i, day in enumerate(["Mo", "Tu", "We", "Th", "Fr", "Sa", "Su"], 1):
        v[f"d{i}"] = tr(day)
    for i, medal in enumerate(["First bloom", "Steady flame", "Bright sun", "Library", "Rising", "Night owl"], 1):
        v[f"m{i}"] = tr(medal)

    # League: the weekly ranking.
    tiers = ["Quill", "Inkwell", "Lamp", "Laurel", "Silver Laurel", "Pantheon"]
    for i, tier in enumerate(tiers, 1):
        v[f"t{i}"] = tr(tier)
    names = NAMES[code].split()
    you = tr("You")
    if code not in ("de", "ja", "ar", "he"):
        you = you.lower()
    names[3] = "Morgan (you)" if code == "en" else f"{names[3]} ({you})"
    for i, (name, points) in enumerate(zip(names, [412, 388, 351, 320, 298, 260, 221]), 1):
        v[f"n{i}"], v[f"i{i}"], v[f"p{i}"] = name, name[0], f"{points} {tr('pts')}"
    rules = [tr("Each word you read: 10 points"), tr("Each day you open Bovary: 20 points"),
             tr("On Monday, the top five go up a tier and the last five go down one.")]
    stop = "。" if code in UNSPACED else ". "
    v.update(ends_in=tr("Ends in %@ days", 4), promotion=upper(tr("Promotion zone"), code),
             how_to_climb=tr("How to climb"), rules=stop.join(r.rstrip(".") for r in rules[:2]) + stop + rules[2])

    # Topics.
    topics = ["emotions", "character", "persuasion", "debate", "business", "literature", "science", "nature",
              "travel", "society"]
    for topic in topics:
        v[f"tp_{topic}"] = tr(topic.capitalize())
        count = ENGLISH["counts"][topic] if code == "en" else None
        v[f"c_{topic}"] = tr("%@ words", count) if count else ""
    v.update(explore=tr("Explore topics"), search=tr("Search"), premium=tr("Premium"))

    # The boards: chips, the field of words, the widgets.
    small = lambda limit: (lambda w: width(w["lemma"]) <= limit)
    # Two chips on the left, two on the right beside the mascot, where only short words fit.
    if code == "en":
        v["chips"] = ENGLISH["chips"]
    else:
        left, right = lang.lemmas(2, small(10), "chip"), lang.lemmas(2, small(7), "chip")
        v["chips"] = [left[0], right[0], left[1], right[1]]
    v["field"] = ENGLISH["field"] if code == "en" else lang.lemmas(7, small(7), "field")
    if code == "en":
        v["widget_small"], v["widget_medium"] = ENGLISH["widgets"]
    else:
        a = lang.word(lambda w: width(w["lemma"]) <= 8 and width(w["definition"]) <= 32, "small widget")
        b = lang.word(lambda w: width(w["lemma"]) <= 13 and width(w["definition"]) <= 60 and w.get("ipa"),
                      "medium widget")
        v["widget_small"] = (a["lemma"], a["definition"].rstrip(".。"))
        v["widget_medium"] = (b["lemma"], f"{slashed(b['ipa'], code)} · {b['part_of_speech']}", b["definition"].rstrip(".。"))
    v["widget_heading"] = upper(lang.widget_name, code)

    # The handwritten lines that are lists of the app's own names.
    arrow = " ← " if code in RTL else " → "
    if code == "en":
        v["games_hand"] = "Sprint, Rush and Perfection"
        v["league_hand"] = lang.texts["league_hand"].replace("%1", "Quill").replace("%2", "Pantheon")
        v["topics_hand"] = lang.texts["topics_hand"].replace("%1", "Emotions").replace("%2", "Science")
    else:
        v["games_hand"] = " · ".join(tr(g) for g in ("Sprint", "Rush", "Perfection"))
        v["league_hand"] = tr("Quill") + arrow + tr("Pantheon")
        v["topics_hand"] = ("、" if code in UNSPACED else ", ").join(tr(t) for t in ("Emotions", "Science", "Travel")) + "…"
    if code == "fr":
        v = {k: nobreak(x) if isinstance(x, str) else x for k, x in v.items()}
    return v


def nobreak(text):
    """Keeps French punctuation on the line of the word before it."""
    return re.sub(r" ([?!:;»])", "\u00a0\\1", re.sub(r"« ", "«\u00a0", text))


def fill(template, values):
    def value(match):
        key = match.group(1)
        if key.startswith("asset:"):
            return asset(key[6:])
        return html.escape(str(values[key]), quote=False)
    return re.sub(r"\{\{([\w:]+)\}\}", value, template)


# ---------------------------------------------------------------- the boards

def ground_shadow(cx, w, color):
    return (f'<div aria-hidden="true" style="position: absolute; left: {cx - w // 2}px; top: {GROUND - 12}px; '
            f'width: {w}px; height: 22px; border-radius: 50%; background: {color}; filter: blur(7px)"></div>')


def mascot(key, h, left, flip=False):
    w = round(h * ART[key])
    flip_css = " transform: scaleX(-1);" if flip else ""
    return (f'<img src="{(HERE / "art" / (key + ".png")).as_uri()}" alt="" style="position: absolute; left: {left}px; '
            f'top: {GROUND - h + 4}px; width: {w}px; height: {h}px;{flip_css}">')


def scene(inner, rtl, side, key, h, ring="#10302F", shadow="rgba(1, 85, 89, 0.20)", flip=False):
    """The phone and the mascot standing on the same ground. side: where the phone is."""
    px = W - PW - 24 if side == "R" else 24
    w = round(h * ART[key])
    mx = 4 if side == "R" else W - w - 4
    direction = "rtl" if rtl else "ltr"
    return f"""{ground_shadow(px + PW // 2, PW - 40, shadow)}
<div dir="ltr" style="position: absolute; left: {px}px; top: {PTOP}px; width: {PW}px; height: {SCREEN_H + 18}px; box-sizing: border-box; border: 9px solid {ring}; border-radius: 46px; overflow: hidden; background: #FFFFFF; box-shadow: 0 18px 36px rgba(1, 85, 89, 0.18)">
<div style="width: 390px; height: 844px; transform: scale({SCALE:.5f}); transform-origin: 0 0" dir="ltr"><div dir="{direction}" style="width: 390px">{inner}</div></div>
</div>
{ground_shadow(mx + w // 2, round(w * 0.62), shadow)}
{mascot(key, h, mx, flip)}"""


def screen(name, values, android=False):
    text = (HERE / "screens" / f"{name}.html").read_text()
    if android:
        # The statistics of the Android app have no league and no medals.
        text = "\n".join(line for line in text.splitlines()
                         if not any(key in line for key in ("{{league}}", "{{tier_name}}", "{{medals}}", "{{m1}}")))
    return fill(text, values)


def field(words, color):
    spots = [(24, 330, -8), (300, 300, 6), (6, 560, -4), (330, 520, 8), (20, 790, 5), (300, 760, -6), (150, 880, 3)]
    return "\n".join(
        f'<span aria-hidden="true" dir="auto" style="position: absolute; left: {x}px; top: {y}px; transform: rotate({r}deg); '
        f'font-family: {HAND}; font-size: 34px; white-space: nowrap; color: {color}">{html.escape(w)}</span>'
        for w, (x, y, r) in zip(words, spots))


def header(text, hand, color, accent, hand_color):
    first, second = (text.split("|") + [""])[:2]
    return f"""<div class="head" style="position: absolute; left: 34px; right: 30px; top: 70px; display: flex; flex-direction: column; gap: 12px">
<h1 style="margin: 0; font-family: {SERIF}; font-weight: 700; font-size: 35px; line-height: 1.13; letter-spacing: -0.3px; color: {color}"><span class="fit">{html.escape(first)}</span><span class="fit" style="color: {accent}">{html.escape(second)}</span></h1>
<p class="fit2" style="margin: 0; font-family: {HAND}; font-size: 25px; line-height: 1.12; color: {hand_color}">{html.escape(hand)}</p>
</div>"""


def home_screen(v):
    """A Home Screen with Bovary's two widgets, drawn at the phone's size."""
    sq = lambda c: f'<div style="width: 48px; height: 48px; border-radius: 13px; background: {c}"></div>'
    icon = (ASSETS / "AppIcon.appiconset" / "AppIcon.png").as_uri()
    small_lemma, small_definition = v["widget_small"]
    lemma, line, definition = v["widget_medium"]
    e = html.escape
    apps = ["#F6C445", "#8FB96A", "#56708A", "#F07A3A", "#E85D5D", "#7761F4", "#3E9BD6", "#F2A3C4"]
    return f"""<div style="width: 390px; height: 844px; position: relative; background: #BFEDE6; box-sizing: border-box; padding: 72px 26px 0; display: flex; flex-direction: column; gap: 28px; font-family: {SANS}">
<div style="display: flex; gap: 23px">
<div style="width: 160px; height: 160px; box-sizing: border-box; border-radius: 30px; background: {TEAL}; padding: 17px; display: flex; flex-direction: column; justify-content: space-between">
<span style="font-size: 11px; font-weight: 700; letter-spacing: 1.4px; color: {MINT}">{e(v["widget_heading"])}</span>
<span style="font-family: {SERIF}; font-weight: 700; font-size: 24px; color: #FFFFFF; white-space: nowrap; overflow: hidden; text-overflow: ellipsis">{e(small_lemma)}</span>
<span style="font-size: 14px; line-height: 1.3; color: {MINT}">{e(small_definition)}</span>
</div>
<div style="display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 23px">
{sq("#F6C445")}{sq("#8FB96A")}
<img src="{icon}" alt="" style="width: 48px; height: 48px; border-radius: 13px">
{sq("#F07A3A")}
</div>
</div>
<div style="box-sizing: border-box; border-radius: 30px; background: #FFFFFF; padding: 20px 22px; display: flex; flex-direction: column; gap: 7px">
<span style="font-size: 11px; font-weight: 700; letter-spacing: 1.4px; color: {TEAL}">{e(v["widget_heading"])} · BOVARY</span>
<span style="font-family: {SERIF}; font-weight: 700; font-size: 28px; color: {INK}">{e(lemma)}</span>
<span style="font-size: 15px; color: #5F6B70">{e(line)}</span>
<span style="font-size: 17px; line-height: 1.35; color: #34403F">{e(definition)}</span>
</div>
<div style="display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 23px 0; justify-items: center">
{"".join(sq(c) for c in apps)}
</div>
<div style="position: absolute; left: 17px; right: 17px; bottom: 28px; height: 100px; border-radius: 36px; background: rgba(255, 255, 255, 0.45); display: flex; align-items: center; justify-content: space-evenly">
{sq("#3E9BD6")}{sq("#8FB96A")}{sq("#F07A3A")}
</div>
</div>"""


def boards(lang, v, play=False):
    t, rtl = lang.texts, lang.code in RTL
    if lang.code == "fr":
        t = {k: nobreak(x) for k, x in t.items()}
    e = html.escape
    pages = {}
    hw = round(270 * ART["hero"])
    chips = [("left: 22px", 548, -6), ("right: 40px", 590, 5), ("left: 16px", 712, 4), ("right: 32px", 742, -5)]
    chip_html = "\n".join(
        f'<span style="position: absolute; {x}; top: {y}px; transform: rotate({r}deg); padding: 8px 14px; '
        f'border-radius: 999px; background: #FFFFFF; font-family: {SERIF}; font-weight: 600; font-size: 16px; '
        f'white-space: nowrap; color: {DEEP}; box-shadow: 0 6px 14px rgba(1, 85, 89, 0.25)">{e(w)}</span>'
        for w, (x, y, r) in zip(v["chips"], chips))
    first, second = t["word"].split("|")
    pages["brand"] = f"""<div style="position: absolute; inset: 0; background: {TEAL}"></div>
{field(v["field"], "rgba(255, 255, 255, 0.12)")}
<div style="position: absolute; left: 20px; right: 20px; top: 92px; display: flex; flex-direction: column; align-items: center; gap: 14px; text-align: center">
<img src="{(ASSETS / "AppIcon.appiconset" / "AppIcon.png").as_uri()}" alt="" style="width: 132px; height: 132px; border-radius: 30px; box-shadow: 0 14px 30px rgba(1, 60, 62, 0.35)">
<span style="font-family: 'Roboto Slab', serif; font-weight: 700; font-size: 30px; letter-spacing: 0.5px; color: #FFFFFF" dir="ltr">Bovary</span>
<h1 style="margin: 18px 0 0; font-family: {SERIF}; font-weight: 700; font-size: 38px; line-height: 1.12; color: #FFFFFF"><span class="fit">{e(first)}</span><span class="fit">{e(second)}</span></h1>
<p class="fit2" style="margin: 0; font-family: {HAND}; font-size: 26px; line-height: 1.12; color: {MINT}">{e(t["tagline"])}</p>
</div>
{chip_html}
{ground_shadow(215, round(hw * 0.8), "rgba(0, 50, 52, 0.35)")}
{mascot("hero", 270, 215 - hw // 2)}"""

    plain = lambda color: f'<div style="position: absolute; inset: 0; background: {color}"></div>'
    pages["guess"] = (plain("#FFFFFF") + header(t["guess"], t["guess_hand"], DEEP, TEAL, PINK)
                      + scene(screen("quiz", v), rtl, "R", "think", 228)
                      + f'<span aria-hidden="true" style="position: absolute; left: 92px; top: 600px; font-family: \'Caveat Brush\', cursive; font-size: 48px; color: {TEAL}; transform: rotate(10deg)">?</span>')
    pages["stories"] = (plain(MINT) + header(t["stories"], v["stories_hand"], DEEP, TEAL, PINK)
                        + scene(screen("expression", v), rtl, "L", "detective", 212, flip=True))
    pages["games"] = (plain("#FFFFFF") + header(t["games"], v["games_hand"], DEEP, TEAL, PINK)
                      + scene(screen("game", v), rtl, "R", "run", 166))
    pages["levels"] = (plain(MINT) + header(t["levels"], t["levels_hand"], DEEP, TEAL, PINK)
                       + scene(screen("level", v), rtl, "L", "hearts", 236))
    pages["widget"] = (plain(DEEP) + field(v["field"], "rgba(255, 255, 255, 0.08)")
                       + header(t["widget"], t["widget_hand"], "#FFFFFF", "#7FE0D3", MINT)
                       + scene(home_screen(v), rtl, "R", "point", 236, ring="#0B2424", shadow="rgba(0, 0, 0, 0.35)"))
    pages["streak"] = (plain("#FFFFFF") + header(t["streak"], t["streak_hand"], DEEP, TEAL, PINK)
                       + scene(screen("stats", v, android=play), rtl, "L", "flame", 238))
    pages["league"] = (plain(MINT) + header(t["league"], v["league_hand"], DEEP, TEAL, PINK)
                       + scene(screen("league", v), rtl, "R", "trophy", 250))
    pages["topics"] = (plain(TEAL) + field(v["field"], "rgba(255, 255, 255, 0.12)")
                       + header(t["topics"], v["topics_hand"], "#FFFFFF", "#FFFFFF", MINT)
                       + scene(screen("topics", v), rtl, "L", "globe", 176, ring=DEEP, shadow="rgba(0, 50, 52, 0.35)"))
    if play:
        pages = {name: pages[name] for name in PLAY_SHOTS}
    return pages


# Shrinks each headline line until it fits on one line, and each handwritten
# line until it fits on two; then marks the page ready for render.js.
FIT = """<script>
document.fonts.ready.then(() => {
  for (const el of document.querySelectorAll('.fit')) {
    let size = parseFloat(getComputedStyle(el.parentElement).fontSize);
    el.style.fontSize = size + 'px';
    while (el.scrollWidth > el.clientWidth + 0.5 && size > 18) { size -= 0.5; el.style.fontSize = size + 'px'; }
  }
  for (const el of document.querySelectorAll('.fit2')) {
    let size = parseFloat(getComputedStyle(el).fontSize);
    const lines = () => el.getBoundingClientRect().height / (size * 1.12);
    while (lines() > 2.2 && size > 15) { size -= 0.5; el.style.fontSize = size + 'px'; }
  }
  document.body.dataset.ready = '1';
});
</script>"""


def page(code, body):
    rtl = code in RTL
    return f"""<!doctype html>
<html lang="{code}" dir="{"rtl" if rtl else "ltr"}">
<head>
<meta charset="utf-8">
<link rel="stylesheet" href="{html.escape(FONTS)}">
<style>
body {{ margin: 0 }}
.sl {{ font-family: {SERIF} }}
.hw {{ font-family: {HAND} }}
.fit {{ display: block; white-space: nowrap; overflow: hidden }}
.head h1, .head p {{ text-align: start }}
</style>
</head>
<body>
<div id="shot" style="width: {W}px; height: {H}px; position: relative; overflow: hidden; box-sizing: border-box; font-family: {SANS}">
{body}
</div>
{FIT}
</body>
</html>
"""


def main():
    play = "--play" in sys.argv
    wanted = [a for a in sys.argv[1:] if a != "--play"] or list(LOCALES)
    for code in wanted:
        lang = Language(code)
        values = collect(lang)
        folder = OUT / code
        shutil.rmtree(folder, ignore_errors=True)
        folder.mkdir(parents=True)
        for index, (name, body) in enumerate(boards(lang, values, play).items(), 1):
            (folder / f"{index:02}_{name}.html").write_text(page(code, body))
        print(code, "->", LOCALES[code], "|", values["quiz_lemma"], "|", values["expr"], "|", values["game_lemma"],
              "|", values["gap_o2"])


if __name__ == "__main__":
    main()
