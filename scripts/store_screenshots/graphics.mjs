#!/usr/bin/env node
// Makes the Play Store feature graphic (1024x500, one per locale) and the app icon (launcher and
// store, 512x512), in the same brand system as the phone screenshots (brand.mjs).
//
//   node scripts/store_screenshots/graphics.mjs --raw build/storeShots/raw --out fastlane/metadata/android
//        [--locales en-US,ar] [--contact <dir>]
//   node scripts/store_screenshots/graphics.mjs --icon --out /tmp/graphics [--was <old 512 png>]
//   node scripts/store_screenshots/graphics.mjs --launcher app/src/main/res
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
// Icon (--icon --out <dir>): icon-candidate.png, the 512x512 full-bleed 32-bit PNG for the listing
// (Play applies its own mask) — the launcher's mark (mipmap-xxxhdpi/ic_launcher_foreground.webp)
// on the icon background — icon-compare.png, it beside the committed ic_launcher-playstore.png (or
// --was <png>), rounded-square and circle-masked, and launcher-preview.png, the adaptive icon under
// three launcher masks plus the legacy icons. Review sheets only: never written into fastlane.
//
// Launcher (--launcher <res dir>, normally app/src/main/res): writes the same icon into the app —
// ic_launcher_background.webp at every density (the adaptive icon's background layer: gradient and
// glow, laid out so the 72dp a launcher shows matches the store icon; the foreground layer already
// carries the mark and is left untouched), the legacy pre-26 ic_launcher.webp (rounded square) and
// ic_launcher_round.webp (circle) at every density, and ../ic_launcher-playstore.png. A change to
// the icon is one command, and the launcher and the listing cannot drift apart.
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

// The icon background for a canvas of C css px whose "design square" (the part that shows) is
// the centred D x D: the teal part of the screenshot gradient — the full one ends in stone, which
// reads muddy this small — with a teal bloom centred on the mark. Positions are in canvas pixels,
// so an adaptive background layer (C = 108, D = 72) continues the same picture into its bleed.
function iconBackground(C, D) {
  const o = (C - D) / 2, k = D / 512;
  const at = (fx, fy) => `${(o + fx * D).toFixed(2)}px ${(o + fy * D).toFixed(2)}px`;
  // A 172deg gradient line is C·(|sin|+|cos|) long; the stops sit on D's share of it.
  const L = Math.abs(Math.sin((172 * Math.PI) / 180)) + Math.abs(Math.cos((172 * Math.PI) / 180));
  const stop = (f) => `${(L * (o + f * D)).toFixed(2)}px`;
  return `radial-gradient(${320 * k}px ${320 * k}px at ${at(0.46, 0.54)}, rgba(20,184,166,.30), transparent 70%),
  radial-gradient(${360 * k}px ${300 * k}px at ${at(0.15, 0.08)}, rgba(20,184,166,.30), transparent 70%),
  linear-gradient(172deg,#0F4C48 ${stop(0)},#0A3735 ${stop(0.55)},#072A28 ${stop(1)})`;
}
// The mark's farthest opaque pixel is 124px from the centre of the 432px foreground; scale it so
// that lands at 38% of the icon, well inside the circle Play's mask keeps.
const markSize = (D) => 432 * ((D * 0.38) / 124);

// A page of C x C css px: the background, plus the mark when `mark` is given, in `shape` —
// 'square' (full bleed), 'legacy' (the pre-26 rounded square, inset as Android Studio's are) or
// 'round'. `adaptive` lays the background out as a 108dp layer whose middle 72dp shows.
function iconPage({ C, mark = null, shape = 'square', adaptive = false }) {
  const inset = shape === 'legacy' ? C / 12 : shape === 'round' ? C / 24 : 0;
  const box = C - 2 * inset;
  const D = adaptive ? (C * 72) / 108 : box;
  const radius = shape === 'legacy' ? `${(box * 0.15).toFixed(2)}px` : shape === 'round' ? '50%' : '0';
  const shadow = shape === 'square' ? 'none' : `0 ${C / 96}px ${C / 48}px rgba(0,0,0,.35)`;
  const m = markSize(D);
  return `<!doctype html><html><head><meta charset="utf-8"><style>
*{margin:0;padding:0;box-sizing:border-box}
html,body{width:${C}px;height:${C}px;overflow:hidden;background:transparent}
.box{position:absolute;left:${inset}px;top:${inset}px;width:${box}px;height:${box}px;border-radius:${radius};overflow:hidden;
  box-shadow:${shadow};background:${iconBackground(box, D)}}
.mark{position:absolute;width:${m.toFixed(2)}px;height:${m.toFixed(2)}px;left:${((box - m) / 2).toFixed(2)}px;top:${((box - m) / 2).toFixed(2)}px}
</style></head><body><div class="box">${mark ? `<img class="mark" src="data:image/webp;base64,${mark}">` : ''}</div></body></html>`;
}

