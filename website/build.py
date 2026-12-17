"""Writes the Bovary website (bovary-app.com) in website/public/: the English
page at / and the French page at /fr/, from the texts below.

    python3 website/build.py

Every download button goes through https://taap.it/bovary, which sends iPhone
visitors to the App Store and Android visitors to Google Play. The pictures in
website/img come from the app: the phones are the App Store screenshots'
screens (marketing/screenshots), the mascot and the topics are the app's art.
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

TOPICS = [("emotions", 103), ("character", 126), ("persuasion", 37), ("debate", 57), ("business", 72),
          ("literature", 53), ("science", 55), ("nature", 52), ("travel", 30), ("society", 75)]

T = {
    "en": {
        "path": "/", "html_lang": "en", "og_locale": "en_US",
        "title": "Bovary: Learn a New Word Every Day · Vocabulary in 1 Minute",
        "description": "Bovary is a free iPhone and Android app that grows your vocabulary one word a day. Guess the meaning, read the story behind it, then play quick games so it sticks. 10 topics, 25 languages.",
        "nav": ["How it works", "Topics", "Games", "FAQ"],
        "get": "Get the app",
        "kicker": "The vocabulary app · 1 minute a day",
        "h1": ["One new word,", "every day."],
        "hand": "for people who love words",
        "lead": "Bovary is a free iPhone and Android app that grows your vocabulary, one word at a time. You guess its meaning first, discover where it comes from, then quick games help you remember it.",
        "appstore": ["Download on the", "App Store"], "play": ["Get it on", "Google Play"],
        "facts": ["1 minute a day", "10 topics", "25 languages"],
        "chips": ["serendipity", "candid", "tenacious", "ephemeral"],
        "phones_title": "A word a day, right in your pocket.",
        "phones": [("topics", "Pick your topics"), ("stories", "The story behind it"), ("streak", "Your progress")],
        "steps_title": "One minute, three steps.",
        "steps_lead": "A Bovary word feels like a little riddle you solve on the way to work.",
        "steps": [
            ("Guess", "Each word starts as a question: what do you think it means? Guessing first makes the answer stick much better."),
            ("Understand", "Its meaning in plain words, the pronunciation, an example and its origin. Expressions come with the story behind them."),
            ("Remember", "Sprint, Race and Flawless: short games bring back the words you learned, just before you forget them."),
        ],
        "topics_title": "Ten topics, from emotions to science.",
        "topics_lead": "Words picked for your level, in the topics you choose. Emotions is free; a subscription unlocks the nine others.",
        "words": "words",
        "topic_names": {"emotions": "Emotions", "character": "Character", "persuasion": "Persuasion", "debate": "Debate",
                        "business": "Business", "literature": "Literature", "science": "Science", "nature": "Nature",
                        "travel": "Travel", "society": "Society"},
        "feat_title": "Small habits, real progress.",
        "feats": [
            ("levels", "think", "Eight questions. Endless levels.", "Three hearts, two minutes: fill in the blank, spot the right word, climb to the next level."),
            ("widget", "point", "The word of the day, on your Home Screen.", "A widget for the Home Screen and the Lock Screen, so you learn without even opening the app."),
            ("league", "trophy", "Climb the weekly league.", "Earn points with every word and game, and move up each Monday."),
        ],
        "hand_games": "Sprint · Race · Flawless",
        "faq_title": ["Frequently asked", "questions"],
        "faq_more": "Another question?",
        "faq": [
            ("What is Bovary?", "Bovary is an iPhone and Android app that helps you enrich your vocabulary, one word at a time, in about one minute a day. Each word comes with its meaning, pronunciation, an example and its origin, and short games help you remember it."),
            ("Is Bovary free?", "Yes. Bovary is free to download and the Emotions topic is free. An optional subscription unlocks the nine other topics. New subscribers can start with a free trial, and you can cancel at any time from your App Store or Google Play settings."),
            ("Who is Bovary for?", "For anyone who loves words: students preparing an exam, professionals who want to speak and write with more precision, readers, writers and the simply curious. Words are adapted to your level."),
            ("How much time does it take?", "About one minute a day for the word of the day, and a couple of minutes if you play a game or a level."),
            ("Which languages is Bovary available in?", "The app is available in 25 languages, and the words you learn are in the language of your app: English, French, Spanish, German, Italian, Portuguese, Japanese and many more."),
            ("Which phones does Bovary work on?", "iPhone with iOS 17 or later, with widgets for the Home Screen and the Lock Screen, and Android phones with Android 8 or later."),
            ("Where is my progress stored?", "On your device. On Android, you can also sign in with Google to find your progress on all your devices."),
        ],
        "cta_title": ["Your first word", "is waiting."],
        "cta_sub": "Free to download. One minute a day.",
        "qr_title": "On a computer?",
        "qr_text": "Scan this code with your phone's camera to get the app.",
        "foot_tag": "One new word a day, the story behind it, and games to remember it.",
        "foot_app": "The app", "foot_help": "Help", "foot_lang": "Language",
        "terms": "Terms of use", "privacy": "Privacy", "support": "Support", "contact": "Contact",
        "rights": "Bovary is an app by Vik Studios.",
        "alt_phone": "Bovary app screen: {}",
        "alt_mascot": "Bovary, the ink drop mascot",
    },
    "fr": {
        "path": "/fr/", "html_lang": "fr", "og_locale": "fr_FR",
        "title": "Bovary : un nouveau mot chaque jour · Le vocabulaire en 1 minute",
        "description": "Bovary est une application gratuite pour iPhone et Android qui enrichit votre vocabulaire, un mot par jour. Devinez son sens, découvrez son histoire, puis jouez pour le retenir. 10 thèmes, 25 langues.",
        "nav": ["Comment ça marche", "Thèmes", "Jeux", "FAQ"],
        "get": "Télécharger l’app",
        "kicker": "L’application de vocabulaire · 1 minute par jour",
        "h1": ["Un nouveau mot,", "chaque jour."],
        "hand": "pour celles et ceux qui aiment les mots",
        "lead": "Bovary est une application gratuite pour iPhone et Android qui enrichit votre vocabulaire, un mot à la fois. Vous devinez d’abord son sens, découvrez d’où il vient, puis de petits jeux vous aident à le retenir.",
        "appstore": ["Télécharger dans", "l’App Store"], "play": ["Disponible sur", "Google Play"],
        "facts": ["1 minute par jour", "10 thèmes", "25 langues"],
        "chips": ["corroborer", "désuet", "dichotomie", "fortuit"],
        "phones_title": "Un mot par jour, dans votre poche.",
        "phones": [("topics", "Choisissez vos thèmes"), ("stories", "L’histoire derrière"), ("streak", "Vos progrès")],
        "steps_title": "Une minute, trois étapes.",
        "steps_lead": "Un mot Bovary, c’est une petite énigme qu’on résout dans le métro.",
        "steps": [
            ("Devinez", "Chaque mot commence par une question : à votre avis, que veut-il dire ? Deviner d’abord aide à bien mieux retenir la réponse."),
            ("Comprenez", "Son sens en mots simples, sa prononciation, un exemple et son origine. Les expressions arrivent avec leur histoire."),
            ("Retenez", "Sprint, Course et Sans faute : de courts jeux font revenir les mots appris, juste avant que vous ne les oubliiez."),
        ],
        "topics_title": "Dix thèmes, des émotions aux sciences.",
        "topics_lead": "Des mots choisis pour votre niveau, dans les thèmes qui vous plaisent. Le thème Émotions est gratuit ; un abonnement débloque les neuf autres.",
        "words": "mots",
        "topic_names": {"emotions": "Émotions", "character": "Caractère", "persuasion": "Persuasion", "debate": "Débat",
                        "business": "Affaires", "literature": "Littérature", "science": "Science", "nature": "Nature",
                        "travel": "Voyage", "society": "Société"},
        "feat_title": "De petites habitudes, de vrais progrès.",
        "feats": [
            ("levels", "think", "Huit questions. Des niveaux sans fin.", "Trois cœurs, deux minutes : complétez la phrase, trouvez le bon mot, passez au niveau suivant."),
            ("widget", "point", "Le mot du jour, sur votre écran d’accueil.", "Un widget pour l’écran d’accueil et l’écran verrouillé : vous apprenez sans même ouvrir l’app."),
            ("league", "trophy", "Montez dans la ligue de la semaine.", "Chaque mot et chaque jeu rapportent des points ; montez de division chaque lundi."),
        ],
        "hand_games": "Sprint · Course · Sans faute",
        "faq_title": ["Questions", "fréquentes"],
        "faq_more": "Une autre question ?",
        "faq": [
            ("Qu’est-ce que Bovary ?", "Bovary est une application pour iPhone et Android qui vous aide à enrichir votre vocabulaire, un mot à la fois, en une minute par jour environ. Chaque mot arrive avec son sens, sa prononciation, un exemple et son origine, et de petits jeux vous aident à le retenir."),
            ("Bovary est-elle gratuite ?", "Oui. Bovary se télécharge gratuitement et le thème Émotions est gratuit. Un abonnement facultatif débloque les neuf autres thèmes. Les nouveaux abonnés peuvent commencer par un essai gratuit, et l’abonnement s’annule à tout moment dans les réglages de l’App Store ou de Google Play."),
            ("À qui s’adresse Bovary ?", "À tous ceux qui aiment les mots : étudiants qui préparent un examen, professionnels qui veulent parler et écrire avec plus de précision, lecteurs, écrivains et curieux. Les mots s’adaptent à votre niveau."),
            ("Combien de temps faut-il par jour ?", "Environ une minute pour le mot du jour, et deux ou trois minutes si vous jouez une partie ou un niveau."),
            ("En quelles langues Bovary est-elle disponible ?", "L’application existe en 25 langues, et les mots que vous apprenez sont dans la langue de l’app : français, anglais, espagnol, allemand, italien, portugais, japonais et bien d’autres."),
            ("Sur quels téléphones Bovary fonctionne-t-elle ?", "Sur iPhone avec iOS 17 ou plus récent, avec des widgets pour l’écran d’accueil et l’écran verrouillé, et sur Android 8 ou plus récent."),
            ("Où est enregistrée ma progression ?", "Sur votre appareil. Sur Android, vous pouvez aussi vous connecter avec Google pour retrouver votre progression sur tous vos appareils."),
        ],
        "cta_title": ["Votre premier mot", "vous attend."],
        "cta_sub": "Gratuit à télécharger. Une minute par jour.",
        "qr_title": "Sur un ordinateur ?",
        "qr_text": "Scannez ce code avec l’appareil photo de votre téléphone pour obtenir l’app.",
        "foot_tag": "Un nouveau mot par jour, son histoire, et des jeux pour le retenir.",
        "foot_app": "L’app", "foot_help": "Aide", "foot_lang": "Langue",
        "terms": "Conditions d’utilisation", "privacy": "Confidentialité", "support": "Assistance", "contact": "Contact",
        "rights": "Bovary est une application de Vik Studios.",
        "alt_phone": "Écran de l’application Bovary : {}",
        "alt_mascot": "Bovary, la goutte d’encre mascotte",
    },
}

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


def art(name, cls, alt="", lazy=True):
    loading = ' loading="lazy"' if lazy else ""
    return f'<img class="art {cls}" src="/img/art-{name}.webp" alt="{e(alt)}"{loading} decoding="async">'


def topic_tile(key):
    img = HERE / "img" / f"topic-{key}.webp"
    if img.exists():
        return f'<img src="/img/topic-{key}.webp" alt="" loading="lazy" decoding="async">'
    glyph = {"character": "Aa", "society": "&#9775;"}.get(key, "Aa")
    return f'<span class="glyph glyph-{key}">{glyph}</span>'


def page(lang):
    t = T[lang]
    other = "fr" if lang == "en" else "en"
    url = SITE + t["path"]
    ids = ["how", "topics", "games", "faq"]
    nav = "".join(f'<a href="#{i}">{e(n)}</a>' for i, n in zip(ids, t["nav"]))
    chips = "".join(f'<span class="chip c{k}">{e(w)}</span>' for k, w in enumerate(t["chips"]))
    facts = "".join(f"<li>{e(f)}</li>" for f in t["facts"])
    phones = "".join(f'<figure class="p{k}"><figcaption>{e(c)}</figcaption>{phone(lang, n, t["alt_phone"].format(c))}</figure>'
                     for k, (n, c) in enumerate(t["phones"]))
    steps = "".join(f'<li><span class="num">0{k + 1}</span><div><h3>{e(h)}</h3><p>{e(p)}</p></div></li>'
                    for k, (h, p) in enumerate(t["steps"]))
    topics = "".join(f'<li class="topic t-{k}">{topic_tile(k)}<div><strong>{e(t["topic_names"][k])}</strong>'
                     f'<span>{n} {e(t["words"])}</span></div>{"" if k == "emotions" else "<em>Premium</em>"}</li>'
                     for k, n in TOPICS)
    feats = "".join(f'<article class="feat f-{n}"><div class="feat-pic">{phone(lang, n, t["alt_phone"].format(h))}'
                    f'{art(m, "feat-mascot")}</div><h3>{e(h)}</h3><p>{e(p)}</p></article>'
                    for n, m, h, p in t["feats"])
    faq = "".join(f'<details{" open" if k == 0 else ""}><summary>{e(q)}</summary><p>{e(a)}</p></details>'
                  for k, (q, a) in enumerate(t["faq"]))
    ld = [
        {"@context": "https://schema.org", "@type": "Organization", "@id": SITE + "/#org", "name": "Vik Studios",
         "url": SITE, "logo": SITE + "/img/icon-512.png", "email": EMAIL},
        {"@context": "https://schema.org", "@type": "WebSite", "@id": SITE + "/#website", "name": "Bovary", "url": SITE,
         "inLanguage": t["html_lang"], "publisher": {"@id": SITE + "/#org"}},
        {"@context": "https://schema.org", "@type": "MobileApplication", "name": "Bovary",
         "operatingSystem": "iOS 17, Android 8", "applicationCategory": "EducationalApplication",
         "description": t["description"], "image": SITE + "/img/icon-512.png", "downloadUrl": GET,
         "offers": {"@type": "Offer", "price": "0", "priceCurrency": "EUR"}, "publisher": {"@id": SITE + "/#org"}},
        {"@context": "https://schema.org", "@type": "FAQPage", "mainEntity": [
            {"@type": "Question", "name": q, "acceptedAnswer": {"@type": "Answer", "text": a}} for q, a in t["faq"]]},
    ]
    ld_html = "\n".join(f'<script type="application/ld+json">{json.dumps(x, ensure_ascii=False)}</script>' for x in ld)
    return f"""<!doctype html>
