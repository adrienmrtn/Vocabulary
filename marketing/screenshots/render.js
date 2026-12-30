// Saves the pages build.py wrote in marketing/screenshots/out as the App Store
// screenshots, 1290 x 2796, in fastlane/screenshots: one folder per App Store
// Connect locale.
//
//   node marketing/screenshots/render.js            every language
//   node marketing/screenshots/render.js fr ja      only these
//
// Needs Playwright, and the network for the fonts loaded from Google Fonts.
const { chromium } = require('playwright');
const fs = require('fs');
const path = require('path');

const LOCALES = {
  en: 'en-US', fr: 'fr-FR', es: 'es-ES', it: 'it', de: 'de-DE', 'pt-BR': 'pt-BR', 'pt-PT': 'pt-PT',
  nl: 'nl-NL', sv: 'sv', da: 'da', nb: 'no', fi: 'fi', pl: 'pl', cs: 'cs', sk: 'sk', sl: 'sl-SI',
  hr: 'hr', hu: 'hu', ro: 'ro', el: 'el', ru: 'ru', tr: 'tr', ar: 'ar-SA', he: 'he', ja: 'ja',
  ko: 'ko', 'zh-Hans': 'zh-Hans', 'zh-Hant': 'zh-Hant', 'es-419': 'es-MX', bg: 'bg', et: 'et', lv: 'lv', lt: 'lt',
};
const pages = path.join(__dirname, 'out');
const out = path.join(__dirname, '..', '..', 'fastlane', 'screenshots');
const wanted = process.argv.slice(2);

(async () => {
  const browser = await chromium.launch();
  const page = await browser.newPage({ viewport: { width: 430, height: 932 }, deviceScaleFactor: 3 });
  const problems = [];
  page.on('console', (m) => { if (m.type() === 'error') problems.push(m.text()); });
  page.on('pageerror', (e) => problems.push(String(e)));
  page.on('requestfailed', (r) => problems.push('could not load ' + r.url()));
  for (const [code, locale] of Object.entries(LOCALES)) {
    if (wanted.length && !wanted.includes(code)) continue;
    const folder = path.join(pages, code);
    // Google Play's own languages are only built for its set (store.py --play).
    if (!fs.existsSync(folder) && ['bg', 'et', 'lv', 'lt'].includes(code)) continue;
    if (!fs.existsSync(folder)) { problems.push(`no pages for ${code}: run build.py first`); continue; }
    fs.rmSync(path.join(out, locale), { recursive: true, force: true });
    fs.mkdirSync(path.join(out, locale), { recursive: true });
    for (const file of fs.readdirSync(folder).filter((f) => f.endsWith('.html')).sort()) {
      await page.goto('file://' + path.join(folder, file));
      await page.waitForSelector('body[data-ready]');
      await page.waitForLoadState('networkidle');
      await page.locator('#shot').screenshot({ path: path.join(out, locale, file.replace('.html', '.png')) });
    }
    console.log(code, '->', locale);
  }
  await browser.close();
  // Regional App Store languages the app has no catalogue of their own for take the nearest set.
  const copies = { 'en-AU': 'en-US', 'en-CA': 'en-US', 'en-GB': 'en-US' };
  for (const [to, from] of Object.entries(copies)) {
    if (fs.existsSync(path.join(out, from))) {
      fs.rmSync(path.join(out, to), { recursive: true, force: true });
      fs.cpSync(path.join(out, from), path.join(out, to), { recursive: true });
    }
  }
  if (problems.length) { console.error(problems.join('\n')); process.exit(1); }
})();