// Screenshots `html` (C x C css px) at `scale` device pixels per css px and re-encodes it through a
// canvas as `type`: that keeps the alpha channel (Play wants a 32-bit PNG; legacy icons are
// shaped) and is the only way to get WebP out of Chromium.
async function renderIcon(browser, html, C, scale, type = 'image/png') {
  const ctx = await browser.newContext({ viewport: { width: C, height: C }, deviceScaleFactor: scale });
  const tab = await ctx.newPage();
  await tab.setContent(html, { waitUntil: 'load' });
  const shot = (await tab.screenshot({ type: 'png', omitBackground: true })).toString('base64');
  const out = await tab.evaluate(async ([src, t]) => {
    const img = new Image(); img.src = 'data:image/png;base64,' + src; await img.decode();
    const c = document.createElement('canvas'); c.width = img.naturalWidth; c.height = img.naturalHeight;
    c.getContext('2d').drawImage(img, 0, 0);
    return c.toDataURL(t, 1).split(',')[1];
  }, [shot, type]);
  await ctx.close();
  return Buffer.from(out, 'base64');
}

const DENSITIES = { mdpi: 1, hdpi: 1.5, xhdpi: 2, xxhdpi: 3, xxxhdpi: 4 };

// The adaptive icon (background + foreground layers, stacked as a launcher does) under three
// launcher masks, the whole 108dp canvas with the 66dp safe zone, and the legacy icons.
function previewPage({ bg, fg, legacy, round, store }) {
  const squircle = (n) => { // |x|^4 + |y|^4 = 1
    let d = '';
    for (let i = 0; i <= 96; i++) {
      const t = (i / 96) * 2 * Math.PI, c = Math.cos(t), sn = Math.sin(t);
      const x = Math.sign(c) * Math.abs(c) ** 0.5, y = Math.sign(sn) * Math.abs(sn) ** 0.5;
      d += `${i ? 'L' : 'M'}${(((x + 1) * n) / 2).toFixed(1)},${(((y + 1) * n) / 2).toFixed(1)}`;
    }
    return `path('${d}Z')`;
  };
  const layers = (mask, label) => `<figure><div class="ad" style="${mask}"><img src="data:image/webp;base64,${bg}"><img src="data:image/webp;base64,${fg}"></div><figcaption>${label}</figcaption></figure>`;
  const img = (src, t, size, label) => `<figure><img style="width:${size}px;height:${size}px" src="data:${t};base64,${src}"><figcaption>${label}</figcaption></figure>`;
  return `<!doctype html><html><head><meta charset="utf-8"><style>
body{margin:0;padding:30px 36px;background:#1c1917;color:#d6d3d1;font:600 20px sans-serif;width:1040px}
h2{font-size:21px;margin:8px 0 14px;color:#fafaf9}.row{display:flex;gap:30px;align-items:flex-end;margin-bottom:26px;flex-wrap:wrap}
figure{margin:0;text-align:center}figcaption{margin-top:8px;font-weight:500;font-size:15px}
.ad{position:relative;width:192px;height:192px;overflow:hidden}
.ad img{position:absolute;width:288px;height:288px;left:-48px;top:-48px}
.full{position:relative;width:288px;height:288px}.full img{position:absolute;inset:0;width:288px;height:288px}
.full .safe{position:absolute;left:56px;top:56px;width:176px;height:176px;border-radius:50%;border:2px dashed rgba(250,204,21,.8)}
.full .vis{position:absolute;left:48px;top:48px;width:192px;height:192px;border:1px solid rgba(255,255,255,.5)}
.light{background:#e7e5e4;padding:16px 20px;border-radius:12px;color:#292524}</style></head><body>
<h2>Adaptive icon (API 26+): background + foreground layers under launcher masks</h2>
<div class="row">${layers('border-radius:50%', 'circle')}${layers(`clip-path:${squircle(192)}`, 'squircle')}${layers('border-radius:22%', 'rounded square')}
<figure><div class="full"><img src="data:image/webp;base64,${bg}"><img src="data:image/webp;base64,${fg}"><div class="vis"></div><div class="safe"></div></div>
<figcaption>108dp canvas: 72dp shown (box), 66dp safe zone</figcaption></figure></div>
<h2>Legacy (pre-26) at xxxhdpi 192px and mdpi 48px; Play Store 512px</h2>
<div class="row">${img(legacy, 'image/webp', 192, 'ic_launcher')}${img(round, 'image/webp', 192, 'ic_launcher_round')}
${img(legacy, 'image/webp', 48, '48px')}${img(round, 'image/webp', 48, '48px')}${img(store, 'image/png', 192, 'ic_launcher-playstore (shown at 192)')}</div>
<div class="row light">${img(legacy, 'image/webp', 96, 'on a light wallpaper')}${img(round, 'image/webp', 96, '')}</div>
</body></html>`;
}

