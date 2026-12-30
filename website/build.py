"""Writes the Bovary website (bovary-app.com) in website/public/: one page per
language of the app, English at / and the others at /<code>/ (/fr/, /pt-br/...).

    python3 website/build.py

The look is the app's: Figtree, the blue sky and its clouds, white pages, the
lessons' pictures. The texts are the stores' own (marketing/listing/<code>.json
and the headlines of the screenshots, in website/i18n/app.json), with what only
the site says in website/i18n/<code>.json. website/screens.py prepares the app's
screens and pictures in website/img.

The store buttons lead to their store; /get (also /open, /duel and /friend
without the app) sends Android phones to Google Play and the others to the App Store.
"""
import hashlib
import html
import json
import shutil
from pathlib import Path

HERE = Path(__file__).resolve().parent
OUT = HERE / "public"
SITE = "https://bovary-app.com"
GET = "/get"
TERMS = "https://vikstudios.com/bovary/terms"
PRIVACY = "https://vikstudios.com/bovary"
SUPPORT = "https://vikstudios.com/bovary/support"
EMAIL = "support@vikstudios.com"
APP_STORE_ID = "6839957053"
APP_STORE = f"https://apps.apple.com/app/id{APP_STORE_ID}"
PLAY_STORE = "https://play.google.com/store/apps/details?id=com.vikstudios.bovary"
TEAM_ID = "K792T8TQ4X"
BUNDLE_ID = "com.vikstudios.bovary"

# The languages of the app, in the order of the language menu: code, name in that language.
LANGS = [("en", "English"), ("fr", "Français"), ("es", "Español"), ("de", "Deutsch"), ("it", "Italiano"),
         ("pt-BR", "Português (Brasil)"), ("pt-PT", "Português (Portugal)"), ("nl", "Nederlands"),
         ("sv", "Svenska"), ("da", "Dansk"), ("nb", "Norsk"), ("fi", "Suomi"), ("pl", "Polski"),
         ("cs", "Čeština"), ("sk", "Slovenčina"), ("sl", "Slovenščina"), ("hr", "Hrvatski"), ("hu", "Magyar"),
         ("ro", "Română"), ("el", "Ελληνικά"), ("ru", "Русский"), ("tr", "Türkçe"), ("ar", "العربية"),
         ("he", "עברית"), ("ja", "日本語"),
         ("ko", "한국어"), ("zh-Hans", "简体中文"), ("zh-Hant", "繁體中文"), ("es-419", "Español (Latinoamérica)"), ("bg", "Български"),
         ("et", "Eesti"), ("lv", "Latviešu"), ("lt", "Lietuvių")]
RTL = {"ar", "he"}
APP = json.loads((HERE / "i18n" / "app.json").read_text())
T = {}
for code, _ in LANGS:
    shop = json.loads((HERE.parent / "marketing" / "listing" / f"{code}.json").read_text())
    T[code] = {**shop, **APP[code], **json.loads((HERE / "i18n" / f"{code}.json").read_text())}
for code, t in T.items():
    t["path"] = "/" if code == "en" else f"/{code.lower()}/"
    t["html_lang"] = code

APPLE = '<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="currentColor" d="M16.37 12.62c-.02-2.3 1.88-3.4 1.96-3.46-1.07-1.56-2.73-1.77-3.32-1.8-1.41-.14-2.76.83-3.47.83-.72 0-1.82-.81-2.99-.79-1.54.02-2.96.9-3.75 2.27-1.6 2.78-.41 6.88 1.15 9.13.76 1.1 1.67 2.34 2.86 2.3 1.15-.05 1.58-.74 2.97-.74 1.38 0 1.77.74 2.98.72 1.23-.02 2.01-1.12 2.76-2.23.87-1.28 1.23-2.52 1.25-2.58-.03-.01-2.39-.92-2.4-3.65zM14.1 5.86c.63-.77 1.06-1.83.94-2.89-.91.04-2.01.61-2.66 1.37-.58.67-1.09 1.75-.96 2.79 1.02.08 2.05-.52 2.68-1.27z"/></svg>'
PLAY = '<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="#00D7FE" d="M3.6 2.3c-.2.2-.3.6-.3 1v17.4c0 .4.1.8.3 1l.1.1 9.7-9.7v-.2L3.7 2.2z"/><path fill="#FFCE00" d="m16.6 15.4-3.2-3.3v-.2l3.2-3.3h.1l3.9 2.2c1.1.6 1.1 1.7 0 2.3l-3.9 2.3z"/><path fill="#FF3A44" d="m16.7 15.3-3.3-3.3-9.8 9.8c.4.4 1 .4 1.7 0l11.4-6.5"/><path fill="#00F076" d="M16.7 8.7 5.3 2.2c-.7-.4-1.3-.3-1.7 0l9.8 9.8z"/></svg>'


