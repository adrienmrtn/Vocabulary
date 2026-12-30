#!/usr/bin/env python3
"""Builds the duel question pool and the duel seed from Bovary's own content.

Re-runnable: it reads the bundled JSON and rewrites the seed migrations, with stable
question ids, so running it again after the content grows only adds or refreshes rows.

    python3 scripts/duel_questions.py            # writes supabase/migrations/2026122113*_duel_*.sql
    python3 scripts/duel_questions.py --stats    # counts only

Sources, per learning language:
  * Bovary/words_<lang>.json (words.json for English): meanings, synonyms, origins, and the
    literary quotes that illustrate the words ("who wrote this?");
  * Bovary/lessons_<lang>.json: the speech lessons (speaker, year from `hand`, cover picture)
    and the quote lessons (author, year, the quote itself);
  * Bovary/expressions_<lang>.json: expressions and their meanings.

Six subjects, as in Sophia (round 2 offers three, round 3 the three others):
  meanings, synonyms, origins, speeches, quotes, expressions.
Four kinds, as in Sophia: mcq (4 options), true_false, portrait (a picture bundled in the
app, `asset:<name>`), slider (a year: the speech or the quote's date).

Each row stores a `prompt` key (the app words it in the member's language, e.g.
`word_meaning` → "What does “%@” mean?") and the `question` text in the pool's language;
true/false rows carry the statement to judge in `detail` and the options `#true`/`#false`.

Themes (the subject a member picks before a duel; `public.duel_subject_theme` on the server):
  words       meanings, synonyms, origins, w_odd, w_better, w_used, w_pairs
  expressions expressions, e_gap, e_era, e_origin
  quotes      quotes, q_gap, q_lit, q_tf
  speeches    speeches, s_gap, s_title, s_tf
The w_/e_/q_/s_ subjects are the Practice exercises (odd one out, say it better, well used?,
pairs, fill the gap, well said?, missing word, who said it…) asked as duel questions.

    python3 scripts/duel_questions.py --upload       # writes supabase/duel_data/*.sql (new subjects
                                                     # only, 250 rows per file: upsert, no deletes)
    python3 scripts/duel_questions.py --upload --all # the whole pool, same chunks
    python3 scripts/duel_questions.py --upload --all --only=zh-Hant # one language, the other files stay
"""
import hashlib
import json
import random
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CONTENT = ROOT / "Bovary"
MIGRATIONS = ROOT / "supabase" / "migrations"

LANGS = ["en", "fr", "es", "de", "pt-BR", "pt-PT", "it", "tr", "pl", "ro", "nl", "el", "sv",
         "hu", "cs", "da", "nb", "ru", "hr", "sl", "sk", "ar", "he", "fi", "ja", "zh-Hans", "zh-Hant", "ko", "es-419",
         "et", "lv", "lt", "bg"]

# Languages written without spaces between words.
UNSPACED = {"ja", "zh-Hans", "zh-Hant"}

SEED_FILE = "20261221130100_duel_seed.sql"
POOL_PREFIX = "202612211302"  # + two digits per language

# MARK: - Leagues and opponents

# Thirty leagues, Sophia's thresholds, named after the writers of the languages Bovary
# teaches; the last one is Emma Bovary's.
LEAGUES = [
    ("aesop", "Aesop", 0, "#2C4768"), ("homer", "Homer", 100, "#7C6F57"),
    ("sappho", "Sappho", 200, "#04608F"), ("virgil", "Virgil", 300, "#A37C32"),
    ("ovid", "Ovid", 400, "#994931"), ("murasaki", "Murasaki", 500, "#1F326B"),
    ("dante", "Dante", 650, "#A47523"), ("petrarch", "Petrarch", 800, "#0B3967"),
    ("chaucer", "Chaucer", 950, "#AE8525"), ("rabelais", "Rabelais", 1100, "#1D3269"),
    ("montaigne", "Montaigne", 1300, "#A98416"), ("cervantes", "Cervantes", 1500, "#7D7A6E"),
    ("shakespeare", "Shakespeare", 1700, "#A98336"), ("moliere", "Molière", 1900, "#22408A"),
    ("la_fontaine", "La Fontaine", 2100, "#AE8606"), ("goethe", "Goethe", 2350, "#02638E"),
    ("austen", "Austen", 2600, "#B55D96"), ("pushkin", "Pushkin", 2850, "#9F472D"),
    ("balzac", "Balzac", 3100, "#A84522"), ("hugo", "Hugo", 3400, "#A47A26"),
    ("andersen", "Andersen", 3700, "#005E3F"), ("dickens", "Dickens", 4000, "#282418"),
    ("baudelaire", "Baudelaire", 4300, "#AE8221"), ("dostoevsky", "Dostoevsky", 4650, "#292218"),
    ("tolstoy", "Tolstoy", 5000, "#06613A"), ("flaubert", "Flaubert", 5400, "#015E6B"),
    ("woolf", "Woolf", 5800, "#A64B36"), ("borges", "Borges", 6200, "#B56485"),
    ("camus", "Camus", 6600, "#9B3B28"), ("bovary", "Bovary", 7000, "#3259AE"),
]

AVATAR_CHARACTERS = 7   # IconOptions.characters in the app
AVATAR_BACKGROUNDS = 8  # IconOptions.backgrounds


def sql(value):
    if value is None:
        return "NULL"
    if isinstance(value, bool):
        return "true" if value else "false"
    if isinstance(value, (int, float)):
        return repr(value)
    if isinstance(value, (list, dict)):
        return "'" + json.dumps(value, ensure_ascii=False).replace("'", "''") + "'::jsonb"
    return "'" + str(value).replace("'", "''") + "'"


