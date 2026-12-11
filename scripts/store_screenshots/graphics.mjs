#!/usr/bin/env node
// Makes the Play Store feature graphic (1024x500, one per locale) and, on request, a candidate
// hi-res icon (512x512), in the same brand system as the phone screenshots (brand.mjs).
//
//   node scripts/store_screenshots/graphics.mjs --raw build/storeShots/raw --out fastlane/metadata/android
//        [--locales en-US,ar] [--contact <dir>]
//   node scripts/store_screenshots/graphics.mjs --icon --out /tmp/graphics
//
// Feature graphic: for every fastlane locale in captions.json it writes
// <out>/<locale>/images/featureGraphic.png — or, when --out is not the fastlane metadata
// directory, <out>/<locale>/featureGraphic.png. The text side (left, or right in an RTL locale)
// carries the app icon, the "Nimaz" wordmark, the gold bar and the locale's Home headline from
// captions.json; the other side holds the locale's own Home and Mushaf renders in the phone frame,
// tilted and bleeding off the bottom edge. The headline is measured at decreasing sizes and set at
// the largest that fits its column, so a long translation shrinks rather than clips. Everything
// that matters stays clear of the outer 6%, which some Play surfaces crop. With --contact it also
// writes feature-graphics.png, every locale's banner stacked, for review.
//
// Icon (--icon): icon-candidate.png, a full-bleed 512x512 32-bit PNG (Play applies its own mask)
// — the launcher's existing mark (mipmap-xxxhdpi/ic_launcher_foreground.webp) on the screenshot
// background with a corner medallion — and icon-compare.png, the current ic_launcher-playstore.png
// beside it, each square and circle-masked. It is a candidate for review, so it is never written
// into fastlane; replacing the real icon is a separate, deliberate change.
import fs from 'node:fs';
import path from 'node:path';
import {
  ROOT, FASTLANE, args, captionsConfig, launchBrowser, b64, esc, fontFaces, FONT_PROBES, typeFor,
  background, ornament, PHONE_CSS, PHONE_BEZEL, STATUS_H, phone, FILL_STATUS_BAR, clockFor,
} from './brand.mjs';

const FG_W = 1024, FG_H = 500;
const SAFE = 0.06; // the share of each edge kept free of key content
const STORE_ICON = path.join(ROOT, 'app/src/main/ic_launcher-playstore.png');
const MARK = path.join(ROOT, 'app/src/main/res/mipmap-xxxhdpi/ic_launcher_foreground.webp');

// The two phones: [screen id, centre x as a share of the width, top y, rotation, z-order].
// The text side is mirrored for RTL, so these are flipped too.
const PHONE_SCALE = 0.375;
const PHONES = [
  { id: 'mushaf', x: 0.82, top: 44, deg: 5, z: 1 },
  { id: 'home', x: 0.655, top: 78, deg: -6, z: 2 },
];

