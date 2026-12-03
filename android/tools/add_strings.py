#!/usr/bin/env python3
"""Adds texts to the 24 translation files the iOS and Android apps share.

Usage: add_strings.py new_strings.json
The file maps each English key to its translations by language code, e.g.
{"OK": {"fr": "OK", "de": "OK", ...}}. Every language must be given. The files
keep their format: sorted keys, one space of indent, no final newline.
"""
import glob
import json
import os
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "Bovary")


def main(path):
    new = json.load(open(path, encoding="utf-8"))
    files = sorted(glob.glob(os.path.join(ROOT, "strings_*.json")))
    codes = [os.path.basename(f)[len("strings_"):-len(".json")] for f in files]
    for key, texts in new.items():
        missing = [code for code in codes if code not in texts]
        if missing:
            sys.exit(f"{key!r} has no text for {', '.join(missing)}")
        if key.count("%@") and any(t.count("%@") != key.count("%@") for t in texts.values()):
            sys.exit(f"{key!r}: a translation has a different number of %@")
    for file, code in zip(files, codes):
        table = json.load(open(file, encoding="utf-8"))
        for key, texts in new.items():
            table[key] = texts[code]
        with open(file, "w", encoding="utf-8") as out:
            out.write(json.dumps(table, ensure_ascii=False, indent=1, sort_keys=True))
    print(f"{len(new)} keys written to {len(files)} files")


if __name__ == "__main__":
    main(sys.argv[1])