def seed_sql():
    data = json.loads((ROOT / "scripts" / "duel_bots.json").read_text())
    lines = ["-- Leagues, practice opponents and refused handles for the duels.",
             "-- Generated by scripts/duel_questions.py: edit the script, not this file.", ""]
    rows = ",\n".join(
        f"  ({i + 1}, {sql(slug)}, {sql(name)}, {low}, NULL, NULL, {sql(accent)})"
        for i, (slug, name, low, accent) in enumerate(LEAGUES))
    lines.append("INSERT INTO public.duel_leagues (position, slug, name, min_trophies, background_url, thumb_url, accent_hex) VALUES")
    lines.append(rows)
    lines.append("ON CONFLICT (position) DO UPDATE SET slug = EXCLUDED.slug, name = EXCLUDED.name, "
                 "min_trophies = EXCLUDED.min_trophies, background_url = EXCLUDED.background_url, "
                 "thumb_url = EXCLUDED.thumb_url, accent_hex = EXCLUDED.accent_hex;")
    lines.append("")
    bot_rows = []
    for handle, country in sorted(data["bots"].items()):
        rng = random.Random("bot:" + handle)
        avatar = f"c{rng.randrange(AVATAR_CHARACTERS)}-b{rng.randrange(AVATAR_BACKGROUNDS)}"
        bot_rows.append(f"  ({sql(handle)}, {sql(country)}, {sql(avatar)})")
    lines.append("INSERT INTO public.duel_bots (handle, country_code, avatar_id) VALUES")
    lines.append(",\n".join(bot_rows))
    lines.append("ON CONFLICT (handle) DO UPDATE SET country_code = EXCLUDED.country_code, avatar_id = EXCLUDED.avatar_id;")
    lines.append("")
    lines.append("INSERT INTO public.banned_handle_terms (term, kind) VALUES")
    lines.append(",\n".join(f"  ({sql(t)}, {sql(k)})" for t, k in data["terms"]))
    lines.append("ON CONFLICT (term) DO UPDATE SET kind = EXCLUDED.kind;")
    return "\n".join(lines) + "\n"


# MARK: - Content

def load(name):
    path = CONTENT / name
    return json.loads(path.read_text()) if path.exists() else []


QUOTE_MARKS = "«»“”„‟\"「」『』‹›‚‘’'"


def paired(text):
    """Whether every 「 and “ of a text is closed, in order."""
    for left, right in ("「」", "『』", "“”"):
        depth = 0
        for mark in text:
            depth += (mark == left) - (mark == right)
            if depth < 0:
                return False
        if depth:
            return False
    return True


def clean(text):
    text = re.sub(r"\*\*|__|\*", "", text or "")
    text = text.replace("\u00a0", " ").strip()
    bare = text.strip(QUOTE_MARKS + " ").strip()
    # "「敷」是足夠的意思。": a mark at one end belongs to a pair inside the line.
    if not re.search(r"[\u4e00-\u9fff]", text) or paired(bare) or not paired(text):
        text = bare
    return re.sub(r"\s+", " ", text)


BC_MARKERS = ["BC", "B.C", "av. J", "v. Chr", "a.C", "a. C", "紀元前", "公元前", "西元前", "ق.م", "p.n.e", "pr. n. l", "př. n. l",
              "до н", "f.Kr", "f. Kr", "eKr", "e.Kr", "eaa", "π.Χ", "לפנה", "î.Hr", "î. Hr", "pr. Kr", "M.Ö", "MÖ",
              "v.Chr", "f.v.t", "e.ä.a", "пр. н", "Kr. e", "i.e."]


def split_hand(hand):
    """'Martin Luther King, 1963' → ('Martin Luther King', 1963); BC and centuries give no year."""
    hand = clean(hand)
    parts = re.split(r"\s*[,،、，]\s*", hand)
    who = parts[0] if len(parts) > 1 else hand
    rest = " ".join(parts[1:]) if len(parts) > 1 else ""
    year = None
    if rest and not any(m in rest for m in BC_MARKERS):
        found = re.findall(r"(?<!\d)(1\d{3}|20[0-2]\d)(?!\d)", rest)
        if found:
            year = int(found[0])
    if len(parts) > 1 and not re.search(r"\d", rest) and len(rest) > 25:
        who = hand  # a comma inside a name or a title, not "name, date"
    return who.strip(), year


def first_quote(lesson):
    for step in lesson.get("steps", []):
        if step.get("type") == "quote" and step.get("quote"):
            return clean(step["quote"])
    return None


def source_author(source):
    """'Fyodor Dostoevsky, Crime and Punishment' → 'Fyodor Dostoevsky'."""
    if not source:
        return None
    return clean(re.split(r"\s*[,،、，]\s*", source)[0]) or None


def setting(lesson):
    """'Victor Hugo, 1849 · Assemblée législative, Paris': shown once a question is answered."""
    context = lesson.get("context") or {}
    # The marks stay on a title at the start or the end of a line: clean() would take one of a pair.
    keep = lambda t: re.sub(r"\s+", " ", re.sub(r"\*\*|__|\*", "", t or "")).strip()
    parts = [clean(lesson.get("hand")), keep(context.get("place")), keep(context.get("work"))]
    return " · ".join(p for p in parts if p) or None


ASSETS = CONTENT / "Assets.xcassets"


def has_picture(name):
    """A lesson picture bundled in the app (the kit objects say nothing about a speech)."""
    return bool(name) and name.startswith("lesson_") and (ASSETS / f"{name}.imageset").exists()


