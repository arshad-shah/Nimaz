#!/usr/bin/env node
// Frames the raw store renders into Play Store phone screenshots (1080x1920).
//
//   node scripts/store_screenshots/compose.mjs --raw build/storeShots/raw --out fastlane/metadata/android
//        [--locales en-US,de-DE] [--contact <dir>]
//
// For every fastlane locale in captions.json it writes <out>/<locale>/images/phoneScreenshots/
// 1_<id>.png … 8_<id>.png — or, when --out is not the fastlane metadata directory, <out>/<locale>/
// — replacing the PNGs already there. With --contact it also writes contact-<locale>.png, all
// eight frames side by side, for review.
//
// Each frame is an HTML page rendered by headless Chromium (Playwright): the app's own brand
// colours and corner-medallion ornament, the caption in the app's fonts (Outfit + Plus Jakarta
// Sans; Amiri for Arabic, Noto Nastaliq for Urdu, shaped by the browser), and the raw render in a
// phone frame under a clean status bar. Chromium does the Arabic shaping and bidi, which is why
// this is HTML rather than Pillow. The brand pieces (fonts, background, ornament, phone frame) live
// in brand.mjs, shared with graphics.mjs (feature graphic, icon candidate).
import fs from 'node:fs';
import path from 'node:path';
import {
  ROOT, FASTLANE, args, captionsConfig, launchBrowser, b64, esc, fontFaces, FONT_PROBES, typeFor,
  background, ornament, PHONE_CSS, PHONE_BEZEL, STATUS_H, phone, FILL_STATUS_BAR, clockFor,
} from './brand.mjs';

function page({ shot, caption, rtl, lang, clock, fonts }) {
  const [headline, subline] = caption;
  const { head, body, lh, slh } = typeFor(lang, rtl);
  return `<!doctype html><html lang="${lang}" dir="${rtl ? 'rtl' : 'ltr'}"><head><meta charset="utf-8"><style>
${fonts}
*{margin:0;padding:0;box-sizing:border-box}
html,body{width:1080px;height:1920px;overflow:hidden}
body{position:relative;background:${background(rtl)};}
.orn{position:absolute;inset:0;width:1080px;height:1920px}
.cap{position:absolute;top:92px;left:84px;right:84px;text-align:${rtl ? 'right' : 'left'}}
.bar{width:72px;height:7px;border-radius:4px;background:linear-gradient(90deg,#FACC15,#EAB308);margin-bottom:30px;${rtl ? 'margin-left:auto;' : ''}}
h1{text-wrap:balance;font-family:${head};font-weight:700;font-size:var(--hs,74px);line-height:${lh};color:#FAFAF9;letter-spacing:${rtl ? 0 : '-0.8px'}}
p{text-wrap:pretty;font-family:${body};font-weight:500;font-size:var(--ss,33px);line-height:${slh};color:rgba(204,251,241,.86);margin-top:20px}
${PHONE_CSS}
.phone{position:absolute;left:50%;transform:translateX(-50%);bottom:48px;width:680px}
</style></head><body>
${ornament({ W: 1080, H: 1920, r: 1080 * 0.62, corner: rtl ? 'tl' : 'tr' })}
<div class="cap" id="cap"><div class="bar"></div><h1>${esc(headline)}</h1><p>${esc(subline)}</p></div>
${phone({ shot, clock })}
<script>
// One scope per page: setContent() reuses the window, so top-level consts would collide.
(() => {
${FILL_STATUS_BAR}
const GAP = 56, BOTTOM = 48, MAX_W = 680, BEZEL = ${PHONE_BEZEL};
const cap = document.getElementById('cap'), phone = document.querySelector('.phone');
const img = phone.querySelector('.shot');
const setType = (hs) => {
  document.body.style.setProperty('--hs', hs + 'px');
  document.body.style.setProperty('--ss', Math.max(27, Math.round(33 - (74 - hs) / 4)) + 'px');
};
// The phone's height for a given frame width, from the render's own aspect plus the status bar.
const widthFor = (top) => {
  const ratio = (img.naturalHeight + ${STATUS_H}) / img.naturalWidth;
  return Math.min(MAX_W, (1920 - BOTTOM - top - BEZEL) / ratio + BEZEL);
};
// Pass 1: for each candidate headline size, the widest phone that fits under the caption
// with a fixed GAP. compose.mjs picks one size and one width for the whole locale from these,
// so every frame in a set has the same type size and the same phone.
window.measure = () => ready.then(() => {
  const out = {};
  for (let hs = 74; hs >= 50; hs -= 2) { setType(hs); out[hs] = widthFor(cap.getBoundingClientRect().bottom + GAP); }
  return out;
});
// Pass 2: lay out at the chosen size; reports whether the caption still clears the phone.
window.layout = (hs, w) => ready.then(() => {
  setType(hs);
  phone.style.width = w.toFixed(1) + 'px';
  document.body.style.setProperty('--sbh', (${STATUS_H} * (w - BEZEL) / img.naturalWidth).toFixed(2) + 'px');
  const gap = phone.getBoundingClientRect().top - cap.getBoundingClientRect().bottom;
  return { ok: gap >= GAP - 0.5, gap };
});
const ready = Promise.all(${JSON.stringify(FONT_PROBES)}.map((f) => document.fonts.load(f, cap.textContent)))
  .then(() => document.fonts.ready).then(imagesLoaded).then(() => fillStatusBar(phone));
})();
</script></body></html>`;
}

