"""Write the widget's slim word list from the app's catalogue of a language.

Usage:
    python3 scripts/widget_words.py zh-Hans ko

Reads Bovary/words_<code>.json and writes BovaryWidget/words_<code>.json with
only the lemma, the part of speech and the definition, in the same order, so the
widget and the app pick the same word of the day.
"""

import json
import sys

for code in sys.argv[1:]:
    with open(f"Bovary/words_{code}.json", encoding="utf-8") as f:
        words = json.load(f)
    slim = [{"lemma": w["lemma"], "part_of_speech": w["part_of_speech"], "definition": w["definition"]}
            for w in words]
    with open(f"BovaryWidget/words_{code}.json", "w", encoding="utf-8") as f:
        json.dump(slim, f, ensure_ascii=False, separators=(",", ":"))
    print(code, len(slim))
