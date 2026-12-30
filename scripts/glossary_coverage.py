"""Which lessons, expressions and questions have no underlined term to tap.

    python3 scripts/glossary_coverage.py                 # how many, per language
    python3 scripts/glossary_coverage.py --todo hr OUT   # writes the texts of those of a language to OUT
    python3 scripts/glossary_coverage.py --check hr      # the entries of glossary_hr.json themselves

Matches as the app does (`Glossary.matches`): whole words, case-sensitive, only
in the texts the app links (paragraphs, the scene of a context card, chapters,
the analysis of a speech).
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent / "Bovary"
CJK = {"ja", "zh-Hans", "zh-Hant"}


def read(name, code):
    path = ROOT / f"{name}_{code}.json"
    return json.loads(path.read_text(encoding="utf-8")) if path.exists() else []


def plain(text):
    """The text as it is shown: without its marks (**bold**, *italics*, ==light==)."""
    return re.sub(r"\*\*|==|\*", "", text or "")


def finder(code, terms):
    if not terms:
        return re.compile(r"(?!)")
    body = "|".join(re.escape(t) for t in sorted(set(terms), key=len, reverse=True))
    if code in CJK:
        return re.compile(body)
    return re.compile(rf"(?<![^\W_])(?:{body})" + ("" if code == "ko" else r"(?![^\W_])"))


def items(code):
    """(kind, id, title, linked texts) of everything there is to read."""
    analysis = (read("speech_analysis", code) or {}).get("speeches", {})
    for lesson in read("lessons", code):
        texts = [s.get("text") for s in lesson["steps"] if s["type"] == "text"]
        texts.append((lesson.get("context") or {}).get("scene"))
        if lesson["kind"] == "speech":
            told = analysis.get(lesson["id"], {})
            texts += [told.get("before"), told.get("after")]
            texts += [d.get(k) for d in told.get("devices") or [] for k in ("what", "effect")]
        yield lesson["kind"], lesson["id"], lesson["title"], [plain(t) for t in texts if t]
    for idiom in read("expressions", code):
        yield "expression", idiom["id"], idiom["expression"], [plain(c["text"]) for c in idiom.get("story", [])]
    for item in read("curiosities", code):
        yield "question", item["id"], item["question"], [plain(c["text"]) for c in item.get("answer", [])]


def missing(code):
    rx = finder(code, [t for e in read("glossary", code) for t in e["terms"]])
    return [i for i in items(code) if not any(rx.search(t) for t in i[3])]


def check(code):
    entries, wrong = read("glossary", code), []
    seen, titles = {}, {}
    every = "\n".join(t for i in items(code) for t in i[3])
    demo = json.dumps([read("testwords", code), read("demoexpression", code)], ensure_ascii=False)
    for entry in entries:
        if entry["title"] in titles:
            wrong.append(f"title twice: {entry['title']}")
        titles[entry["title"]] = 1
        if not entry["terms"] or not 30 <= len(entry["text"]) <= 420 and code not in CJK | {"ko"}:
            wrong.append(f"length of {entry['title']}: {len(entry['text'])}")
        if re.search(r"\*|==", entry["text"]):
            wrong.append(f"marks in {entry['title']}")
        for term in entry["terms"]:
            if term in seen and seen[term] != entry["title"]:
                wrong.append(f"term twice: {term} ({seen[term]}, {entry['title']})")
            seen[term] = entry["title"]
        if not finder(code, entry["terms"]).search(every) and not finder(code, entry["terms"]).search(demo):
            wrong.append(f"never appears: {entry['title']} {entry['terms']}")
        if entry.get("image") and not (ROOT / "Assets.xcassets" / f"note_{entry['image']}.imageset").exists():
            wrong.append(f"no picture: {entry['image']}")
    return wrong


def codes():
    return sorted(p.stem.split("_", 1)[1] for p in ROOT.glob("lessons_*.json"))


if __name__ == "__main__":
    args = sys.argv[1:]
    if args[:1] == ["--todo"]:
        with open(args[2], "w", encoding="utf-8") as out:
            for kind, ident, title, texts in missing(args[1]):
                out.write(f"## {kind} {ident} | {title}\n" + "\n".join(texts) + "\n\n")
        print(len(missing(args[1])), "to do")
    elif args[:1] == ["--check"]:
        problems = check(args[1])
        print("\n".join(problems) or "no problem")
        print("without any term:", [i[1] for i in missing(args[1])][:40], len(missing(args[1])))
    else:
        for code in args or codes():
            left, total = {}, {}
            for i in items(code):
                total[i[0]] = total.get(i[0], 0) + 1
            for i in missing(code):
                left[i[0]] = left.get(i[0], 0) + 1
            print(f"{code:8}", "  ".join(f"{k} {left.get(k, 0)}/{n}" for k, n in total.items()))
