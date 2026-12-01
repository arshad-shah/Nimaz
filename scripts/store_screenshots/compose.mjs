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
// this is HTML rather than Pillow.
import { createRequire } from 'node:module';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const require = createRequire(import.meta.url);
const HERE = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(HERE, '../..');
const FONTS = path.join(ROOT, 'core/ui/src/main/res/font');

function args() {
  const a = process.argv.slice(2);
  const o = { raw: path.join(ROOT, 'build/storeShots/raw'), out: path.join(ROOT, 'fastlane/metadata/android') };
  for (let i = 0; i < a.length; i += 2) o[a[i].replace(/^--/, '')] = a[i + 1];
  return o;
}

function loadPlaywright() {
  try { return require('playwright'); } catch (_) { /* fall through */ }
  try { return require(require.resolve('playwright', { paths: [ROOT, process.env.NODE_PATH || ''] })); } catch (_) { /* */ }
  console.error('Playwright not found: run `npm install --no-save playwright` in the repository root.');
  process.exit(1);
}

const b64 = (file) => fs.readFileSync(file).toString('base64');
const fontFace = (family, file, weight = '100 900') =>
  `@font-face{font-family:'${family}';src:url(data:font/ttf;base64,${b64(path.join(FONTS, file))}) format('truetype');font-weight:${weight};}`;
const esc = (s) => s.replace(/&/g, '&amp;').replace(/</g, '&lt;');

// The corner medallion from NimazPatternBackground (CORNER_MEDALLION), at frame scale.
function polar(cx, cy, r, deg) { const t = (deg * Math.PI) / 180; return [cx + r * Math.cos(t), cy + r * Math.sin(t)]; }
function scallop(cx, cy, r, lobes, anchor, control) {
  const step = 360 / lobes;
  let [x, y] = polar(cx, cy, r * anchor, -90);
  let d = `M${x.toFixed(1)},${y.toFixed(1)}`;
  for (let i = 0; i < lobes; i++) {
    const [qx, qy] = polar(cx, cy, r * control, -90 + (i + 0.5) * step);
    [x, y] = polar(cx, cy, r * anchor, -90 + (i + 1) * step);
    d += ` Q${qx.toFixed(1)},${qy.toFixed(1)} ${x.toFixed(1)},${y.toFixed(1)}`;
  }
  return d + ' Z';
}
function ornament(rtl) {
  const W = 1080, H = 1920, r = W * 0.62;
  const cx = rtl ? -r * 0.22 : W + r * 0.22, cy = -r * 0.22;
  const paths = [
    scallop(cx, cy, r, 16, 0.92, 1.0),
    scallop(cx, cy, r * 0.36, 12, 0.9, 1.0),
  ].map((d) => `<path d="${d}"/>`).join('');
  const circles = [0.74, 0.52].map((k) => `<circle cx="${cx}" cy="${cy}" r="${r * k}"/>`).join('');
  // The STAR_FIELD buds: small diamonds on a staggered grid, fading out towards the phone.
  let buds = '';
  const pitch = 96;
  for (let row = 0, y = pitch / 2; y < H; y += pitch, row++) {
    for (let x = (row % 2 ? pitch : pitch / 2); x < W; x += pitch) {
      const s = 5;
      buds += `<path d="M${x},${y - s} L${x + s},${y} L${x},${y + s} L${x - s},${y} Z"/>`;
    }
  }
  return `<svg class="orn" viewBox="0 0 ${W} ${H}" xmlns="http://www.w3.org/2000/svg">
    <g fill="none" stroke="rgba(234,179,8,0.16)" stroke-width="2">${paths}${circles}</g>
    <g fill="rgba(153,246,228,0.07)">${buds}</g></svg>`;
}

const ICONS = `
<svg viewBox="0 0 24 24" class="ic"><path fill="#fff" d="M2 22h20V2z" opacity=".95"/></svg>
<svg viewBox="0 0 24 24" class="ic"><path fill="#fff" d="M12 21 0 8.5C3.3 5.4 7.5 3.5 12 3.5s8.7 1.9 12 5z"/></svg>
<svg viewBox="0 0 24 24" class="ic bat"><rect x="7" y="2" width="10" height="20" rx="2" fill="#fff"/><rect x="10" y="0.5" width="4" height="2" rx=".6" fill="#fff"/></svg>`;

