const { chromium } = require('playwright');
(async () => {
  const b = await chromium.launch();
  const p = await b.newPage({ viewport: { width: 1000, height: 1020 }, deviceScaleFactor: 3 });
  await p.goto('file://' + __dirname + '/paywall.html');
  await p.waitForLoadState('networkidle');
  for (const id of ['trial', 'discount']) await p.locator('#' + id).screenshot({ path: __dirname + '/' + id + '.png' });
  await b.close();
})();