async function main() {
  const o = args({ raw: path.join(ROOT, 'build/storeShots/raw'), out: FASTLANE });
  const cfg = captionsConfig();
  const fonts = fontFaces();
  const fastlane = path.resolve(o.out) === FASTLANE;
  const wanted = o.locales ? o.locales.split(',') : Object.keys(cfg.locales);
  const browser = await launchBrowser();
  const ctx = await browser.newContext({ viewport: { width: 1080, height: 1920 }, deviceScaleFactor: 1 });
  const tab = await ctx.newPage();
  let failed = false;
  for (const locale of wanted) {
    const lc = cfg.locales[locale];
    if (!lc) throw new Error(`unknown locale ${locale}`);
    const dir = fastlane ? path.join(o.out, locale, 'images/phoneScreenshots') : path.join(o.out, locale);
    fs.mkdirSync(dir, { recursive: true });
    for (const f of fs.readdirSync(dir)) if (f.endsWith('.png')) fs.unlinkSync(path.join(dir, f));
    const frames = cfg.screens.map((s, i) => {
      const raw = path.join(o.raw, lc.app, `${s.raw}.png`);
      if (!fs.existsSync(raw)) throw new Error(`missing raw render ${raw}`);
      const caption = cfg.captions[lc.captions][s.id];
      if (!caption) throw new Error(`no ${lc.captions} caption for ${s.id}`);
      const html = page({ shot: b64(raw), caption, rtl: !!lc.rtl, lang: lc.captions, clock: clockFor(lc.app, s.clock), fonts });
      return { html, file: path.join(dir, `${i + 1}_${s.id}.png`), id: s.id };
    });
    // Pass 1: measure every caption; choose the largest headline size at which every frame's
    // phone is at least MIN_W wide, and the phone width all eight frames can share at that size.
    const MIN_W = 610;
    const widths = [];
    for (const f of frames) {
      await tab.setContent(f.html, { waitUntil: 'load' });
      widths.push(await tab.evaluate(() => window.measure()));
    }
    const sizes = Object.keys(widths[0]).map(Number).sort((a, b) => b - a);
    const hs = sizes.find((h) => widths.every((w) => w[h] >= MIN_W)) ?? sizes[sizes.length - 1];
    const w = Math.min(...widths.map((x) => x[hs]));
    // Pass 2: render.
    const files = [];
    for (const f of frames) {
      await tab.setContent(f.html, { waitUntil: 'load' });
      const fit = await tab.evaluate(([h, ww]) => window.layout(h, ww), [hs, w]);
      if (!fit.ok) { console.error(`${locale} ${f.id}: caption is ${fit.gap.toFixed(0)}px from the phone`); failed = true; }
      await tab.screenshot({ path: f.file, type: 'png' });
      files.push(f.file);
    }
    console.log(`${locale}: ${files.length} screenshots (headline ${hs}px, phone ${w.toFixed(0)}px) -> ${dir}`);
    if (o.contact) {
      fs.mkdirSync(o.contact, { recursive: true });
      const cells = files.map((f) => `<img src="data:image/png;base64,${b64(f)}">`).join('');
      await tab.setViewportSize({ width: 2232, height: 540 });
      await tab.setContent(`<html><body style="margin:0;background:#1c1917;padding:20px 24px 24px;font:600 22px sans-serif;color:#d6d3d1">
        <div style="margin-bottom:14px">${locale}</div><div style="display:flex;gap:24px">${cells}</div>
        <style>img{width:252px;height:448px;border-radius:10px}</style></body></html>`);
      await tab.screenshot({ path: path.join(o.contact, `contact-${locale}.png`), fullPage: true });
      await tab.setViewportSize({ width: 1080, height: 1920 });
    }
  }
  await browser.close();
  if (failed) process.exit(1);
}

main().catch((e) => { console.error(e); process.exit(1); });