def gives_away(name, text):
    """Whether a story's hook already says the expression it hides."""
    low = text.casefold()
    words = [w for w in re.findall(r"\w+", name.casefold()) if len(w) >= 4]
    if any(w in low for w in words):
        return True
    if not words:  # Japanese: no spaces, any two characters in a row
        n = name.casefold()
        return any(n[i:i + 2] in low for i in range(len(n) - 1))
    return False


# MARK: - Questions

# Language consistency: a duel in Hebrew shows Hebrew, a duel in French shows French.
# Lessons keep some lines in their original language (Cicero's Latin, Truth's English…);
# such a line is the same string in the lessons of many languages, so it is left out of
# every pool. In the non-Latin scripts, any Latin word outside an etymology is left out too.
NON_LATIN = {"ar", "he", "ja", "el", "ru", "zh-Hans", "zh-Hant", "ko"}
_UNTRANSLATED = None


def untranslated():
    global _UNTRANSLATED
    if _UNTRANSLATED is None:
        seen = {}
        for code in LANGS:
            texts = set()
            for l in load(f"lessons_{code}.json"):
                texts.add(clean(l.get("title")))
                line = first_quote(l)
                if line:
                    texts.add(line)
            for t in texts:
                if t and len(t) > 6:
                    seen[t] = seen.get(t, 0) + 1
        _UNTRANSLATED = {t for t, n in seen.items() if n >= 4}
    return _UNTRANSLATED


def foreign(lang, prompt, texts):
    texts = [t for t in texts if t and not t.startswith("#")]
    if any(t in untranslated() for t in texts):
        return True
    if lang in NON_LATIN and prompt != "word_origin":
        return any(re.search(r"[A-Za-z]{2,}", t) for t in texts)
    return False


