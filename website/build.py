"""Writes the Bovary website (bovary-app.com) in website/public/: one page per
language of the app, English at / and the others at /<code>/ (/fr/, /pt-br/...),
from the texts in website/i18n/<code>.json.

    python3 website/build.py

Every download button goes through https://taap.it/bovary, which sends iPhone
visitors to the App Store and Android visitors to Google Play. The pictures in
website/img come from the app: the phones are the App Store screenshots'
screens (marketing/screenshots), and Emma (the mascot), the objects, the scenes and
the topic drawings are the app's art (Bovary/Assets.xcassets).
"""
import html
import json
import shutil
from pathlib import Path

HERE = Path(__file__).resolve().parent
OUT = HERE / "public"
SITE = "https://bovary-app.com"
GET = "https://taap.it/bovary"
TERMS = "https://vikstudios.com/bovary/terms"
PRIVACY = "https://vikstudios.com/bovary"
SUPPORT = "https://vikstudios.com/bovary/support"
EMAIL = "support@vikstudios.com"
APP_STORE_ID = "6839957053"
APP_STORE = f"https://apps.apple.com/app/id{APP_STORE_ID}"
TEAM_ID = "K792T8TQ4X"
BUNDLE_ID = "com.vikstudios.bovary"

TOPICS = [("emotions", 103), ("character", 126), ("persuasion", 37), ("debate", 57), ("business", 72),
          ("literature", 53), ("science", 55), ("nature", 52), ("travel", 30), ("society", 75)]

# The languages of the app, in the order of the language menu: code, name in that language.
LANGS = [("en", "English"), ("fr", "Français"), ("es", "Español"), ("de", "Deutsch"), ("it", "Italiano"),
         ("pt-BR", "Português (Brasil)"), ("pt-PT", "Português (Portugal)"), ("nl", "Nederlands"),
         ("sv", "Svenska"), ("da", "Dansk"), ("nb", "Norsk"), ("fi", "Suomi"), ("pl", "Polski"),
         ("cs", "Čeština"), ("sk", "Slovenčina"), ("sl", "Slovenščina"), ("hr", "Hrvatski"), ("hu", "Magyar"),
         ("ro", "Română"), ("el", "Ελληνικά"), ("ru", "Русский"), ("tr", "Türkçe"), ("ar", "العربية"),
         ("he", "עברית"), ("ja", "日本語")]
RTL = {"ar", "he"}
# Letters Roboto and the handwriting lack come from these (as on the App Store screenshots).
EXTRA_FONTS = {
    "ar": "&family=Noto+Kufi+Arabic:wght@600;700&family=Noto+Sans+Arabic:wght@400;500;700&family=Aref+Ruqaa:wght@700",
    "he": "&family=Frank+Ruhl+Libre:wght@500;700&family=Noto+Sans+Hebrew:wght@400;500;700&family=Amatic+SC:wght@700",
    "ja": "&family=Noto+Serif+JP:wght@600;700&family=Noto+Sans+JP:wght@400;500;700&family=Yomogi",
    "el": "&family=Comfortaa:wght@600", "ru": "&family=Caveat:wght@600",
}
T = {code: json.loads((HERE / "i18n" / f"{code}.json").read_text())
     for code, _ in LANGS if (HERE / "i18n" / f"{code}.json").exists()}
for code, t in T.items():
    t["path"] = "/" if code == "en" else f"/{code.lower()}/"
    t["html_lang"] = code

