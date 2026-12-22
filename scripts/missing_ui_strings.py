"""Lists the interface texts in the Swift code that strings_<code>.json does not have.

    python3 scripts/missing_ui_strings.py            # counts per language, and the suspects for French
    python3 scripts/missing_ui_strings.py --tr       # only the literals passed straight to tr(...)

A literal passed to tr() is certain. The others (titles handed to a view that
calls tr() itself, options, names of ranks) are suspects, to be read by hand.
"""
import glob, json, re, sys
STR = r'"((?:[^"\\\n]|\\.)*)"'
def unescape(s):
    s = re.sub(r'\\u\{([0-9A-Fa-f]+)\}', lambda m: chr(int(m[1], 16)), s)
    return s.replace('\\"', '"').replace('\\n', '\n').replace('\\\\', '\\')
def literals():
    sure, maybe = {}, {}
    for f in sorted(glob.glob('Bovary/**/*.swift', recursive=True)):
        src = open(f).read()
        src = '\n'.join('' if re.match(r'\s*//', l) else l for l in src.split('\n'))
        src = re.sub(r'"\s*\n?\s*\+\s*\n?\s*"', '', src)
        for m in re.finditer(r'\btr\(', src):
            depth, i, ins = 1, m.end(), False
            while depth and i < len(src):
                c = src[i]
                if c == '\\' and ins: i += 2; continue
                if c == '"': ins = not ins
                elif not ins: depth += (c == '(') - (c == ')')
                i += 1
            for s in re.findall(STR, src[m.end():i]):
                if '\\(' not in s: sure.setdefault(unescape(s), f)
        for s in re.findall(STR, src):
            if '\\(' not in s: maybe.setdefault(unescape(s), f)
    return sure, maybe
if __name__ == '__main__':
    sure, maybe = literals()
    fr = json.load(open('Bovary/strings_fr.json'))
    word = lambda s: re.search(r'[A-Za-z]{2}', s)
    a = {k: f for k, f in sure.items() if k not in fr and word(k)}
    b = {k: f for k, f in maybe.items() if k not in fr and k not in a and word(k)
         and (re.match(r"[A-Z][a-z']+( |$)", k) or ' ' in k)}
    print('IN tr():', len(a))
    for k, f in a.items(): print('  ', f.split('/')[-1], repr(k))
    if '--tr' not in sys.argv:
        print('SUSPECTS:', len(b))
        for k, f in b.items(): print('  ', f.split('/')[-1], repr(k))