<html lang="{t['html_lang']}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{e(t['title'])}</title>
<meta name="description" content="{e(t['description'])}">
<link rel="canonical" href="{url}">
<link rel="alternate" hreflang="en" href="{SITE}/">
<link rel="alternate" hreflang="fr" href="{SITE}/fr/">
<link rel="alternate" hreflang="x-default" href="{SITE}/">
<meta name="theme-color" content="#209D90">
<meta name="apple-itunes-app" content="app-name=Bovary">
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
<link rel="icon" href="/img/icon-192.png" sizes="192x192">
<link rel="apple-touch-icon" href="/img/icon-180.png">
<link rel="preconnect" href="https://fonts.googleapis.com">
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Roboto+Slab:wght@600;700;800&family=Roboto:wght@400;500;700&family=Caveat+Brush&display=swap">
<link rel="stylesheet" href="/style.css">
{ld_html}
</head>
<body>
<header class="top">
<div class="wrap bar">
<a class="logo" href="{t['path']}"><img src="/img/icon-64.png" width="32" height="32" alt="">Bovary</a>
<nav class="menu">{nav}</nav>
<div class="right">
<a class="lang" href="{T[other]['path']}" hreflang="{other}" lang="{other}">{other.upper()}</a>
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
{art('hero', 'hero-mascot', t['alt_mascot'], lazy=False)}
{chips}
</div>
</div>
</section>