APPLE = '<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="currentColor" d="M16.37 12.62c-.02-2.3 1.88-3.4 1.96-3.46-1.07-1.56-2.73-1.77-3.32-1.8-1.41-.14-2.76.83-3.47.83-.72 0-1.82-.81-2.99-.79-1.54.02-2.96.9-3.75 2.27-1.6 2.78-.41 6.88 1.15 9.13.76 1.1 1.67 2.34 2.86 2.3 1.15-.05 1.58-.74 2.97-.74 1.38 0 1.77.74 2.98.72 1.23-.02 2.01-1.12 2.76-2.23.87-1.28 1.23-2.52 1.25-2.58-.03-.01-2.39-.92-2.4-3.65zM14.1 5.86c.63-.77 1.06-1.83.94-2.89-.91.04-2.01.61-2.66 1.37-.58.67-1.09 1.75-.96 2.79 1.02.08 2.05-.52 2.68-1.27z"/></svg>'
PLAY = '<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="#00D7FE" d="M3.6 2.3c-.2.2-.3.6-.3 1v17.4c0 .4.1.8.3 1l.1.1 9.7-9.7v-.2L3.7 2.2z"/><path fill="#FFCE00" d="m16.6 15.4-3.2-3.3v-.2l3.2-3.3h.1l3.9 2.2c1.1.6 1.1 1.7 0 2.3l-3.9 2.3z"/><path fill="#FF3A44" d="m16.7 15.3-3.3-3.3-9.8 9.8c.4.4 1 .4 1.7 0l11.4-6.5"/><path fill="#00F076" d="M16.7 8.7 5.3 2.2c-.7-.4-1.3-.3-1.7 0l9.8 9.8z"/></svg>'


def e(s):
    return html.escape(s, quote=True)


def stores(t, extra=""):
    return f"""<div class="stores {extra}">
<a class="store dark" href="{GET}" rel="noopener">{APPLE}<span><small>{e(t['appstore'][0])}</small>{e(t['appstore'][1])}</span></a>
<a class="store dark" href="{GET}" rel="noopener">{PLAY}<span><small>{e(t['play'][0])}</small>{e(t['play'][1])}</span></a>
</div>"""


def phone(lang, name, alt, cls="", lazy=True):
    loading = ' loading="lazy"' if lazy else ' fetchpriority="high"'
    return f'<img class="phone {cls}" src="/img/{lang}-{name}.webp" width="580" height="1214" alt="{e(alt)}"{loading} decoding="async">'


def emma(pose, cls, alt="", lazy=True):
    """Emma in a round cameo: the bust is cut by the circle, her head rises above it."""
    loading = ' loading="lazy"' if lazy else ' fetchpriority="high"'
    return (f'<div class="cameo {cls}"><div class="cameo-clip"><img src="/img/emma-{pose}.webp" alt="{e(alt)}"'
            f'{loading} decoding="async"></div></div>')


def obj(name, cls=""):
    return f'<img class="obj {cls}" src="/img/obj-{name}.webp" alt="" loading="lazy" decoding="async">'


# The kit's objects that decorate the steps and the feature cards.
STEP_OBJS = ["magnifier", "openbook", "idea"]
FEAT_OBJS = {"levels": "quill", "widget": "letter", "league": "trophy"}


def topic_tile(key):
    img = HERE / "img" / f"topic-{key}.webp"
    if img.exists():
        return f'<img src="/img/topic-{key}.webp" alt="" loading="lazy" decoding="async">'
    glyph = {"character": "Aa", "society": "&#9775;"}.get(key, "Aa")
    return f'<span class="glyph glyph-{key}">{glyph}</span>'