class Pool:
    def __init__(self, lang):
        self.lang = lang
        self.rows = []
        self.ids = set()

    def rng(self, key):
        return random.Random(hashlib.sha1(f"{self.lang}|{key}".encode()).hexdigest())

    def choice(self, key, subject, prompt, level, question, answer, distractors, detail=None,
               kind="mcq", image=None, credit=None, explanation=None):
        answer = answer.strip() if answer else answer
        seen = {answer.casefold()} if answer else set()
        picked = []
        rng = self.rng(key + "|d")
        pool = [d for d in distractors if d and d.strip()]
        rng.shuffle(pool)
        for d in pool:
            d = d.strip()
            if d.casefold() in seen or len(d) > 220:
                continue
            seen.add(d.casefold())
            picked.append(d)
            if len(picked) == 3:
                break
        if not answer or len(picked) < 3 or len(answer) > 220:
            return
        options = picked + [answer]
        rng.shuffle(options)
        self.add(key, subject, kind, prompt, level, question, detail=detail, options=options,
                 correct_index=options.index(answer), image=image, credit=credit, explanation=explanation)

    def true_false(self, key, subject, prompt, level, question, detail, correct, explanation=None):
        self.add(key, subject, "true_false", prompt, level, question, detail=detail,
                 options=["#true", "#false"], correct_index=0 if correct else 1, explanation=explanation)

    def slider(self, key, subject, prompt, level, question, year, detail=None, explanation=None):
        rng = self.rng(key + "|s")
        if year >= 1800:
            low, high = 1750 + rng.randrange(0, 40), 2025
        else:
            span = 260 + rng.randrange(0, 120)
            low = max(1000, (year - rng.randrange(80, span)) // 10 * 10)
            high = min(2025, low + 2 * span)
        if not (low < year < high):
            low, high = min(low, year - 50), max(high, min(2025, year + 50))
        if year >= high:
            high = year + 1
        self.add(key, subject, "slider", prompt, level, question, detail=detail,
                 slider=(low, high, 1, year), explanation=explanation)

    def add(self, key, subject, kind, prompt, level, question, detail=None, options=None, correct_index=None,
            image=None, credit=None, slider=None, explanation=None):
        qid = f"{self.lang}:{subject}:{prompt}:{key}"
        qid = qid if len(qid) <= 120 else qid[:100] + hashlib.sha1(qid.encode()).hexdigest()[:12]
        if qid in self.ids or question is None:
            return
        if foreign(self.lang, prompt, [question, detail] + list(options or [])):
            return
        if explanation and self.lang.startswith("zh"):
            # Chinese punctuation is full width: "惆悵：…", "悵惘、憂傷".
            explanation = re.sub(r"(?<=[\u4e00-\u9fff」』》”]): ", "：", explanation)
            explanation = re.sub(r"(?<=[\u4e00-\u9fff]), (?=[\u4e00-\u9fff])", "、", explanation)
        self.ids.add(qid)
        self.rows.append(dict(id=qid, lang=self.lang, level=max(1, min(8, level)), kind=kind, subject=subject,
                              prompt=prompt, question=question, detail=detail, options=options,
                              correct_index=correct_index, image_url=f"asset:{image}" if image else None,
                              image_credit=credit, slider=slider, explanation=explanation))


def build(lang):
    pool = Pool(lang)
    words = load("words.json" if lang == "en" else f"words_{lang}.json")
    lessons = load(f"lessons_{lang}.json")
    expressions = load(f"expressions_{lang}.json")

    lemmas = [w["lemma"] for w in words]
    definitions = [clean(w["definition"]) for w in words if w.get("definition")]

    def word_level(w, bump=0):
        return 1 + 2 * (int(w.get("level", 2)) - 1) + 1 + bump  # 2, 4, 6 (+ bump)

    def same_pos(w):
        return [x for x in words if x is not w and x.get("part_of_speech") == w.get("part_of_speech")]

    for w in words:
        lemma, definition = w["lemma"], clean(w.get("definition"))
        explain = f"{lemma}: {definition}" if definition else None
        if not definition:
            continue
        others = same_pos(w) or [x for x in words if x is not w]
        other_defs = [clean(x["definition"]) for x in others if x.get("definition")]
        pool.choice(lemma, "meanings", "word_meaning", word_level(w), lemma, definition,
                    other_defs + definitions, explanation=explain)
        pool.choice(lemma, "meanings", "word_from_definition", word_level(w, 1), definition, lemma,
                    [x["lemma"] for x in others] + lemmas, explanation=explain)
        rng = pool.rng(lemma + "|tf")
        if rng.random() < 0.5:
            pool.true_false(lemma, "meanings", "word_meaning_tf", word_level(w, -1), lemma, definition, True, explain)
        else:
            wrong = rng.choice(other_defs or definitions)
            if wrong != definition:
                pool.true_false(lemma, "meanings", "word_meaning_tf", word_level(w, -1), lemma, wrong, False, explain)

        synonyms = [s for s in w.get("synonyms") or [] if s and s.casefold() != lemma.casefold()]
        if synonyms:
            other_syn = [s for x in others for s in (x.get("synonyms") or [])[:2]]
            other_syn += [x["lemma"] for x in others]
            pool.choice(lemma, "synonyms", "word_synonym", word_level(w), lemma, synonyms[0], other_syn,
                        explanation=f"{lemma} ≈ {', '.join(synonyms[:3])}")
            if len(synonyms) > 1:
                pool.choice(lemma + "#2", "synonyms", "word_synonym", word_level(w, 1), lemma, synonyms[1], other_syn,
                            explanation=f"{lemma} ≈ {', '.join(synonyms[:3])}")
            rng = pool.rng(lemma + "|stf")
            fake = rng.choice(other_syn) if other_syn else None
            if rng.random() < 0.5 or not fake:
                pool.true_false(lemma, "synonyms", "word_synonym_tf", word_level(w, -1), lemma, synonyms[0], True,
                                f"{lemma} ≈ {', '.join(synonyms[:3])}")
            elif fake.casefold() not in {s.casefold() for s in synonyms}:
                pool.true_false(lemma, "synonyms", "word_synonym_tf", word_level(w, -1), lemma, fake, False,
                                f"{lemma} ≈ {', '.join(synonyms[:3])}")

        example = clean(w.get("example"))
        if example and re.search(re.escape(lemma), example, re.I) and lang not in UNSPACED:
            blanked = re.sub(re.escape(lemma), "＿＿＿", example, count=1, flags=re.I)
            pool.choice(lemma, "synonyms", "word_blank", word_level(w), blanked, lemma,
                        [x["lemma"] for x in others] + lemmas, explanation=example)

        origin = clean(w.get("origin"))
        if origin:
            masked = re.sub(re.escape(lemma), "＿＿＿", origin, flags=re.I)
            pool.choice(lemma, "origins", "word_origin", word_level(w, 1), masked, lemma,
                        [x["lemma"] for x in others] + lemmas, explanation=f"{lemma}: {origin}")

    # The words' literary quotes: who wrote this line?
    quoted = [(w, clean(w.get("quote")), source_author(w.get("quote_source"))) for w in words]
    quoted = [(w, q, a) for w, q, a in quoted if q and a and len(q) <= 260]
    authors = sorted({a for _, _, a in quoted})
    for w, quote, author in quoted:
        pool.choice(w["lemma"], "quotes", "quote_author", 3 + int(w.get("level", 2)), quote, author, authors,
                    explanation=clean(w.get("quote_source")))

    # Word lessons with a picture: which word does it tell the story of?
    word_lessons = [l for l in lessons if l.get("kind") == "word" and has_picture(l.get("cover"))]
    titles = [l["title"] for l in word_lessons]
    for l in word_lessons:
        credit = next((clean(s.get("caption")) for s in l.get("steps", []) if s.get("type") == "image"), None)
        pool.choice(l["id"], "origins", "word_picture", 5, "", l["title"], titles + lemmas,
                    kind="portrait", image=l["cover"], credit=credit, explanation=clean(l.get("hook")))

    # Speeches.
    speeches = []
    for l in lessons:
        if l.get("kind") != "speech":
            continue
        who, year = split_hand(l.get("hand", ""))
        speeches.append((l, clean(l["title"]), who, year))
    speakers = sorted({who for _, _, who, _ in speeches if who})
    speech_titles = [t for _, t, _, _ in speeches]
    for l, title, who, year in speeches:
        hand = setting(l)
        if year:
            pool.slider(l["id"], "speeches", "speech_year", 4, title, year, detail=who, explanation=hand)
            # A second date question, on the quote of the speech.
            line = first_quote(l)
            if line and len(line) <= 200:
                pool.slider(l["id"] + "#q", "speeches", "speech_line_year", 5, line, year, detail=who, explanation=hand)
        if who:
            pool.choice(l["id"], "speeches", "speech_speaker", 3, title, who, speakers, explanation=hand)
            line = first_quote(l)
            if line and len(line) <= 220:
                pool.choice(l["id"] + "#line", "speeches", "speech_line_speaker", 4, line, who, speakers,
                            explanation=hand)
        cover = l.get("cover") or ""
        if has_picture(cover):
            credit = next((clean(s.get("caption")) for s in l.get("steps", []) if s.get("type") == "image"), None)
            pool.choice(l["id"], "speeches", "speech_picture", 4, "", title, speech_titles, kind="portrait",
                        image=cover, credit=credit, explanation=hand)
        if year and who:
            rng = pool.rng(l["id"] + "|tf")
            shown = year if rng.random() < 0.5 else year + rng.choice([-40, -25, -12, 12, 25, 40])
            pool.true_false(l["id"], "speeches", "speech_year_tf", 3, title, f"{who} · {shown}", shown == year, hand)

    # Quote lessons.
    quote_lessons = []
    for l in lessons:
        if l.get("kind") != "quote":
            continue
        who, year = split_hand(l.get("hand", ""))
        text = first_quote(l) or clean(l["title"])
        quote_lessons.append((l, text, who, year))
    quote_authors = sorted({who for _, _, who, _ in quote_lessons if who} | set(authors) | set(speakers))
    for l, text, who, year in quote_lessons:
        hand = setting(l)
        if who:
            pool.choice(l["id"], "quotes", "quote_author", 3, text, who, quote_authors, explanation=hand)
            rng = pool.rng(l["id"] + "|tf")
            shown = who if rng.random() < 0.5 else rng.choice([a for a in quote_authors if a != who] or [who])
            pool.true_false(l["id"], "quotes", "quote_author_tf", 2, text, shown, shown == who, hand)
        if year:
            pool.slider(l["id"], "quotes", "quote_year", 5, text, year, detail=who, explanation=hand)
        tokens = text.split(" ")
        if lang not in UNSPACED and len(tokens) >= 3:
            last = tokens[-1].strip(".,;:!?…»”\"'")
            if len(last) >= 3:
                start = text.rfind(last)
                blanked = text[:start] + "＿＿＿" + text[start + len(last):]
                fillers = [t.strip(".,;:!?…«»“”\"'") for _, q, _, _ in quote_lessons for t in q.split(" ")[-2:]]
                fillers += [x["lemma"] for x in words if " " not in x["lemma"]]
                pool.choice(l["id"], "quotes", "quote_complete", 4, blanked, last,
                            [f for f in fillers if len(f) >= 3], detail=who, explanation=hand)

    # Expressions.
    meanings = [clean(e["meaning"]) for e in expressions if e.get("meaning")]
    names = [clean(e["expression"]) for e in expressions]
    for e in expressions:
        name, meaning = clean(e["expression"]), clean(e.get("meaning"))
        if not meaning:
            continue
        level = 2 + 2 * (int(e.get("level", 2)) - 1)
        pool.choice(e["id"], "expressions", "expression_meaning", level, name, meaning, meanings,
                    explanation=f"{name}: {meaning}")
        pool.choice(e["id"], "expressions", "expression_from_meaning", level + 1, meaning, name, names,
                    explanation=f"{name}: {meaning}")
        rng = pool.rng(e["id"] + "|tf")
        if rng.random() < 0.5:
            pool.true_false(e["id"], "expressions", "expression_meaning_tf", level - 1, name, meaning, True,
                            f"{name}: {meaning}")
        else:
            wrong = rng.choice([m for m in meanings if m != meaning] or [meaning])
            pool.true_false(e["id"], "expressions", "expression_meaning_tf", level - 1, name, wrong, wrong == meaning,
                            f"{name}: {meaning}")
        hook = clean(e.get("hook"))
        if hook and not gives_away(name, hook):
            pool.choice(e["id"] + "#hook", "expressions", "expression_story", level + 1, hook, name, names,
                        explanation=f"{name}: {meaning}")
    return build_exercises(pool, lang, words, lessons, expressions)


# MARK: - The Practice exercises as duel questions

QUOTE_PAIRS = {"fr": ("« ", " »"), "de": ("„", "“"), "ja": ("「", "」"), "zh-Hant": ("「", "」"), "pl": ("„", "”"), "cs": ("„", "“"),
               "sk": ("„", "“"), "sl": ("»", "«"), "hr": ("„", "“"), "et": ("„", "”"), "lv": ("„", "”"), "lt": ("„", "“"), "bg": ("„", "“"),
               "hu": ("„", "”"), "ro": ("„", "”"),
               "ru": ("«", "»"), "el": ("«", "»"), "es": ("«", "»"), "pt-PT": ("«", "»"), "it": ("«", "»"),
               "nb": ("«", "»"), "da": ("»", "«"), "sv": ("”", "”"), "fi": ("”", "”"), "tr": ("“", "”"),
               "ar": ("«", "»"), "he": ("„", "”")}

BLANK = "＿＿＿"


def wrap(lang, text):
    left, right = QUOTE_PAIRS.get(lang, ("“", "”"))
    return f"{left}{text}{right}"


def find(lang, needle, text):
    """Where `needle` stands in `text` as a whole word (anywhere where words are not spaced), or None."""
    if not needle or not text:
        return None
    if lang in UNSPACED:
        i = text.find(needle)
        return (i, i + len(needle)) if i >= 0 else None
    m = re.search(r"(?<!\w)" + re.escape(needle) + r"(?!\w)", text, re.I)
    return (m.start(), m.end()) if m else None


def swap(lang, text, needle, replacement):
    span = find(lang, needle, text)
    if not span:
        return None
    return text[:span[0]] + replacement + text[span[1]:]


def clauses(text):
    """What stands between two punctuation marks of a Chinese line."""
    return [p for p in re.split(r"[，。；：！？、…—,.;:!?「」『』“”‘’《》\s]+", text) if p]


def pieces(lang, text):
    """What can fill the gap of a line: its words, or its clauses in Chinese."""
    if lang in UNSPACED and lang != "ja":
        return [p for p in clauses(text) if len(p) <= 12]
    return [t.strip(".,;:!?…«»“”„\"'") for t in text.split()]


def gap_word(lang, text, rng, skip_last=False):
    """A word worth hiding in a line: one of its longest, never a name, rarely the last.
    In Chinese, one of its clauses: "三人行，＿＿＿"."""
    if lang == "ja":
        return None
    if lang in UNSPACED:
        parts = clauses(text)
        parts = [p for p in (parts[1:] if len(parts) > 1 else []) if 2 <= len(p) <= 12 and text.count(p) == 1]
        return rng.choice(parts) if parts else None
    tokens = [t.strip(".,;:!?…«»“”„\"'()[]—–-") for t in text.split()]
    if skip_last and len(tokens) > 3:
        tokens = tokens[:-1]
    words = [t for t in tokens if len(t) >= 5 and not t[:1].isupper() and not any(c.isdigit() for c in t)]
    if not words:
        return None
    words.sort(key=len, reverse=True)
    return rng.choice(words[:3])


def build_exercises(pool, lang, words, lessons, expressions):
    lemmas = [w["lemma"] for w in words]

    def word_level(w, bump=0):
        return 1 + 2 * (int(w.get("level", 2)) - 1) + 1 + bump

    def same_pos(w):
        return [x for x in words if x is not w and x.get("part_of_speech") == w.get("part_of_speech")] \
            or [x for x in words if x is not w]

    for w in words:
        lemma = w["lemma"]
        synonyms = [s for s in w.get("synonyms") or [] if s and s.casefold() != lemma.casefold()]
        others = same_pos(w)
        other_lemmas = [x["lemma"] for x in others]
        close = {s.casefold() for s in synonyms} | {lemma.casefold()}
        example = clean(w.get("example"))
        explain = f"{lemma}: {clean(w.get('definition'))}" if w.get("definition") else None

        # Odd one out: the word, two of its synonyms and a stranger.
        if len(synonyms) >= 2:
            rng = pool.rng(lemma + "|odd")
            strangers = [x for x in other_lemmas if x.casefold() not in close
                         and not any(x.casefold() == s.casefold() for o in others if o["lemma"] == lemma
                                     for s in o.get("synonyms") or [])]
            if strangers:
                intruder = rng.choice(strangers)
                pool.choice(lemma, "w_odd", "odd_one", word_level(w, 1), "", intruder,
                            [lemma, synonyms[0], synonyms[1]],
                            explanation=f"{lemma} ≈ {', '.join(synonyms[:2])} · {intruder}")

        # Say it better: the word's sentence with a plainer word in its place.
        if synonyms and example:
            plain = synonyms[-1]
            sentence = swap(lang, example, lemma, wrap(lang, plain))
            if sentence:
                pool.choice(lemma, "w_better", "say_better", word_level(w, 1), sentence, lemma,
                            other_lemmas + lemmas, explanation=example)

        # Well used? The word in its own sentence, or slipped into another word's.
        if example:
            rng = pool.rng(lemma + "|used")
            marked = wrap(lang, lemma)
            right = swap(lang, example, lemma, marked)
            wrong = None
            if rng.random() < 0.5:
                for o in rng.sample(others, min(len(others), 8)):
                    wrong = swap(lang, clean(o.get("example")), o["lemma"], marked)
                    if wrong:
                        break
            if wrong:
                pool.add(lemma, "w_used", "true_false", "well_used", word_level(w), wrong,
                         options=["#well_used", "#misused"], correct_index=1, explanation=explain)
            elif right:
                pool.add(lemma, "w_used", "true_false", "well_used", word_level(w, -1), right,
                         options=["#well_used", "#misused"], correct_index=0, explanation=explain)

        # Pairs: which two words go together?
        if synonyms:
            rng = pool.rng(lemma + "|pair")
            fakes = []
            for o in rng.sample(others, min(len(others), 12)):
                o_syn = [s for s in o.get("synonyms") or [] if s]
                if not o_syn:
                    continue
                partner = rng.choice([x for x in words if x is not o and x is not w and x.get("synonyms")] or [w])
                fake_syn = (partner.get("synonyms") or [""])[0]
                if fake_syn and fake_syn.casefold() not in {s.casefold() for s in o_syn} \
                        and fake_syn.casefold() != o["lemma"].casefold():
                    fakes.append(f"{o['lemma']} — {fake_syn}")
            pool.choice(lemma, "w_pairs", "word_pair", word_level(w), "", f"{lemma} — {synonyms[0]}", fakes,
                        explanation=f"{lemma} ≈ {', '.join(synonyms[:3])}")

        # A line of literature with the word missing (q_lit) and "did they write it?" (q_tf).
        quote, author = clean(w.get("quote")), source_author(w.get("quote_source"))
        if quote and author and len(quote) <= 260:
            blanked = swap(lang, quote, lemma, BLANK)
            if blanked:
                pool.choice(lemma, "q_lit", "quote_word", word_level(w, 1), blanked, lemma,
                            other_lemmas + lemmas, detail=author, explanation=clean(w.get("quote_source")))

    quoted = [(w, clean(w.get("quote")), source_author(w.get("quote_source"))) for w in words]
    quoted = [(w, q, a) for w, q, a in quoted if q and a and len(q) <= 220]
    authors = sorted({a for _, _, a in quoted})
    for w, quote, author in quoted:
        rng = pool.rng(w["lemma"] + "|qtf")
        shown = author if rng.random() < 0.5 else rng.choice([a for a in authors if a != author] or [author])
        pool.true_false(w["lemma"], "q_tf", "quote_author_tf", 3 + int(w.get("level", 2)), quote, shown,
                        shown == author, clean(w.get("quote_source")))

    # Quote lessons: a word missing inside the line (a clause in Chinese, among other clauses).
    by_clause = lang in UNSPACED and lang != "ja"
    shortest = 4 if by_clause else 5
    quote_lessons = [(l, first_quote(l) or clean(l["title"]), split_hand(l.get("hand", ""))[0])
                     for l in lessons if l.get("kind") == "quote"]
    fillers = [t for _, q, _ in quote_lessons for t in pieces(lang, q)]
    fillers = [f for f in fillers if len(f) >= shortest] + [x for x in lemmas if " " not in x and not by_clause]
    for l, text, who in quote_lessons:
        rng = pool.rng(l["id"] + "|gap")
        word = gap_word(lang, text, rng, skip_last=True)
        blanked = swap(lang, text, word, BLANK) if word else None
        if blanked:
            pool.choice(l["id"], "q_gap", "quote_gap", 4, blanked, word, fillers, detail=who,
                        explanation=clean(l.get("hand")))

    # Speeches: the missing word, which speech a line belongs to, true or false on the speaker.
    speeches = []
    for l in lessons:
        if l.get("kind") == "speech":
            who, year = split_hand(l.get("hand", ""))
            speeches.append((l, clean(l["title"]), who, first_quote(l)))
    titles = [t for _, t, _, _ in speeches]
    speakers = sorted({who for _, _, who, _ in speeches if who})
    words_in_lines = [t for *_, line in speeches if line for t in pieces(lang, line)]
    words_in_lines = [x for x in words_in_lines if len(x) >= shortest] + [x for x in lemmas if " " not in x and not by_clause]
    for l, title, who, line in speeches:
        hand = setting(l)
        if not line or len(line) > 220:
            continue
        rng = pool.rng(l["id"] + "|sgap")
        word = gap_word(lang, line, rng, skip_last=True)
        blanked = swap(lang, line, word, BLANK) if word else None
        if blanked:
            pool.choice(l["id"], "s_gap", "speech_complete", 4, blanked, word, words_in_lines, detail=who,
                        explanation=hand)
        bare_line, bare_title = clean(line).casefold().rstrip(".!?…"), title.casefold().rstrip(".!?…")
        if bare_title not in bare_line and bare_line not in bare_title:
            pool.choice(l["id"], "s_title", "speech_line_title", 4, line, title, titles, explanation=hand)
        if who:
            shown = who if rng.random() < 0.5 else rng.choice([s for s in speakers if s != who] or [who])
            pool.true_false(l["id"], "s_tf", "speech_line_speaker_tf", 3, line, shown, shown == who, hand)

    # Expressions: the missing word, their era, the story they come from.
    names = [clean(e["expression"]) for e in expressions]
    eras = sorted({clean(e.get("era")) for e in expressions if e.get("era")})
    expr_words = [t.strip(".,;:!?…«»“”„\"'") for n in names for t in n.split()]
    expr_words = [x for x in expr_words if len(x) >= 4]
    for e in expressions:
        name, meaning = clean(e["expression"]), clean(e.get("meaning"))
        level = 2 + 2 * (int(e.get("level", 2)) - 1)
        explain = f"{name}: {meaning}" if meaning else name
        rng = pool.rng(e["id"] + "|egap")
        tokens = [t.strip(".,;:!?…«»“”„\"'") for t in name.split()]
        candidates = [t for t in tokens if len(t) >= 4]
        if lang not in UNSPACED and len(tokens) >= 3 and candidates:
            word = rng.choice(sorted(candidates, key=len, reverse=True)[:2])
            blanked = swap(lang, name, word, BLANK)
            if blanked:
                pool.choice(e["id"], "e_gap", "expression_complete", level + 1, blanked, word,
                            [x for x in expr_words if x.casefold() != word.casefold()], explanation=explain)
        era = clean(e.get("era"))
        if era and len(eras) >= 4:
            pool.choice(e["id"], "e_era", "expression_era", level + 2, name, era, eras, explanation=explain)
        story = e.get("story") or []
        if story:
            text = clean(story[0].get("text"))
            if text and len(text) <= 240 and not gives_away(name, text):
                pool.choice(e["id"], "e_origin", "expression_origin", level + 2, text, name, names,
                            explanation=explain)
    return pool


EXERCISE_SUBJECTS = ("w_", "e_", "q_", "s_")
DATA = ROOT / "supabase" / "duel_data"


def upload_files(pools, everything):
    """Upsert-only chunks of 250 rows, one language after the other (nothing is deleted)."""
    DATA.mkdir(parents=True, exist_ok=True)
    written = []
    for _, pool in pools:
        rows = [r for r in pool.rows if everything or r["subject"].startswith(EXERCISE_SUBJECTS)]
        code = pool.lang.replace("-", "_").lower()
        for old in DATA.glob(f"{code}_[0-9][0-9].sql"):
            old.unlink()
        for n, start in enumerate(range(0, len(rows), 250)):
            chunk = Pool(pool.lang)
            chunk.rows = rows[start:start + 250]
            body = pool_sql(chunk).split("\n")
            # pool_sql opens with a reset of the language: not for an upsert-only upload.
            body = [b if not b.startswith("-- Rows that left") else "-- Upsert only: nothing is switched off."
                    for b in body if not b.startswith("UPDATE public.duel_questions SET active = false")]
            name = f"{code}_{n:02d}.sql"
            (DATA / name).write_text("\n".join(body) + "\n")
            written.append((name, len(chunk.rows)))
    return written


def pool_sql(pool):
    cols = ("id, lang, level, kind, subject, prompt, question, detail, options, correct_index, image_url, "
            "image_credit, slider_min, slider_max, slider_step, correct_value, explanation, active")
    lines = [f"-- Duel questions in {pool.lang}: {len(pool.rows)} rows.",
             "-- Generated by scripts/duel_questions.py from Bovary's words, lessons and expressions.",
             "-- Rows that left the content are switched off, the others refreshed.", "",
             f"UPDATE public.duel_questions SET active = false WHERE lang = {sql(pool.lang)};", ""]
    for start in range(0, len(pool.rows), 200):
        chunk = pool.rows[start:start + 200]
        values = []
        for r in chunk:
            s = r["slider"] or (None, None, None, None)
            values.append("  (" + ", ".join(sql(v) for v in (
                r["id"], r["lang"], r["level"], r["kind"], r["subject"], r["prompt"], r["question"], r["detail"],
                r["options"], r["correct_index"], r["image_url"], r["image_credit"], s[0], s[1], s[2], s[3],
                r["explanation"], True)) + ")")
        lines.append(f"INSERT INTO public.duel_questions ({cols}) VALUES")
        lines.append(",\n".join(values))
        lines.append("ON CONFLICT (id) DO UPDATE SET level = EXCLUDED.level, kind = EXCLUDED.kind, "
                     "subject = EXCLUDED.subject, prompt = EXCLUDED.prompt, question = EXCLUDED.question, "
                     "detail = EXCLUDED.detail, options = EXCLUDED.options, correct_index = EXCLUDED.correct_index, "
                     "image_url = EXCLUDED.image_url, image_credit = EXCLUDED.image_credit, "
                     "slider_min = EXCLUDED.slider_min, slider_max = EXCLUDED.slider_max, "
                     "slider_step = EXCLUDED.slider_step, correct_value = EXCLUDED.correct_value, "
                     "explanation = EXCLUDED.explanation, active = true;")
        lines.append("")
    return "\n".join(lines)


def check(pool):
    """The server needs, per language: six subjects of 5+, and enough of each kind for a match."""
    from collections import Counter
    subjects = Counter(r["subject"] for r in pool.rows)
    kinds = Counter(r["kind"] for r in pool.rows)
    problems = [f"subject {s}: {n}" for s, n in subjects.items()
                if n < 15 and not s.startswith(EXERCISE_SUBJECTS)]
    if len(subjects) < 6:
        problems.append(f"only {len(subjects)} subjects")
    for kind, need in (("mcq", 5), ("true_false", 3), ("portrait", 1), ("slider", 2)):
        if kinds[kind] < need * 4:
            problems.append(f"{kind}: {kinds[kind]}")
    return subjects, kinds, problems


THEMES = {"words": ("meanings", "synonyms", "origins", "w_"), "expressions": ("expressions", "e_"),
          "quotes": ("quotes", "q_"), "speeches": ("speeches", "s_")}


def theme_of(subject):
    for theme, keys in THEMES.items():
        if subject in keys or any(k.endswith("_") and subject.startswith(k) for k in keys):
            return theme
    return None


def theme_check(pool):
    """A themed duel needs, per theme: 20+ questions and 3+ subjects of 5+ (the server pads)."""
    from collections import Counter, defaultdict
    by_theme = defaultdict(Counter)
    for r in pool.rows:
        by_theme[theme_of(r["subject"])][r["subject"]] += 1
    out, problems = [], []
    for theme in THEMES:
        subjects = by_theme[theme]
        full = [s for s, n in subjects.items() if n >= 5]
        out.append(f"{theme}={sum(subjects.values())}/{len(full)}")
        if sum(subjects.values()) < 20 or len(full) < 3:
            problems.append(theme)
    return " ".join(out), problems


def main():
    stats_only = "--stats" in sys.argv
    upload = "--upload" in sys.argv
    failed = False
    pools = []
    only = [a.split("=", 1)[1] for a in sys.argv if a.startswith("--only=")]
    if only and not (stats_only or upload):
        sys.exit("--only goes with --upload or --stats.")
    for index, lang in enumerate(LANGS):
        if only and lang not in only:
            continue
        pool = build(lang)
        subjects, kinds, problems = check(pool)
        print(f"{lang:6} {len(pool.rows):5}  " + " ".join(f"{k}={v}" for k, v in sorted(subjects.items()))
              + "  | " + " ".join(f"{k}={v}" for k, v in sorted(kinds.items()))
              + (f"  !! {problems}" if problems else ""))
        themes, weak = theme_check(pool)
        print(f"       themes {themes}" + (f"  (thin: {weak})" if weak else ""))
        failed |= bool(problems)
        pools.append((index, pool))
    if stats_only:
        return
    if upload:
        written = upload_files(pools, "--all" in sys.argv)
        print(f"Wrote {len(written)} files, {sum(n for _, n in written)} rows, in supabase/duel_data/.")
        return
    if failed:
        sys.exit("Some languages lack questions: nothing written.")
    for old in MIGRATIONS.glob(f"{POOL_PREFIX}*_duel_questions_*.sql"):
        old.unlink()
    (MIGRATIONS / SEED_FILE).write_text(seed_sql())
    for index, pool in pools:
        (MIGRATIONS / f"{POOL_PREFIX}{index:02d}_duel_questions_{pool.lang.replace('-', '_').lower()}.sql").write_text(pool_sql(pool))
    print(f"Wrote {SEED_FILE} and {len(pools)} question files.")


if __name__ == "__main__":
    main()