<section class="band" id="how">
<div class="wrap">
<h2 class="center">{e(t['phones_title'])}</h2>
<div class="trio">{phones}</div>
</div>
</section>

<section class="steps-sec">
<div class="wrap steps-grid">
<div class="steps-pic">
{phone(lang, 'games', t['alt_phone'].format(t['hand_games']))}
{art('detective', 'steps-mascot')}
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
{art('run', 'games-mascot', t['alt_mascot'])}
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
{art('hearts', 'cta-mascot', t['alt_mascot'])}
</div>
</section>
</main>

<footer class="foot">
<div class="wrap foot-grid">
<div>
<a class="logo" href="{t['path']}"><img src="/img/icon-64.png" width="32" height="32" alt="">Bovary</a>
<p>{e(t['foot_tag'])}</p>
</div>
<div><h4>{e(t['foot_app'])}</h4><a href="{GET}" rel="noopener">{e(t['get'])}</a><a href="#how">{e(t['nav'][0])}</a><a href="#topics">{e(t['nav'][1])}</a><a href="#faq">FAQ</a></div>
<div><h4>{e(t['foot_help'])}</h4><a href="{SUPPORT}">{e(t['support'])}</a><a href="mailto:{EMAIL}">{e(t['contact'])}</a><a href="{TERMS}">{e(t['terms'])}</a><a href="{PRIVACY}">{e(t['privacy'])}</a></div>
<div><h4>{e(t['foot_lang'])}</h4><a href="/" hreflang="en">English</a><a href="/fr/" hreflang="fr">Français</a></div>
</div>
<div class="wrap legal">© 2026 Vik Studios · {e(t['rights'])}</div>
</footer>
</body>
</html>
"""


def main():
    if OUT.exists():
        shutil.rmtree(OUT)
    (OUT / "fr").mkdir(parents=True)
    shutil.copytree(HERE / "img", OUT / "img")
    shutil.copy(HERE / "style.css", OUT / "style.css")
    if (HERE / "og.jpg").exists():
        shutil.copy(HERE / "og.jpg", OUT / "og.jpg")
    (OUT / "index.html").write_text(page("en"))
    (OUT / "fr" / "index.html").write_text(page("fr"))
    (OUT / "robots.txt").write_text(f"User-agent: *\nAllow: /\nSitemap: {SITE}/sitemap.xml\n")
    urls = "".join(
        f'<url><loc>{SITE}{p}</loc><xhtml:link rel="alternate" hreflang="en" href="{SITE}/"/>'
        f'<xhtml:link rel="alternate" hreflang="fr" href="{SITE}/fr/"/></url>' for p in ("/", "/fr/"))
    (OUT / "sitemap.xml").write_text(
        '<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9" '
        f'xmlns:xhtml="http://www.w3.org/1999/xhtml">{urls}</urlset>\n')
    (OUT / "404.html").write_text(
        '<!doctype html><meta charset="utf-8"><meta http-equiv="refresh" content="0; url=/"><title>Bovary</title>')
    print("wrote", OUT)


if __name__ == "__main__":
    main()