def page(lang):
    t = T[lang]
    rtl = lang in RTL
    langs = [(c, n) for c, n in LANGS if c in T]
    hreflang = "\n".join(f'<link rel="alternate" hreflang="{c}" href="{SITE}{T[c]['path']}">' for c, _ in langs)
    menu = "".join(f'<a href="{T[c]['path']}" hreflang="{c}" lang="{c}"{' aria-current="true"' if c == lang else ''}>{e(n)}</a>'
                   for c, n in langs)
    url = SITE + t["path"]
    ids = ["how", "topics", "games", "faq"]
    nav = "".join(f'<a href="#{i}">{e(n)}</a>' for i, n in zip(ids, t["nav"]))
    chips = "".join(f'<span class="chip c{k}">{e(w)}</span>' for k, w in enumerate(t["chips"]))
    facts = "".join(f"<li>{e(f)}</li>" for f in t["facts"])
    phones = "".join(f'<figure class="p{k}"><figcaption>{e(c)}</figcaption>{phone(lang, n, t["alt_phone"].format(c))}</figure>'
                     for k, (n, c) in enumerate(t["phones"]))
    steps = "".join(f'<li><span class="step-ic">{obj(STEP_OBJS[k % 3])}<span class="num">0{k + 1}</span></span>'
                    f'<div><h3>{e(h)}</h3><p>{e(p)}</p></div></li>'
                    for k, (h, p) in enumerate(t["steps"]))
    topics = "".join(f'<li class="topic t-{k}">{topic_tile(k)}<div><strong>{e(t["topic_names"][k])}</strong>'
                     f'<span>{n} {e(t["words"])}</span></div>{"" if k == "emotions" else "<em>Premium</em>"}</li>'
                     for k, n in TOPICS)
    feats = "".join(f'<article class="feat f-{n}"><div class="feat-pic">{phone(lang, n, t["alt_phone"].format(h))}'
                    f'{obj(FEAT_OBJS.get(n, "book"), "feat-obj")}</div><h3>{e(h)}</h3><p>{e(p)}</p></article>'
                    for n, _m, h, p in t["feats"])
    faq = "".join(f'<details{" open" if k == 0 else ""}><summary>{e(q)}</summary><p>{e(a)}</p></details>'
                  for k, (q, a) in enumerate(t["faq"]))
    ld = [
        {"@context": "https://schema.org", "@type": "Organization", "@id": SITE + "/#org", "name": "Vik Studios",
         "url": SITE, "logo": SITE + "/img/icon-512.png", "email": EMAIL},
        {"@context": "https://schema.org", "@type": "WebSite", "@id": SITE + "/#website", "name": "Bovary", "url": SITE,
         "inLanguage": t["html_lang"], "publisher": {"@id": SITE + "/#org"}},
        {"@context": "https://schema.org", "@type": "MobileApplication", "name": "Bovary",
         "operatingSystem": "iOS 17, Android 8", "applicationCategory": "EducationalApplication",
         "description": t["description"], "image": SITE + "/img/icon-512.png", "downloadUrl": GET, "installUrl": APP_STORE, "sameAs": [APP_STORE],
         "offers": {"@type": "Offer", "price": "0", "priceCurrency": "EUR"}, "publisher": {"@id": SITE + "/#org"}},
        {"@context": "https://schema.org", "@type": "FAQPage", "mainEntity": [
            {"@type": "Question", "name": q, "acceptedAnswer": {"@type": "Answer", "text": a}} for q, a in t["faq"]]},
    ]
    paths = {c: T[c]["path"] for c, _ in langs}
    redirect = ("<script>(function(){try{if(location.pathname!=='/'||sessionStorage.getItem('bl'))return;"
                "sessionStorage.setItem('bl','1');if(document.referrer.indexOf(location.host)>-1)return;"
                f"var p={json.dumps(paths)};var l=(navigator.languages||[navigator.language]);"
                "for(var i=0;i<l.length;i++){var c=l[i],b=c.split('-')[0];"
                "var k=p[c]?c:(b==='pt'?(c.toLowerCase()==='pt-br'?'pt-BR':'pt-PT'):(b==='no'||b==='nn'?'nb':b));"
                "if(k==='en')return;if(p[k]){location.replace(p[k]);return;}}}catch(e){}})();</script>")
    ld_html = "\n".join(f'<script type="application/ld+json">{json.dumps(x, ensure_ascii=False)}</script>' for x in ld)
    return f"""<!doctype html>
<html lang="{t['html_lang']}" dir="{'rtl' if rtl else 'ltr'}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{e(t['title'])}</title>
<meta name="description" content="{e(t['description'])}">
<link rel="canonical" href="{url}">
{hreflang}
<link rel="alternate" hreflang="x-default" href="{SITE}/">
<meta name="theme-color" content="#3259AE">
<meta name="apple-itunes-app" content="app-id={APP_STORE_ID}, app-argument={url}">
<meta property="og:type" content="website">
<meta property="og:site_name" content="Bovary">
<meta property="og:title" content="{e(t['title'])}">
<meta property="og:description" content="{e(t['description'])}">
<meta property="og:url" content="{url}">
<meta property="og:image" content="{SITE}/og.jpg">
<meta property="og:image:width" content="1200">
<meta property="og:image:height" content="630">
<meta property="og:locale" content="{t['og_locale']}">
<meta name="twitter:card" content="summary_large_image">
<link rel="icon" href="/img/icon-32.png" sizes="32x32">
<link rel="icon" href="/img/icon-64.png" sizes="64x64">
<link rel="icon" href="/img/icon-192.png" sizes="192x192">
<link rel="apple-touch-icon" href="/img/icon-180.png">
<link rel="preconnect" href="https://fonts.googleapis.com">
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Roboto+Slab:wght@600;700;800&family=Roboto:wght@400;500;700&family=Caveat+Brush{EXTRA_FONTS.get(lang, "")}&display=swap">
<link rel="stylesheet" href="/style.css">
{ld_html}
{redirect if lang == "en" else ""}
</head>
<body class="l-{lang.split('-')[0]}">
<header class="top">
<div class="wrap bar">
<a class="logo" href="{t['path']}"><img src="/img/icon-64.png" width="34" height="34" alt="">Bovary</a>
<nav class="menu">{nav}</nav>
<div class="right">
<details class="langs"><summary aria-label="{e(t['foot_lang'])}">{lang.split('-')[0].upper()}</summary><div class="langs-menu">{menu}</div></details>
<a class="btn small" href="{GET}" rel="noopener">{e(t['get'])}</a>
</div>
</div>
</header>

<main>
<section class="hero">
<div class="wrap hero-grid">
<div class="hero-text">
<p class="kicker">{e(t['kicker'])}</p>
<h1>{e(t['h1'][0])}<br><span>{e(t['h1'][1])}</span></h1>
<p class="hand">{e(t['hand'])}</p>
<p class="lead">{e(t['lead'])}</p>
{stores(t)}
<ul class="facts">{facts}</ul>
</div>
<div class="hero-visual">
<div class="blob"></div>
{phone(lang, 'guess', t['alt_phone'].format(t['phones'][0][1]), 'hero-phone', lazy=False)}
{emma('explore', 'hero-mascot', t['alt_mascot'], lazy=False)}
{obj('rose', 'hero-rose')}
{chips}
</div>
</div>
</section>

<section class="band" id="how">
<div class="wrap">
<h2 class="center">{e(t['phones_title'])}</h2>
{obj('openbook', 'band-book')}
<div class="trio">{phones}</div>
</div>
</section>

<section class="steps-sec">
<div class="wrap steps-grid">
<div class="steps-pic">
{phone(lang, 'games', t['alt_phone'].format(t['hand_games']))}
{emma('think', 'steps-mascot')}
</div>
<div>
<h2>{e(t['steps_title'])}</h2>
<p class="sub">{e(t['steps_lead'])}</p>
<ol class="steps">{steps}</ol>
</div>
</div>
</section>

<section class="topics-sec" id="topics">
<div class="wrap">
<div class="sec-head">
<h2>{e(t['topics_title'])}</h2>
<p class="sub">{e(t['topics_lead'])}</p>
</div>
<ul class="topics">{topics}</ul>
</div>
</section>

<section class="games-sec" id="games">
<div class="wrap games-grid">
<div>
<h2>{e(t['feat_title'])}</h2>
<p class="hand">{e(t['hand_games'])}</p>
</div>
<div class="games-pic">
<div class="blob"></div>
{emma('cheer', 'games-mascot', t['alt_mascot'])}
{obj('books', 'games-books')}
{''.join(f'<span class="chip g{k}">{e(g)}</span>' for k, g in enumerate(t['hand_games'].split(' · ')))}
</div>
</div>
<div class="wrap feats">{feats}</div>
</section>

<section class="faq-sec" id="faq">
<div class="wrap faq-grid">
<div>
<h2>{e(t['faq_title'][0])}<br>{e(t['faq_title'][1])}</h2>
<p class="sub">{e(t['faq_more'])} <a href="mailto:{EMAIL}">{EMAIL}</a></p>
<img class="faq-scene" src="/img/scene-armchair.webp" alt="" loading="lazy" decoding="async">
</div>
<div class="faq">{faq}</div>
</div>
</section>

<section class="cta-sec">
<div class="wrap cta-grid">
<div>
<div class="bubble"><h2>{e(t['cta_title'][0])}<br>{e(t['cta_title'][1])}</h2><p>{e(t['cta_sub'])}</p></div>
{stores(t, 'on-light')}
<div class="qr"><img src="/img/qr.svg" width="88" height="88" alt="QR code taap.it/bovary" loading="lazy"><div><strong>{e(t['qr_title'])}</strong><p>{e(t['qr_text'])}</p></div></div>
</div>
<div class="cta-pic">{obj('quill', 'cta-quill')}{obj('lorgnette', 'cta-lorgnette')}<img class="cta-mascot" src="/img/emma-wave.webp" alt="{e(t['alt_mascot'])}" loading="lazy" decoding="async"></div>
</div>
</section>
</main>

<footer class="foot">
<div class="wrap foot-grid">
<div>
<a class="logo" href="{t['path']}"><img src="/img/icon-64.png" width="34" height="34" alt="">Bovary</a>
<p>{e(t['foot_tag'])}</p>
</div>
<div><h4>{e(t['foot_app'])}</h4><a href="{GET}" rel="noopener">{e(t['get'])}</a><a href="#how">{e(t['nav'][0])}</a><a href="#topics">{e(t['nav'][1])}</a><a href="#faq">FAQ</a></div>
<div><h4>{e(t['foot_help'])}</h4><a href="{SUPPORT}">{e(t['support'])}</a><a href="mailto:{EMAIL}">{e(t['contact'])}</a><a href="{TERMS}">{e(t['terms'])}</a><a href="{PRIVACY}">{e(t['privacy'])}</a></div>
<div class="foot-langs"><h4>{e(t['foot_lang'])}</h4>{menu}</div>
</div>
<div class="wrap legal">© 2026 Vik Studios · {e(t['rights'])}</div>
</footer>
</body>
</html>
"""


