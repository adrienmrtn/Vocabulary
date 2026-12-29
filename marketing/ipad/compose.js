// The iPad pictures of the App Store page, 2064 x 2752: a headline of ipad.json over a real capture of the app.
//   node marketing/ipad/compose.js <captures> <out>      captures/<language>/<shot>.png -> out/<locale>/ipad_1.png
const { chromium } = require('playwright');
const fs = require('fs'), path = require('path');
const c = JSON.parse(fs.readFileSync(path.join(__dirname, 'ipad.json'), 'utf8'));
const [shots, out] = process.argv.slice(2).map((p) => path.resolve(p));
const FONTS = 'https://fonts.googleapis.com/css2?family=Figtree:wght@700&family=Noto+Sans:wght@700&family=Noto+Sans+Arabic:wght@700'
  + '&family=Noto+Sans+Hebrew:wght@700&family=Noto+Sans+JP:wght@700&family=Noto+Sans+KR:wght@700&family=Noto+Sans+SC:wght@700&family=Noto+Sans+TC:wght@700&display=swap';
const EAST = { ko: 'Noto Sans KR', 'zh-Hans': 'Noto Sans SC', 'zh-Hant': 'Noto Sans TC' };
const page = (code, board, picture) => {
  const [ground, ink, accent] = c.looks[board.look], [one, two] = c.titles[code][board.shot].split('|');
  return `<!doctype html><html lang="${code}"><meta charset="utf-8"><link rel="stylesheet" href="${FONTS}"><style>
body{margin:0;width:1032px;height:1376px;background:${ground};overflow:hidden;position:relative}
h1{position:absolute;left:60px;right:60px;top:0;height:236px;margin:0;display:flex;flex-direction:column;align-items:center;justify-content:center;text-align:center;
 font:700 70px/1.14 Figtree,'Noto Sans','Noto Sans Arabic','Noto Sans Hebrew','${EAST[code] || 'Noto Sans JP'}',sans-serif;letter-spacing:${['ar', 'he', 'ja', 'ko'].includes(code) || code.startsWith('zh') ? 0 : -0.02}em;color:${ink}}
h1 span{white-space:nowrap}h1 span+span{color:${accent}}
div{position:absolute;left:111px;top:240px;width:780px;height:1040px;border:15px solid #15161B;border-radius:46px;overflow:hidden;background:#000;box-shadow:0 26px 60px rgba(0,0,0,.28),0 0 0 2px rgba(255,255,255,.14)}
img{width:100%;height:100%;display:block}</style>
<h1 dir="${['ar', 'he'].includes(code) ? 'rtl' : 'ltr'}"><span>${one}</span><span>${two || ''}</span></h1><div><img src="file://${picture}"></div></html>`;
};
(async () => {
  const browser = await chromium.launch(), bad = [];
  const tab = await browser.newPage({ viewport: { width: 1032, height: 1376 }, deviceScaleFactor: 2 });
  tab.on('requestfailed', (r) => bad.push('could not load ' + r.url()));
  fs.mkdirSync(out, { recursive: true });
  for (const [code, locale] of Object.entries(c.locales)) {
    const from = path.join(shots, (c.screens_from || {})[code] || code);
    if (!fs.existsSync(from)) { console.log('no captures for', code); continue; }
    fs.mkdirSync(path.join(out, locale), { recursive: true });
    let n = 0;
    for (const board of c.boards) {
      const picture = path.join(from, board.shot + '.png'); n += 1;
      if (!fs.existsSync(picture)) { bad.push(`${code}: no ${board.shot}`); continue; }
      const file = path.join(out, 'page.html'); fs.writeFileSync(file, page(code, board, picture));
      await tab.goto('file://' + file, { waitUntil: 'networkidle' }); await tab.evaluate(() => document.fonts.ready);
      // The longest line decides the size of both.
      const size = await tab.evaluate(() => {
        const h = document.querySelector('h1'), wide = Math.max(...[...h.children].map((s) => s.getBoundingClientRect().width));
        const s = Math.min(70, Math.floor(70 * 912 / wide)); h.style.fontSize = s + 'px'; return s; });
      if (size < 46) bad.push(`${code}: small title on ${board.shot} (${size})`);
      await tab.screenshot({ path: path.join(out, locale, `ipad_${n}.png`) });
    }
  }
  fs.rmSync(path.join(out, 'page.html'), { force: true });
  for (const [to, code] of Object.entries(c.copies || {})) {
    const from = path.join(out, c.locales[code]); if (fs.existsSync(from)) fs.cpSync(from, path.join(out, to), { recursive: true });
  }
  await browser.close();
  if (bad.length) { console.error('PROBLEMS\n' + bad.join('\n')); process.exitCode = 1; }
})();