def e(s):
    return html.escape(s, quote=True)


def stamp(name):
    """The address of a file that changes when it does, so that no browser keeps an old one."""
    return f"/{name}?v={hashlib.md5((HERE / name).read_bytes()).hexdigest()[:8]}"


def stores(t):
    return f"""<div class="stores">
<a class="store" href="{APP_STORE}" rel="noopener">{APPLE}<span><small>{e(t['appstore'][0])}</small>{e(t['appstore'][1])}</span></a>
<a class="store" href="{PLAY_STORE}" rel="noopener">{PLAY}<span><small>{e(t['play'][0])}</small>{e(t['play'][1])}</span></a>
</div>"""


def phone(lang, name, alt, cls="", lazy=True):
    loading = ' loading="lazy"' if lazy else ' fetchpriority="high"'
    return (f'<div class="phone {cls}"><img src="/img/{lang}-{name}.webp" width="624" height="1350" alt="{e(alt)}"'
            f'{loading} decoding="async"></div>')


def pic(name, cls="", alt="", size=(640, 640), lazy=True):
    loading = ' loading="lazy"' if lazy else ""
    return f'<img class="{cls}" src="/img/{name}.webp" width="{size[0]}" height="{size[1]}" alt="{e(alt)}"{loading} decoding="async">'


def title(t, key, lang, tag="h2"):
    """A headline of the screenshots: its second part takes the accent colour."""
    first, second = t["texts"][key].replace("'", "’").split("|")
    gap = "" if lang in ("ja", "zh-Hans", "zh-Hant") else " "
    return f"<{tag}>{e(first)}{gap}<span>{e(second)}</span></{tag}>"