def main():
    if OUT.exists():
        shutil.rmtree(OUT)
    OUT.mkdir(parents=True)
    shutil.copytree(HERE / "img", OUT / "img")
    shutil.copy(HERE / "style.css", OUT / "style.css")
    if (HERE / "og.jpg").exists():
        shutil.copy(HERE / "og.jpg", OUT / "og.jpg")
    for code in T:
        folder = OUT / T[code]["path"].strip("/")
        folder.mkdir(parents=True, exist_ok=True)
        (folder / "index.html").write_text(page(code))
    # Universal links: bovary-app.com/open/... opens the app when it is installed,
    # and Sign in with Apple / passwords can be shared with the site.
    (OUT / ".well-known").mkdir()
    app = f"{TEAM_ID}.{BUNDLE_ID}"
    (OUT / ".well-known" / "apple-app-site-association").write_text(json.dumps({
        "applinks": {"details": [{"appIDs": [app], "components": [
            {"/": "/open", "comment": "Opens the app"}, {"/": "/open/*", "comment": "Opens the app"},
            {"/": "/duel/*", "comment": "Opens a duel"}, {"/": "/friend/*", "comment": "Adds a friend"}]}]},
        "webcredentials": {"apps": [app]}}, indent=1))
    (OUT / "vercel.json").write_text(json.dumps({"headers": [{"source": "/.well-known/apple-app-site-association",
        "headers": [{"key": "Content-Type", "value": "application/json"}]}],
        "redirects": [{"source": "/open", "destination": GET, "permanent": False},
                      {"source": "/open/:path*", "destination": GET, "permanent": False},
                      # Without the app, a duel or friend link leads to the store.
                      {"source": "/duel/:path*", "destination": GET, "permanent": False},
                      {"source": "/friend/:path*", "destination": GET, "permanent": False}]}, indent=1))
    (OUT / "robots.txt").write_text(f"User-agent: *\nAllow: /\nSitemap: {SITE}/sitemap.xml\n")
    alts = "".join(f'<xhtml:link rel="alternate" hreflang="{c}" href="{SITE}{T[c]['path']}"/>' for c in T)
    urls = "".join(f"<url><loc>{SITE}{T[c]['path']}</loc>{alts}</url>" for c in T)
    (OUT / "sitemap.xml").write_text(
        '<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9" '
        f'xmlns:xhtml="http://www.w3.org/1999/xhtml">{urls}</urlset>\n')
    (OUT / "404.html").write_text(
        '<!doctype html><meta charset="utf-8"><meta http-equiv="refresh" content="0; url=/"><title>Bovary</title>')
    print("wrote", OUT, "languages:", " ".join(T))


if __name__ == "__main__":
    main()
