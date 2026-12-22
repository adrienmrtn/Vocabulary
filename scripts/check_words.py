"""Checks the bundled words of a language: python3 scripts/check_words.py ko ja (all when none is given).
Same fields everywhere, no word twice, known topics and levels, texts that are not empty."""
import collections
import glob
import json
import re
import sys

FIELDS = ["lemma", "level", "part_of_speech", "ipa", "definition", "example", "synonyms", "origin",
          "quote", "quote_source", "topics"]
TOPICS = {"character", "literature", "society", "emotions", "debate", "persuasion", "business", "nature",
          "science", "travel"}
langs = sys.argv[1:] or sorted(f[len("Bovary/words_"):-5] for f in glob.glob("Bovary/words_*.json"))
failed = False
for lang in langs:
    words = json.load(open(f"Bovary/words_{lang}.json", encoding="utf-8"))
    problems, seen = [], collections.Counter(w["lemma"].casefold() for w in words)
    problems += [f"twice: {k}" for k, n in seen.items() if n > 1]
    for w in words:
        extra = set(w) - set(FIELDS)
        missing = {"lemma", "level", "part_of_speech", "definition", "example", "topics"} - set(w)
        if extra or missing:
            problems.append(f"{w['lemma']}: fields {sorted(extra)} {sorted(missing)}")
            continue
        if w["level"] not in (1, 2, 3):
            problems.append(f"{w['lemma']}: level {w['level']}")
        if not w["topics"] or set(w["topics"]) - TOPICS:
            problems.append(f"{w['lemma']}: topics {w['topics']}")
        for key in ("definition", "example", "part_of_speech"):
            if not w[key].strip():
                problems.append(f"{w['lemma']}: empty {key}")
        if w["lemma"].casefold() in [s.casefold() for s in w.get("synonyms", [])]:
            problems.append(f"{w['lemma']}: its own synonym")
    for text, n in collections.Counter(w["example"] for w in words).items():
        if n > 1:
            problems.append(f"same example twice: {text[:50]}")
    topics = collections.Counter(t for w in words for t in w["topics"])
    print(lang, len(words), dict(topics.most_common()))
    for p in problems[:20]:
        print("   ", p)
    failed |= bool(problems)
sys.exit(failed)