function page({ shot, caption, rtl, lang, clock, fonts }) {
  const [headline, subline] = caption;
  const head = rtl ? (lang === 'ur' ? "'Nastaliq'" : "'Amiri'") : "'Outfit'";
  const body = rtl ? (lang === 'ur' ? "'Nastaliq'" : "'Amiri'") : "'Jakarta'";
  const lh = lang === 'ur' ? 1.75 : rtl ? 1.35 : 1.08;
  const slh = lang === 'ur' ? 1.9 : rtl ? 1.55 : 1.38;
  return `<!doctype html><html lang="${lang}" dir="${rtl ? 'rtl' : 'ltr'}"><head><meta charset="utf-8"><style>
${fonts}
*{margin:0;padding:0;box-sizing:border-box}
html,body{width:1080px;height:1920px;overflow:hidden}
body{position:relative;background:
  radial-gradient(900px 700px at ${rtl ? '85%' : '15%'} 8%, rgba(20,184,166,.30), transparent 70%),
  radial-gradient(1100px 900px at 50% 105%, rgba(13,148,136,.22), transparent 70%),
  linear-gradient(172deg,#0F4C48 0%,#0A3735 38%,#061F1E 70%,#0C0A09 100%);}
.orn{position:absolute;inset:0;width:1080px;height:1920px}
.cap{position:absolute;top:92px;left:84px;right:84px;text-align:${rtl ? 'right' : 'left'}}
.bar{width:72px;height:7px;border-radius:4px;background:linear-gradient(90deg,#FACC15,#EAB308);margin-bottom:30px;${rtl ? 'margin-left:auto;' : ''}}
h1{text-wrap:balance;font-family:${head};font-weight:700;font-size:var(--hs,74px);line-height:${lh};color:#FAFAF9;letter-spacing:${rtl ? 0 : '-0.8px'}}
p{text-wrap:pretty;font-family:${body};font-weight:500;font-size:var(--ss,33px);line-height:${slh};color:rgba(204,251,241,.86);margin-top:20px}
.phone{position:absolute;left:50%;transform:translateX(-50%);bottom:48px;width:680px;padding:15px;border-radius:78px;
  background:linear-gradient(160deg,#3a3633,#1c1917 30%,#0c0a09);
  box-shadow:0 0 0 2px rgba(255,255,255,.10) inset,0 50px 90px rgba(0,0,0,.6),0 18px 36px rgba(0,0,0,.45),0 0 120px rgba(20,184,166,.18)}
.screen{position:relative;width:100%;border-radius:64px;overflow:hidden;background:#000}
.screen canvas{display:block;width:100%}
.shot{display:block;width:100%}
.sb{position:absolute;top:0;left:0;right:0;height:var(--sbh,38px);display:flex;align-items:center;justify-content:space-between;padding:4px 40px 0 44px;direction:ltr}
.sb .t{font-family:'Jakarta';font-weight:600;font-size:19px;color:#fff;letter-spacing:.2px}
.sb .icons{display:flex;gap:7px;align-items:center}
.ic{width:17px;height:17px}.bat{width:19px;height:19px}
.hole{position:absolute;top:11px;left:50%;width:19px;height:19px;margin-left:-9.5px;border-radius:50%;background:#050505;box-shadow:0 0 0 2px rgba(255,255,255,.06)}
</style></head><body>
${ornament(rtl)}
<div class="cap" id="cap"><div class="bar"></div><h1>${esc(headline)}</h1><p>${esc(subline)}</p></div>
<div class="phone"><div class="screen"><canvas id="sbfill" width="1076" height="63"></canvas><img class="shot" id="shot" src="data:image/png;base64,${shot}">
<div class="sb"><span class="t">${clock}</span><span class="icons">${ICONS}</span></div><div class="hole"></div></div></div>
<script>
// One scope per page: setContent() reuses the window, so top-level consts would collide.
(() => {
// The status bar: the render's own top row, stretched, so an edge-to-edge sky continues under it.
const img = document.getElementById('shot');
const GAP = 56, BOTTOM = 48, MAX_W = 680, BEZEL = 30;
const cap = document.getElementById('cap'), phone = document.querySelector('.phone');
const setType = (hs) => {
  document.body.style.setProperty('--hs', hs + 'px');
  document.body.style.setProperty('--ss', Math.max(27, Math.round(33 - (74 - hs) / 4)) + 'px');
};
// The phone's height for a given frame width, from the render's own aspect plus the status bar.
const widthFor = (top) => {
  const ratio = (img.naturalHeight + 63) / img.naturalWidth;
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
  document.body.style.setProperty('--sbh', (63 * (w - BEZEL) / img.naturalWidth).toFixed(2) + 'px');
  const gap = phone.getBoundingClientRect().top - cap.getBoundingClientRect().bottom;
  return { ok: gap >= GAP - 0.5, gap };
});
const ready = new Promise((res) => {
  const go = () => {
    const c = document.getElementById('sbfill'); c.width = img.naturalWidth;
    c.getContext('2d').drawImage(img, 0, 0, img.naturalWidth, 1, 0, 0, img.naturalWidth, 63);
    res();
  };
  // Load the caption fonts explicitly before measuring: document.fonts.ready alone can resolve
  // before a data-URL face is in use, and a caption measured in the fallback font is shorter.
  const faces = ['700 74px Outfit', '500 33px Jakarta', '700 74px Amiri', '400 33px Amiri', '400 33px Nastaliq']
    .map((f) => document.fonts.load(f, cap.textContent));
  Promise.all(faces).then(() => document.fonts.ready).then(() => (img.complete ? go() : (img.onload = go)));
});
})();
</script></body></html>`;
}

function clockFor(app, hhmm) {
  if (app !== 'en') return hhmm;
  const [h, m] = hhmm.split(':').map(Number);
  return `${((h + 11) % 12) + 1}:${String(m).padStart(2, '0')}`;
}

async function main() {
  const o = args();
  const cfg = JSON.parse(fs.readFileSync(path.join(HERE, 'captions.json'), 'utf8'));
  const fonts = [
    fontFace('Outfit', 'outfit_variable.ttf'),
    fontFace('Jakarta', 'plus_jakarta_sans_variable.ttf'),
    fontFace('Amiri', 'amiri_regular.ttf', '400'),
    fontFace('Amiri', 'amiri_bold.ttf', '700'),
    fontFace('Nastaliq', 'noto_nastaliq_urdu.ttf', '100 900'),
  ].join('\n');
  const fastlane = path.resolve(o.out) === path.join(ROOT, 'fastlane/metadata/android');
  const wanted = o.locales ? o.locales.split(',') : Object.keys(cfg.locales);
  const { chromium } = loadPlaywright();
  const launch = { headless: true };
  if (process.env.STORE_SHOTS_CHROME) launch.executablePath = process.env.STORE_SHOTS_CHROME;
  const browser = await chromium.launch(launch);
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