function featurePage({ caption, rtl, lang, fonts, icon, shots }) {
  const { head, lh } = typeFor(lang, rtl);
  const padX = Math.round(FG_W * SAFE), padY = Math.round(FG_H * SAFE);
  const textW = 456;
  const phoneW = 680;
  const phones = PHONES.map((p, i) => {
    const cx = (rtl ? 1 - p.x : p.x) * FG_W;
    const deg = rtl ? -p.deg : p.deg;
    const style = `z-index:${p.z};left:${(cx - phoneW / 2).toFixed(1)}px;top:${p.top}px;transform:rotate(${deg}deg) scale(${PHONE_SCALE})`;
    return phone({ shot: shots[i].shot, clock: shots[i].clock, attrs: ` style="${style}"` });
  }).join('\n');
  const glowX = (rtl ? 1 - 0.76 : 0.76) * 100;
  return `<!doctype html><html lang="${lang}" dir="${rtl ? 'rtl' : 'ltr'}"><head><meta charset="utf-8"><style>
${fonts}
*{margin:0;padding:0;box-sizing:border-box}
html,body{width:${FG_W}px;height:${FG_H}px;overflow:hidden}
body{position:relative;background:
  radial-gradient(420px 360px at ${glowX}% 62%, rgba(20,184,166,.26), transparent 70%),${background(rtl, 0.5)};}
.orn{position:absolute;inset:0;width:${FG_W}px;height:${FG_H}px}
.txt{position:absolute;top:${padY}px;bottom:${padY}px;${rtl ? 'right' : 'left'}:${padX + 8}px;width:${textW}px;
  display:flex;flex-direction:column;justify-content:center;text-align:${rtl ? 'right' : 'left'}}
.brand{display:flex;align-items:center;gap:18px;margin-bottom:34px}
.brand img{width:74px;height:74px;border-radius:22%;box-shadow:0 8px 22px rgba(0,0,0,.35),0 0 0 1px rgba(255,255,255,.08)}
.brand span{font-family:'Outfit';font-weight:700;font-size:52px;letter-spacing:-0.5px;color:#FAFAF9;direction:ltr}
.bar{width:64px;height:6px;border-radius:3px;background:linear-gradient(90deg,#FACC15,#EAB308);margin-bottom:22px;${rtl ? 'margin-left:auto;' : ''}}
h1{text-wrap:balance;font-family:${head};font-weight:700;font-size:var(--hs,56px);line-height:${lh};color:#FAFAF9;letter-spacing:${rtl ? 0 : '-0.6px'}}
${PHONE_CSS}
.phone{position:absolute;width:${phoneW}px;transform-origin:50% 0}
</style></head><body>
${ornament({ W: FG_W, H: FG_H, r: FG_H * 0.9, corner: rtl ? 'tl' : 'tr', pitch: 56, bud: 3, stroke: 1.5 })}
<div class="txt" id="txt"><div class="brand"><img src="data:image/png;base64,${icon}"><span>Nimaz</span></div>
<div class="bar"></div><h1 id="h">${esc(caption)}</h1></div>
${phones}
<script>
(() => {
${FILL_STATUS_BAR}
const txt = document.getElementById('txt'), h = document.getElementById('h');
const fits = () => h.scrollWidth <= h.clientWidth + 0.5 && txt.scrollHeight <= txt.clientHeight + 0.5
  && h.getBoundingClientRect().height <= 3 * parseFloat(getComputedStyle(h).lineHeight) + 1;
// Pass 1 measures the headline at decreasing sizes; pass 2 keeps the largest that fits the
// column (no overflowing word, no more than three lines, the whole block inside the safe area).
window.layout = () => ready.then(() => {
  let hs = 56;
  for (; hs > 28; hs -= 2) { document.body.style.setProperty('--hs', hs + 'px'); if (fits()) break; }
  return { hs, ok: fits() };
});
const ready = Promise.all(${JSON.stringify(FONT_PROBES)}.map((f) => document.fonts.load(f, txt.textContent)))
  .then(() => document.fonts.ready).then(imagesLoaded).then(() => {
    document.body.style.setProperty('--sbh', (${STATUS_H} * (${phoneW} - ${PHONE_BEZEL}) / 1076).toFixed(2) + 'px');
    document.querySelectorAll('.phone').forEach(fillStatusBar);
  });
})();
</script></body></html>`;
}

function iconPage({ mark }) {
  const S = 512;
  // The mark's farthest opaque pixel is 124px from the centre of the 432px foreground; scale it
  // so that lands at 38% of the icon, well inside the circle Play's mask keeps.
  const size = 432 * ((S * 0.38) / 124);
  // The screenshot gradient ends in stone; on a square this small that reads muddy, so the icon
  // keeps the teal part of it, with a teal bloom behind the mark.
  return `<!doctype html><html><head><meta charset="utf-8"><style>
*{margin:0;padding:0;box-sizing:border-box}
html,body{width:${S}px;height:${S}px;overflow:hidden}
body{position:relative;background:
  radial-gradient(320px 320px at 46% 54%, rgba(20,184,166,.30), transparent 70%),
  radial-gradient(360px 300px at 15% 8%, rgba(20,184,166,.30), transparent 70%),
  linear-gradient(172deg,#0F4C48 0%,#0A3735 55%,#072A28 100%);}
.orn{position:absolute;inset:0;width:${S}px;height:${S}px}
.mark{position:absolute;width:${size.toFixed(1)}px;height:${size.toFixed(1)}px;left:${((S - size) / 2).toFixed(1)}px;top:${((S - size) / 2).toFixed(1)}px}
</style></head><body>
${ornament({ W: S, H: S, r: S * 0.56, corner: 'tr', buds: false, stroke: 2.5, strokeColor: 'rgba(234,179,8,0.22)' })}
<img class="mark" src="data:image/webp;base64,${mark}">
</body></html>`;
}

function comparePage({ current, candidate }) {
  const cell = (src, label, round) => `<figure><img src="data:image/png;base64,${src}" class="${round ? 'round' : ''}"><figcaption>${label}</figcaption></figure>`;
  return `<!doctype html><html><head><meta charset="utf-8"><style>
body{margin:0;padding:36px 40px;background:#1c1917;color:#d6d3d1;font:600 20px sans-serif}
.row{display:flex;gap:40px;margin-bottom:30px}h2{font-size:22px;margin:0 0 16px;color:#fafaf9}
figure{margin:0;text-align:center}img{width:256px;height:256px;display:block;border-radius:20%}img.round{border-radius:50%}
figcaption{margin-top:10px;font-weight:500;font-size:17px}</style></head><body>
<div class="row"><div><h2>Current</h2><div class="row">${cell(current, 'rounded square', false)}${cell(current, 'circle', true)}</div></div></div>
<div class="row"><div><h2>Candidate</h2><div class="row">${cell(candidate, 'rounded square', false)}${cell(candidate, 'circle', true)}</div></div></div>
</body></html>`;
}