function comparePage({ current, candidate }) {
  const cell = (src, label, round) => `<figure><img src="data:image/png;base64,${src}" class="${round ? 'round' : ''}"><figcaption>${label}</figcaption></figure>`;
  return `<!doctype html><html><head><meta charset="utf-8"><style>
body{margin:0;padding:36px 40px;background:#1c1917;color:#d6d3d1;font:600 20px sans-serif}
.row{display:flex;gap:40px;margin-bottom:30px}h2{font-size:22px;margin:0 0 16px;color:#fafaf9}
figure{margin:0;text-align:center}img{width:256px;height:256px;display:block;border-radius:20%}img.round{border-radius:50%}
figcaption{margin-top:10px;font-weight:500;font-size:17px}</style></head><body>
<div class="row"><div><h2>Before</h2><div class="row">${cell(current, 'rounded square', false)}${cell(current, 'circle', true)}</div></div></div>
<div class="row"><div><h2>After</h2><div class="row">${cell(candidate, 'rounded square', false)}${cell(candidate, 'circle', true)}</div></div></div>
</body></html>`;
}

async function main() {
  const o = args({ raw: path.join(ROOT, 'build/storeShots/raw'), out: FASTLANE }, ['icon']);
  const fastlane = path.resolve(o.out) === FASTLANE;
  const browser = await launchBrowser();
  const ctx = await browser.newContext({ viewport: { width: FG_W, height: FG_H }, deviceScaleFactor: 1 });
  const tab = await ctx.newPage();

  if (o.icon || o.launcher) {
    const mark = b64(MARK);
    const before = b64(o.was || STORE_ICON); // read before --launcher replaces it
    const store = await renderIcon(browser, iconPage({ C: 512, mark }), 512, 1);
    const bgAt = (s) => renderIcon(browser, iconPage({ C: 108, adaptive: true }), 108, s, 'image/webp');
    const legacyAt = (s, shape) => renderIcon(browser, iconPage({ C: 48, mark, shape }), 48, s, 'image/webp');
    if (o.launcher) {
      for (const [d, s] of Object.entries(DENSITIES)) {
        const dir = path.join(o.launcher, `mipmap-${d}`);
        if (!fs.existsSync(dir)) throw new Error(`no ${dir}: --launcher takes the app's res directory`);
        fs.writeFileSync(path.join(dir, 'ic_launcher_background.webp'), await bgAt(s));
        fs.writeFileSync(path.join(dir, 'ic_launcher.webp'), await legacyAt(s, 'legacy'));
        fs.writeFileSync(path.join(dir, 'ic_launcher_round.webp'), await legacyAt(s, 'round'));
      }
      fs.writeFileSync(path.join(o.launcher, '..', 'ic_launcher-playstore.png'), store);
      console.log(`launcher icons (${Object.keys(DENSITIES).join(', ')}) + ic_launcher-playstore.png -> ${o.launcher}`);
    }
    if (o.icon) {
      if (fastlane) throw new Error('--icon writes review sheets; give it an --out outside fastlane');
      fs.mkdirSync(o.out, { recursive: true });
      const file = path.join(o.out, 'icon-candidate.png');
      fs.writeFileSync(file, store);
      await tab.setViewportSize({ width: 680, height: 400 });
      await tab.setContent(comparePage({ current: before, candidate: store.toString('base64') }), { waitUntil: 'load' });
      await tab.screenshot({ path: path.join(o.out, 'icon-compare.png'), fullPage: true });
      await tab.setViewportSize({ width: 1112, height: 400 });
      await tab.setContent(previewPage({
        bg: (await bgAt(4)).toString('base64'), fg: mark, store: store.toString('base64'),
        legacy: (await legacyAt(4, 'legacy')).toString('base64'), round: (await legacyAt(4, 'round')).toString('base64'),
      }), { waitUntil: 'load' });
      await tab.screenshot({ path: path.join(o.out, 'launcher-preview.png'), fullPage: true });
      console.log(`icon review sheets -> ${o.out}`);
    }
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
