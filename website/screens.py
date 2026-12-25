"""Prepares what the website shows of the app, in every language: its screens
(website/img/<code>-<screen>.webp, drawn by marketing/screenshots/store.py), the
lessons' pictures of the wall (website/img/pic-<name>.webp) and
website/i18n/app.json, the words and titles that go with them.

    python3 website/screens.py            every language
    python3 website/screens.py fr ja      only these

Needs Playwright (NODE_PATH, or installed globally), Pillow and the network.
"""
import json
import subprocess
import sys
import tempfile
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from io import BytesIO
from pathlib import Path
from urllib.parse import quote

from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / "marketing" / "screenshots"))
import store  # noqa: E402

IMG = HERE / "img"
WALL = 10
SCREENS = ["feed", "lesson", "quiz", "duel", "stats", "home"]
RENDER = """
const { chromium } = require('playwright');
const jobs = JSON.parse(require('fs').readFileSync(process.argv[2]));
(async () => {
  const browser = await chromium.launch();
  const bad = [];
  await Promise.all([...Array(6)].map(async () => {
    const page = await browser.newPage({ viewport: { width: 390, height: 844 }, deviceScaleFactor: 1.6 });
    page.on('requestfailed', (r) => bad.push(r.url()));
    for (let job; (job = jobs.pop());) {
      await page.goto('file://' + job);
      await page.waitForSelector('body[data-ready]');
      await page.waitForLoadState('networkidle');
      await page.screenshot({ path: job.replace('.html', '.png') });
    }
  }));
  await browser.close();
  if (bad.length) { console.error(bad.join('\\n')); process.exit(1); }
})();
"""


def fetch(name):
    """A lesson's picture, small: from the app when it ships it, else from the storage."""
    out = IMG / f"pic-{name}.webp"
    if out.exists():
        return
    where = store.picture(name)
    with urllib.request.urlopen(quote(where, safe=":/%"), timeout=60) as r:
        im = Image.open(BytesIO(r.read())).convert("RGB")
    side = 480
    scale = max(side * .8 / im.width, side / im.height)
    im = im.resize((round(im.width * scale), round(im.height * scale)), Image.LANCZOS)
    left, top = (im.width - round(side * .8)) // 2, round((im.height - side) * .25)
    im.crop((left, top, left + round(side * .8), top + side)).save(out, quality=74, method=6)


def main():
    codes = sys.argv[1:] or list(store.LOCALES)
    known = HERE / "i18n" / "app.json"
    app = json.loads(known.read_text()) if known.exists() else {}
    names, jobs = set(), []
    with tempfile.TemporaryDirectory() as folder:
        for code in codes:
            lang, v, lessons, words = store.collect(code)
            by_id = {x["id"]: x for x in lessons}
            wall = [x for x in words if x["cover"]][:WALL]
            names |= {x["cover"] for x in wall}
            app[code] = {
                "wall": [[x["cover"], x["title"]] for x in wall],
                "speeches": [[cut, by_id[i]["title"], by_id[i]["hand"]] for i, cut in (("lincoln-gettysburg", "lincoln"), ("truth-akron", "truth"))],
                "texts": {k: t for k, t in lang.texts.items() if k.startswith("s_")},
            }
            made = {**store.screens(code), "duel": store.duel_screen(v)}
            for name in SCREENS:
                path = Path(folder) / f"{code}-{name}.html"
                body = f'<div dir="{"rtl" if code in store.RTL else "ltr"}">{made[name]}</div>'
                path.write_text(store.page(code, body, 390, 844))
                jobs.append(str(path))
        with ThreadPoolExecutor(8) as pool:
            list(pool.map(fetch, sorted(names)))
        script, todo = Path(folder) / "render.js", Path(folder) / "jobs.json"
        script.write_text(RENDER)
        todo.write_text(json.dumps(jobs))
        subprocess.run(["node", str(script), str(todo)], check=True)
        for job in jobs:
            shot = Path(job).with_suffix(".png")
            Image.open(shot).convert("RGB").save(IMG / f"{shot.stem}.webp", quality=78, method=6)
    for cut in ("king", "lincoln", "truth"):
        im = Image.open(next(f for f in (store.ASSETS / f"cut_{cut}.imageset").iterdir() if f.suffix != ".json")).convert("RGBA")
        im.thumbnail((760, 760) if cut == "king" else (180, 180))
        im.save(IMG / f"cut-{cut}.webp", quality=84, method=6)
    known.write_text(json.dumps(app, ensure_ascii=False, indent=1) + "\n")
    print(len(jobs), "screens,", len(names), "pictures")


if __name__ == "__main__":
    main()
