# usage: python3 needs.py lang1 lang2 ... -> prints JSON {lang: [ids needing translation]}
import json,glob,sys
S=json.load(open('Bovary/speech_originals.json'))
out={}
for L in sys.argv[1:]:
    d=json.load(open(f'Bovary/lessons_{L}.json')); items=d if isinstance(d,list) else d.get('lessons',[])
    ids=[]
    for x in items:
        if x.get('kind')!='speech': continue
        s=S.get(x['id'])
        if not s or s['lang'] in (L,L[:2]): continue
        tr=s.get('translations') or {}
        if L in tr or any(k.startswith(L[:2]) for k in tr): continue
        ids.append(x['id'])
    out[L]=ids
print(json.dumps(out))