def page(lang):
    t = T[lang]
    url = SITE + t["path"]
    hreflang = "\n".join(f'<link rel="alternate" hreflang="{c}" href="{SITE}{T[c]["path"]}">' for c in T)
    menu = "".join(f'<a href="{T[c]["path"]}" hreflang="{c}" lang="{c}"{" aria-current=" + chr(34) + "true" + chr(34) if c == lang else ""}>{e(n)}</a>'
                   for c, n in LANGS)
    tiles = "".join(f'<li>{pic("pic-" + cover, alt="", size=(384, 480))}<span>{e(word)}</span></li>' for cover, word in t["wall"])
    words, speeches, quotes, sayings, terms, duels, games = t["bullets"]
    said = "".join(f'<li><span>{pic("cut-" + cut, size=(180, 180))}</span><div><q>{e(line)}</q><small>{e(who)}</small></div></li>'
                   for cut, line, who in t["speeches"])
    points = "".join(f'<li>{pic("obj-" + name, size=(120, 120))}<p>{e(text)}</p></li>'
                     for name, text in (("magnifier", terms), ("quill", quotes), ("bubble", sayings)))
    cards = "".join(f'<article class="card {cls}">{title(t, key, lang, "h3")}{f"<p>{e(text)}</p>" if text else ""}{phone(lang, shot, t["alt_phone"].format(t["texts"][key].replace("|", " ")))}</article>'
                    for cls, key, text, shot in (("practice", "s_practice", games, "quiz"), ("duel", "s_duel", duels, "duel"),
                                                 ("streak", "s_streak", "", "stats"), ("widget", "s_widget", t["ios_extra"], "home")))
    faq = [(t["q"][0], t["intro"]), (t["q"][1], t["free"]), (t["q"][2], ", ".join(n for _, n in LANGS) + "."), (t["q"][3], t["a_phones"])]
    questions = "".join(f'<details{" open" if k == 0 else ""}><summary>{e(q)}</summary><p>{e(a)}</p></details>' for k, (q, a) in enumerate(faq))
    name = f"{t['name']} · {t['subtitle']}"
    ld = [
        {"@context": "https://schema.org", "@type": "Organization", "@id": SITE + "/#org", "name": "Vik Studios",
         "url": SITE, "logo": SITE + "/img/icon-512.png", "email": EMAIL},
        {"@context": "https://schema.org", "@type": "WebSite", "@id": SITE + "/#website", "name": "Bovary", "url": SITE,
         "inLanguage": lang, "publisher": {"@id": SITE + "/#org"}},
        {"@context": "https://schema.org", "@type": "MobileApplication", "name": "Bovary",
         "operatingSystem": "iOS 17, Android 8", "applicationCategory": "EducationalApplication",
         "description": t["intro"], "image": SITE + "/img/icon-512.png", "downloadUrl": SITE + GET, "installUrl": APP_STORE,
         "sameAs": [APP_STORE, PLAY_STORE],
         "offers": {"@type": "Offer", "price": "0", "priceCurrency": "EUR"}, "publisher": {"@id": SITE + "/#org"}},
        {"@context": "https://schema.org", "@type": "FAQPage", "mainEntity": [
            {"@type": "Question", "name": q, "acceptedAnswer": {"@type": "Answer", "text": a}} for q, a in faq]},
    ]
    ld_html = "\n".join(f'<script type="application/ld+json">{json.dumps(x, ensure_ascii=False)}</script>' for x in ld)
    redirect = ("<script>(function(){try{if(location.pathname!=='/'||sessionStorage.getItem('bl'))return;"
                "sessionStorage.setItem('bl','1');if(document.referrer.indexOf(location.host)>-1)return;"
                f"var p={json.dumps({c: T[c]['path'] for c in T})};var l=(navigator.languages||[navigator.language]);"
                "for(var i=0;i<l.length;i++){var c=l[i],q=c.toLowerCase(),b=q.split('-')[0];"
                "var k=b==='pt'?(q==='pt-br'?'pt-BR':'pt-PT'):b==='es'?(q==='es'||q==='es-es'?'es':'es-419'):"
                "b==='zh'?(/hant/.test(q)||!/hans/.test(q)&&/-(tw|hk|mo)/.test(q)?'zh-Hant':'zh-Hans'):(b==='no'||b==='nn')?'nb':b==='iw'?'he':b;"
                "if(k==='en')return;if(p[k]){location.replace(p[k]+location.search);return;}}}catch(e){}})();</script>")
    fonts = "" if lang in ("ar", "he", "ja", "ko", "zh-Hans", "zh-Hant", "ru", "bg", "el") else \
        "\n".join(f'<link rel="preload" href="/fonts/figtree-{w}.woff2" as="font" type="font/woff2" crossorigin>' for w in (400, 700))
    return f"""<!doctype html>
<html lang="{lang}" dir="{'rtl' if lang in RTL else 'ltr'}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
{redirect if lang == "en" else ""}
<title>{e(name)}</title>
<meta name="description" content="{e(t['play_short'])}">
<link rel="canonical" href="{url}">
{hreflang}
<link rel="alternate" hreflang="x-default" href="{SITE}/">
<meta name="theme-color" content="#3A62B8">
<meta name="apple-itunes-app" content="app-id={APP_STORE_ID}, app-argument={url}">
<meta property="og:type" content="website">
<meta property="og:site_name" content="Bovary">
<meta property="og:title" content="{e(name)}">
<meta property="og:description" content="{e(t['play_short'])}">
<meta property="og:url" content="{url}">
<meta property="og:image" content="{SITE}{stamp('og.jpg')}">
<meta property="og:image:width" content="1200">
<meta property="og:image:height" content="630">
<meta property="og:locale" content="{t['og_locale']}">
<meta name="twitter:card" content="summary_large_image">
<link rel="icon" href="{stamp('favicon.ico')}" sizes="32x32">
<link rel="icon" href="{stamp('img/icon-192.png')}" type="image/png" sizes="192x192">
<link rel="apple-touch-icon" href="{stamp('img/icon-180.png')}">
{fonts}
<link rel="stylesheet" href="{stamp('style.css')}">
{ld_html}
</head>
<body>
<header class="top">
<div class="wrap bar">
<a class="logo" href="{t['path']}"><img src="{stamp('img/icon-64.png')}" width="36" height="36" alt="">Bovary</a>
<details class="langs"><summary aria-label="{e(t['foot_lang'])}">{lang.split('-')[0].upper()}</summary><div class="langs-menu">{menu}</div></details>
<a class="btn small" href="{GET}" rel="noopener">{e(t['get'])}</a>
</div>
</header>

<main>
<section class="hero">
<i class="cloud a"></i><i class="cloud b"></i><i class="puff c"></i><i class="puff d"></i>
<div class="wrap hero-grid">
<div class="hero-text">
{title(t, 's_word', lang, 'h1')}
<p class="lead">{e(t['play_short'])}</p>
{stores(t)}
</div>
<div class="hero-pic">
{phone(lang, 'feed', t['alt_phone'].format(t['wall'][0][1]), lazy=False)}
{pic('emma-explore', 'emma', t['alt_mascot'], (572, 640), lazy=False)}
</div>
</div>
</section>

<section class="words">
<div class="wrap head">
{title(t, 's_story', lang)}
<p>{e(words)}</p>
</div>
<div dir="ltr"><div class="wall"><ul>{tiles}</ul><ul aria-hidden="true">{tiles}</ul></div></div>
</section>

<section class="speeches">
<i class="cloud a"></i><i class="puff c"></i>
<div class="wrap two">
<div class="king">{pic('cut-king', '', 'Martin Luther King', (697, 760))}<q dir="ltr" lang="en">I have a dream.</q><b dir="ltr">Martin Luther King · 1963</b></div>
<div>
{title(t, 's_speeches', lang)}
<p>{e(speeches)}</p>
<ul class="said">{said}</ul>
</div>
</div>
</section>

<section class="lesson">
<div class="wrap two">
<div>
{title(t, 's_lesson', lang)}
<ul class="points">{points}</ul>
</div>
<div class="lesson-pic">{phone(lang, 'lesson', t['alt_phone'].format(t['wall'][0][1]))}</div>
</div>
</section>

<section class="cards"><div class="wrap">{cards}</div></section>

<section class="faq">
<div class="wrap two">
<div>
<h2>{e(t['faq_title'][0])} {e(t['faq_title'][1])}</h2>
<p>{e(t['faq_more'])} <a href="mailto:{EMAIL}">{EMAIL}</a></p>
</div>
<div>{questions}</div>
</div>
</section>

<section class="end">
<i class="cloud a"></i><i class="puff c"></i><i class="puff d"></i>
<div class="wrap">
{pic('emma-wave', 'emma', '', (558, 640))}
<h2>{e(t['cta_title'][0])} <span>{e(t['cta_title'][1])}</span></h2>
{stores(t)}
<div class="qr"><img src="/img/qr.svg" width="92" height="92" alt="QR code bovary-app.com/get" loading="lazy"><div><strong>{e(t['qr_title'])}</strong><p>{e(t['qr_text'])}</p></div></div>
</div>
</section>
</main>

<footer class="foot">
<div class="wrap">
<nav><a href="{SUPPORT}">{e(t['support'])}</a><a href="mailto:{EMAIL}">{e(t['contact'])}</a><a href="{TERMS}">{e(t['terms'])}</a><a href="{PRIVACY}">{e(t['privacy'])}</a></nav>
<details><summary>{e(t['foot_lang'])}</summary><div class="foot-langs">{menu}</div></details>
<p>© 2026 Vik Studios · {e(t['rights'])}</p>
</div>
</footer>
<div class="stick"><a class="btn" href="{GET}" rel="noopener">{e(t['get'])}</a></div>
<script>(function(){{var s=document.querySelector('.stick'),a=document.querySelectorAll('.stores');if(!window.IntersectionObserver)return;var seen=new Set();var o=new IntersectionObserver(function(l){{l.forEach(function(x){{x.isIntersecting?seen.add(x.target):seen.delete(x.target)}});s.classList.toggle('on',!seen.size)}});a.forEach(function(x){{o.observe(x)}});document.addEventListener('click',function(v){{var d=document.querySelector('.langs[open]');if(d&&!d.contains(v.target))d.open=false}})}})();</script>
</body>
</html>
"""


def main():
    if OUT.exists():
        shutil.rmtree(OUT)
    OUT.mkdir(parents=True)
    shutil.copytree(HERE / "img", OUT / "img")
    shutil.copytree(HERE / "fonts", OUT / "fonts")
    for name in ("style.css", "og.jpg", "favicon.ico"):
        shutil.copy(HERE / name, OUT / name)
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
    android = [{"type": "header", "key": "user-agent", "value": ".*Android.*"}]
    # Without the app, a duel or friend link leads to the store of the phone.
    redirects = [rule for source in ("/get", "/open", "/open/:path*", "/duel/:path*", "/friend/:path*") for rule in (
        {"source": source, "has": android, "destination": PLAY_STORE, "permanent": False},
        {"source": source, "destination": APP_STORE, "permanent": False})]
    (OUT / "vercel.json").write_text(json.dumps({"headers": [
        {"source": "/.well-known/apple-app-site-association", "headers": [{"key": "Content-Type", "value": "application/json"}]},
        {"source": "/(img|fonts)/(.*)", "headers": [{"key": "Cache-Control", "value": "public, max-age=604800"}]}],
        "redirects": redirects}, indent=1))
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
