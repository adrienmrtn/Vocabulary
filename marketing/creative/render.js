// Saves the pages build.py wrote in marketing/creative/out as PNG, without
// transparency, at the App Store sizes: header 3840 x 1646, search 3840 x 2560.
//
//   node marketing/creative/render.js          every language built
//   node marketing/creative/render.js fr       only these
const { chromium } = require('playwright');
const fs = require('fs');
const path = require('path');

const SIZES = { header: [1920, 823], search: [1920, 1280] };
const pages = path.join(__dirname, 'out');
const wanted = process.argv.slice(2);

(async () => {
  const browser = await chromium.launch();
  const problems = [];
  for (const code of fs.readdirSync(pages)) {
    if (wanted.length && !wanted.includes(code)) continue;
    for (const file of fs.readdirSync(path.join(pages, code)).filter((f) => f.endsWith('.html'))) {
      const [width, height] = SIZES[file.split('_')[0]];
      const page = await browser.newPage({ viewport: { width, height }, deviceScaleFactor: 2 });
      page.on('pageerror', (e) => problems.push(String(e)));
      page.on('requestfailed', (r) => problems.push('could not load ' + r.url()));
      await page.goto('file://' + path.join(pages, code, file));
      await page.waitForSelector('body[data-ready]');
      await page.waitForLoadState('networkidle');
      // JPEG-free and opaque: the page has a solid background, and omitBackground stays off.
      await page.locator('#shot').screenshot({ path: path.join(pages, code, file.replace('.html', '.png')) });
      await page.close();
    }
  }
  await browser.close();
  if (problems.length) { console.error(problems.join('\n')); process.exit(1); }
})();