async function main() {
  const o = args({ raw: path.join(ROOT, 'build/storeShots/raw'), out: FASTLANE }, ['icon']);
  const fastlane = path.resolve(o.out) === FASTLANE;
  const browser = await launchBrowser();
  const ctx = await browser.newContext({ viewport: { width: FG_W, height: FG_H }, deviceScaleFactor: 1 });
  const tab = await ctx.newPage();

  if (o.icon) {
    if (fastlane) throw new Error('--icon writes a candidate for review; give it an --out outside fastlane');
    fs.mkdirSync(o.out, { recursive: true });
    const file = path.join(o.out, 'icon-candidate.png');
    await tab.setViewportSize({ width: 512, height: 512 });
    await tab.setContent(iconPage({ mark: b64(MARK) }), { waitUntil: 'load' });
    // Play wants a 32-bit PNG for the icon, but a screenshot of an opaque page is encoded as
    // 24-bit RGB; re-encoding through a canvas writes the RGBA colour type.
    const rgb = (await tab.screenshot({ type: 'png' })).toString('base64');
    const rgba = await tab.evaluate(async (src) => {
      const img = new Image(); img.src = 'data:image/png;base64,' + src; await img.decode();
      const c = document.createElement('canvas'); c.width = img.naturalWidth; c.height = img.naturalHeight;
      c.getContext('2d').drawImage(img, 0, 0);
      return c.toDataURL('image/png').split(',')[1];
    }, rgb);
    fs.writeFileSync(file, Buffer.from(rgba, 'base64'));
    await tab.setViewportSize({ width: 680, height: 400 });
    await tab.setContent(comparePage({ current: b64(STORE_ICON), candidate: b64(file) }), { waitUntil: 'load' });
    await tab.screenshot({ path: path.join(o.out, 'icon-compare.png'), fullPage: true });
    console.log(`icon candidate -> ${file}`);
    await browser.close();
    return;
  }

  const cfg = captionsConfig();
  const fonts = fontFaces();
  const icon = b64(STORE_ICON);
  const wanted = o.locales ? o.locales.split(',') : Object.keys(cfg.locales);
  const files = [];
  let failed = false;
  for (const locale of wanted) {
    const lc = cfg.locales[locale];
    if (!lc) throw new Error(`unknown locale ${locale}`);
    const shots = PHONES.map((p) => {
      const screen = cfg.screens.find((s) => s.id === p.id);
      const raw = path.join(o.raw, lc.app, `${screen.raw}.png`);
      if (!fs.existsSync(raw)) throw new Error(`missing raw render ${raw}`);
      return { shot: b64(raw), clock: clockFor(lc.app, screen.clock) };
    });
    const caption = cfg.captions[lc.captions].home[0];
    const dir = fastlane ? path.join(o.out, locale, 'images') : path.join(o.out, locale);
    fs.mkdirSync(dir, { recursive: true });
    const file = path.join(dir, 'featureGraphic.png');
    await tab.setContent(featurePage({ caption, rtl: !!lc.rtl, lang: lc.captions, fonts, icon, shots }), { waitUntil: 'load' });
    const fit = await tab.evaluate(() => window.layout());
    if (!fit.ok) { console.error(`${locale}: the headline does not fit even at ${fit.hs}px`); failed = true; }
    await tab.screenshot({ path: file, type: 'png' });
    files.push({ locale, file });
    console.log(`${locale}: feature graphic (headline ${fit.hs}px) -> ${file}`);
  }
  if (o.contact) {
    fs.mkdirSync(o.contact, { recursive: true });
    const rows = files.map((f) => `<div>${f.locale}</div><img src="data:image/png;base64,${b64(f.file)}">`).join('');
    await tab.setViewportSize({ width: FG_W + 48, height: 600 });
    await tab.setContent(`<html><body style="margin:0;background:#1c1917;padding:20px 24px;font:600 22px sans-serif;color:#d6d3d1">
      ${rows}<style>div{margin:14px 0 8px}img{display:block;width:${FG_W}px;height:${FG_H}px}</style></body></html>`);
    await tab.screenshot({ path: path.join(o.contact, 'feature-graphics.png'), fullPage: true });
  }
  await browser.close();
  if (failed) process.exit(1);
}

main().catch((e) => { console.error(e); process.exit(1); });
