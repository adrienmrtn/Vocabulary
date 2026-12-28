#!/usr/bin/env python3
"""Marks, in the widget's words, those that have an illustrated lesson.

The word of the day is always one of them, so that a tap on the widget opens a
lesson. Run it after the lessons or the words change:

    python3 content/mark_widget_lessons.py
"""
import glob
import json
import os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")


def main():
    for path in sorted(glob.glob(os.path.join(ROOT, "BovaryWidget", "words*.json"))):
        name = os.path.basename(path)[:-5]
        lang = name[6:] or "en"
        with open(os.path.join(ROOT, "Bovary", f"lessons_{lang}.json"), encoding="utf-8") as handle:
            told = {item["id"] for item in json.load(handle) if item["kind"] == "word" and item["steps"]}
        with open(path, encoding="utf-8") as handle:
            words = json.load(handle)
        with open(os.path.join(ROOT, "Bovary", f"{name}.json"), encoding="utf-8") as handle:
            order = [item["lemma"] for item in json.load(handle)]
        assert [word["lemma"] for word in words] == order, f"{name}: not in the app's order"
        for word in words:
            word.pop("lesson", None)
            if word["lemma"] in told:
                word["lesson"] = True
        with open(path, "w", encoding="utf-8") as handle:
            json.dump(words, handle, ensure_ascii=False, separators=(",", ":"))
        print(f"{lang}: {sum('lesson' in word for word in words)} of {len(words)}")


if __name__ == "__main__":
    main()
