"""Taiwan reads zhuyin, not pinyin: chóuchàng -> ㄔㄡˊ ㄔㄤˋ. Run from bovmain after build.py; safe to run again."""
import json,re,unicodedata,sys
I=dict(zip('b p m f d t n l g k h j q x zh ch sh r z c s'.split(),'ㄅㄆㄇㄈㄉㄊㄋㄌㄍㄎㄏㄐㄑㄒㄓㄔㄕㄖㄗㄘㄙ'))
F=dict(x.split('=') for x in 'a=ㄚ o=ㄛ e=ㄜ ai=ㄞ ei=ㄟ ao=ㄠ ou=ㄡ an=ㄢ en=ㄣ ang=ㄤ eng=ㄥ er=ㄦ i=ㄧ ia=ㄧㄚ ie=ㄧㄝ iao=ㄧㄠ iu=ㄧㄡ ian=ㄧㄢ in=ㄧㄣ iang=ㄧㄤ ing=ㄧㄥ iong=ㄩㄥ u=ㄨ ua=ㄨㄚ uo=ㄨㄛ uai=ㄨㄞ ui=ㄨㄟ uan=ㄨㄢ un=ㄨㄣ uang=ㄨㄤ ong=ㄨㄥ ü=ㄩ üe=ㄩㄝ üan=ㄩㄢ ün=ㄩㄣ'.split())
W=dict(x.split('=') for x in 'yi=ㄧ ya=ㄧㄚ ye=ㄧㄝ yao=ㄧㄠ you=ㄧㄡ yan=ㄧㄢ yin=ㄧㄣ yang=ㄧㄤ ying=ㄧㄥ yong=ㄩㄥ yai=ㄧㄞ wu=ㄨ wa=ㄨㄚ wo=ㄨㄛ wai=ㄨㄞ wei=ㄨㄟ wan=ㄨㄢ wen=ㄨㄣ wang=ㄨㄤ weng=ㄨㄥ yu=ㄩ yue=ㄩㄝ yuan=ㄩㄢ yun=ㄩㄣ'.split())
S=dict(W)
for f in 'a o e ai ei ao ou an en ang eng er'.split(): S[f]=F[f]
for i,z in I.items():
    for f,b in F.items():
        if f=='er': continue
        if i in('j','q','x'):
            if f[0]=='ü': S[i+'u'+f[1:]]=z+b; continue
            if f[0]!='i': continue
        elif f[0]=='ü' and i not in('n','l'): continue
        S[i+f]=z+('' if f=='i' and i in('zh','ch','sh','r','z','c','s') else b)
T={'\u0304':'','\u0301':'ˊ','\u030c':'ˇ','\u0300':'ˋ'}
def syl(s):
    d=unicodedata.normalize('NFD',s);t=[c for c in d if c in T]
    b=unicodedata.normalize('NFC',''.join(c for c in d if c not in T))
    if len(t)>1 or b not in S: return None
    return S[b]+T[t[0]] if t else '˙'+S[b]
def cut(w,n):
    "every way of cutting w in n syllables"
    if n==0: return [[]] if not w else []
    return [[a]+r for k in range(1,min(6,len(w))+1) for a in [syl(w[:k])] if a for r in cut(w[k:],n-1)]
def zhuyin(p,n):
    words=[w for w in re.split(r"[\s'’\-，、,·]+",p.lower()) if w]
    out=[[]]
    for w in words:
        ways=[c for k in range(1,n+1) for c in cut(w,k)]
        out=[o+c for o in out for c in ways if len(o)+len(c)<=n]
    out=[o for o in out if len(o)==n]
    # A tone on every syllable is likelier than a neutral one.
    out.sort(key=lambda o:sum(x[0]=='˙' for x in o))
    if not out: raise ValueError((p,n))
    best=[o for o in out if sum(x[0]=='˙' for x in o)==sum(x[0]=='˙' for x in out[0])]
    if len(best)>1: print('several',p,best)
    return ' '.join(best[0])
def han(s): return len(re.findall('[\u3400-\u9fff\U00020000-\U0003ffff]',s))
PY=re.compile("[a-zü]*[āáǎàēéěèīíǐìōóǒòūúǔùǖǘǚǜ][a-züāáǎàēéěèīíǐìōóǒòūúǔùǖǘǚǜ]*(?: [a-zü]*[āáǎàēéěèīíǐìōóǒòūúǔùǖǘǚǜ][a-züāáǎàēéěèīíǐìōóǒòūúǔùǖǘǚǜ]*)*")
def one(p):
    for n in range(1,13):
        try: return zhuyin(p,n)
        except ValueError: pass
def main():
    def save(f,d,indent): pass
    for f in ('words','lessons','testwords','glossary','curiosities'):
        path=f'Bovary/{f}_zh-Hant.json';t=open(path).read();d=json.loads(t);swap={}
        def go(x,k='',lemma=''):
            if isinstance(x,dict):
                l=x.get('lemma') or x.get('word') or (x.get('title') if x.get('pronunciation') else '') or lemma
                for a,b in x.items():
                    if isinstance(b,str):
                        if a in('ipa','reading','pronunciation') and PY.search(b): x[a]=zhuyin(b,han(l))
                        elif a=='meta' and PY.match(b):
                            p,_,r=b.partition(' · ');x[a]=zhuyin(p,han(l))+' · '+r
                        elif PY.search(b) and 'stūpa' not in b:
                            n=PY.sub(lambda m:one(m[0]) or m[0],b)
                            if n!=b: print(f,a,n[:150]); x[a]=n
                    else: go(b,a,l)
            elif isinstance(x,list):
                for i,b in enumerate(x):
                    if isinstance(b,str) and PY.search(b): print('LIST',b[:80])
                    else: go(b,k,lemma)
        go(d)
        ind=next((i for i in (None,1,2,4) if json.dumps(json.loads(t),ensure_ascii=False,indent=i).strip()==t.strip()),0)
        if ind==0:
            assert json.dumps(json.loads(t),ensure_ascii=False,separators=(',',':')).strip()==t.strip(),f
            o=json.dumps(d,ensure_ascii=False,separators=(',',':'))
        else: o=json.dumps(d,ensure_ascii=False,indent=ind)
        open(path,'w').write(o+('\n' if t.endswith('\n') else ''))
if __name__=='__main__': main()
