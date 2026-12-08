const puppeteer = require('puppeteer-core');
(async () => {
  const browser = await puppeteer.launch({ executablePath: process.env.CHROME_PATH || '/usr/bin/google-chrome', headless: 'new', args: ['--no-sandbox','--disable-gpu'] });
  const sizes = [[420,900],[1400,700],[900,1000],[375,667],[1920,1080]];
  for (const [w,h] of sizes){
    const page = await browser.newPage();
    await page.setViewport({width:w, height:h});
    await page.goto('file://' + require('path').resolve(__dirname, '..', 'index.html'));
    await new Promise(r=>setTimeout(r,150));
    const rect = await page.evaluate(() => {
      const el = document.getElementById('board-wrap');
      const r = el.getBoundingClientRect();
      return { w: r.width, h: r.height };
    });
    console.log(`viewport ${w}x${h} -> board-wrap ${rect.w.toFixed(1)} x ${rect.h.toFixed(1)}  diff=${(rect.w-rect.h).toFixed(1)}`);
    await page.close();
  }
  await browser.close();
})();
