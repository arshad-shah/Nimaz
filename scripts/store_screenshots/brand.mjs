// The Play Store brand system shared by compose.mjs (phone screenshots) and graphics.mjs (feature
// graphic, icon candidate): the app's fonts, the background gradient, the corner-medallion
// ornament, the phone frame with its status bar, and the Playwright launch. Change the look here
// and every store asset follows.
import { createRequire } from 'node:module';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const require = createRequire(import.meta.url);
export const HERE = path.dirname(fileURLToPath(import.meta.url));
export const ROOT = path.resolve(HERE, '../..');
export const FONTS = path.join(ROOT, 'core/ui/src/main/res/font');
export const FASTLANE = path.join(ROOT, 'fastlane/metadata/android');

// `--key value` pairs; a flag listed in `booleans` takes no value.
export function args(defaults, booleans = []) {
  const a = process.argv.slice(2);
  const o = { ...defaults };
  for (let i = 0; i < a.length; i++) {
    const k = a[i].replace(/^--/, '');
    if (booleans.includes(k)) o[k] = true;
    else o[k] = a[++i];
  }
  return o;
}

export const captionsConfig = () => JSON.parse(fs.readFileSync(path.join(HERE, 'captions.json'), 'utf8'));

export function loadPlaywright() {
  try { return require('playwright'); } catch (_) { /* fall through */ }
  try { return require(require.resolve('playwright', { paths: [ROOT, process.env.NODE_PATH || ''] })); } catch (_) { /* */ }
  console.error('Playwright not found: run `npm install --no-save playwright` in the repository root.');
  process.exit(1);
}

// Headless Chromium, or the Chrome at $STORE_SHOTS_CHROME.
export function launchBrowser() {
  const { chromium } = loadPlaywright();
  const launch = { headless: true };
  if (process.env.STORE_SHOTS_CHROME) launch.executablePath = process.env.STORE_SHOTS_CHROME;
  return chromium.launch(launch);
}

export const b64 = (file) => fs.readFileSync(file).toString('base64');
export const esc = (s) => s.replace(/&/g, '&amp;').replace(/</g, '&lt;');

// The app's fonts as @font-face rules: Outfit (headlines), Plus Jakarta Sans (body), Amiri
// (Arabic) and Noto Nastaliq (Urdu). Chromium shapes and orders the Arabic script.
const fontFace = (family, file, weight = '100 900') =>
  `@font-face{font-family:'${family}';src:url(data:font/ttf;base64,${b64(path.join(FONTS, file))}) format('truetype');font-weight:${weight};}`;
export const fontFaces = () => [
  fontFace('Outfit', 'outfit_variable.ttf'),
  fontFace('Jakarta', 'plus_jakarta_sans_variable.ttf'),
  fontFace('Amiri', 'amiri_regular.ttf', '400'),
  fontFace('Amiri', 'amiri_bold.ttf', '700'),
  fontFace('Nastaliq', 'noto_nastaliq_urdu.ttf', '100 900'),
].join('\n');
// The faces a page loads explicitly before it measures text: document.fonts.ready alone can
// resolve before a data-URL face is in use, and text measured in the fallback font is shorter.
export const FONT_PROBES = ['700 74px Outfit', '500 33px Jakarta', '700 74px Amiri', '400 33px Amiri', '400 33px Nastaliq'];

// Caption typography for a caption language: the headline and body families and line heights.
export function typeFor(lang, rtl) {
  const script = rtl ? (lang === 'ur' ? "'Nastaliq'" : "'Amiri'") : null;
  return {
    head: script ?? "'Outfit'",
    body: script ?? "'Jakarta'",
    lh: lang === 'ur' ? 1.75 : rtl ? 1.35 : 1.08,
    slh: lang === 'ur' ? 1.9 : rtl ? 1.55 : 1.38,
  };
}

// The brand background: deep teal falling to stone, a teal bloom behind the text corner and a
// second one rising from the bottom. `k` scales the blooms to a smaller canvas.
export const background = (rtl, k = 1) => `
  radial-gradient(${900 * k}px ${700 * k}px at ${rtl ? '85%' : '15%'} 8%, rgba(20,184,166,.30), transparent 70%),
  radial-gradient(${1100 * k}px ${900 * k}px at 50% 105%, rgba(13,148,136,.22), transparent 70%),
  linear-gradient(172deg,#0F4C48 0%,#0A3735 38%,#061F1E 70%,#0C0A09 100%)`;

// The corner medallion from NimazPatternBackground (CORNER_MEDALLION) as an SVG covering a
// width x height canvas, centred just outside `corner` ('tl', 'tr', 'bl', 'br'), with radius r;
// plus the STAR_FIELD buds — small diamonds on a staggered grid of `pitch`, half-size `bud`.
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
export function ornament({
  W, H, r, corner = 'tr', pitch = 96, bud = 5, stroke = 2,
  strokeColor = 'rgba(234,179,8,0.16)', budColor = 'rgba(153,246,228,0.07)', buds: withBuds = true,
}) {
  const cx = corner.includes('l') ? -r * 0.22 : W + r * 0.22;
  const cy = corner.includes('t') ? -r * 0.22 : H + r * 0.22;
  const paths = [
    scallop(cx, cy, r, 16, 0.92, 1.0),
    scallop(cx, cy, r * 0.36, 12, 0.9, 1.0),
  ].map((d) => `<path d="${d}"/>`).join('');
  const circles = [0.74, 0.52].map((k) => `<circle cx="${cx}" cy="${cy}" r="${r * k}"/>`).join('');
  let buds = '';
  if (withBuds) {
    for (let row = 0, y = pitch / 2; y < H; y += pitch, row++) {
      for (let x = (row % 2 ? pitch : pitch / 2); x < W; x += pitch) {
        const s = bud;
        buds += `<path d="M${x},${y - s} L${x + s},${y} L${x},${y + s} L${x - s},${y} Z"/>`;
      }
    }
  }
  return `<svg class="orn" viewBox="0 0 ${W} ${H}" xmlns="http://www.w3.org/2000/svg">
    <g fill="none" stroke="${strokeColor}" stroke-width="${stroke}">${paths}${circles}</g>
    <g fill="${budColor}">${buds}</g></svg>`;
}

// The phone: a 680px-wide frame (position and size it per page) around the raw render, with a
// clean status bar over a strip continued from the render's own top row.
const ICONS = `
<svg viewBox="0 0 24 24" class="ic"><path fill="#fff" d="M2 22h20V2z" opacity=".95"/></svg>
<svg viewBox="0 0 24 24" class="ic"><path fill="#fff" d="M12 21 0 8.5C3.3 5.4 7.5 3.5 12 3.5s8.7 1.9 12 5z"/></svg>
<svg viewBox="0 0 24 24" class="ic bat"><rect x="7" y="2" width="10" height="20" rx="2" fill="#fff"/><rect x="10" y="0.5" width="4" height="2" rx=".6" fill="#fff"/></svg>`;
export const PHONE_BEZEL = 30;
export const STATUS_H = 63;
export const PHONE_CSS = `
.phone{padding:15px;border-radius:78px;
  background:linear-gradient(160deg,#3a3633,#1c1917 30%,#0c0a09);
  box-shadow:0 0 0 2px rgba(255,255,255,.10) inset,0 50px 90px rgba(0,0,0,.6),0 18px 36px rgba(0,0,0,.45),0 0 120px rgba(20,184,166,.18)}
.screen{position:relative;width:100%;border-radius:64px;overflow:hidden;background:#000}
.screen canvas{display:block;width:100%}
.shot{display:block;width:100%}
.sb{position:absolute;top:0;left:0;right:0;height:var(--sbh,38px);display:flex;align-items:center;justify-content:space-between;padding:4px 40px 0 44px;direction:ltr}
.sb .t{font-family:'Jakarta';font-weight:600;font-size:19px;color:#fff;letter-spacing:.2px}
.sb .icons{display:flex;gap:7px;align-items:center}
.ic{width:17px;height:17px}.bat{width:19px;height:19px}
.hole{position:absolute;top:11px;left:50%;width:19px;height:19px;margin-left:-9.5px;border-radius:50%;background:#050505;box-shadow:0 0 0 2px rgba(255,255,255,.06)}`;
export const phone = ({ shot, clock, attrs = '' }) =>
  `<div class="phone"${attrs}><div class="screen"><canvas class="sbfill" width="1076" height="${STATUS_H}"></canvas><img class="shot" src="data:image/png;base64,${shot}">
<div class="sb"><span class="t">${clock}</span><span class="icons">${ICONS}</span></div><div class="hole"></div></div></div>`;
// In-page JS: paints a phone's status-bar strip from its render's top row, stretched, so an
// edge-to-edge sky continues under the status bar.
export const FILL_STATUS_BAR = `const fillStatusBar = (ph) => {
  const img = ph.querySelector('.shot'), c = ph.querySelector('.sbfill'); c.width = img.naturalWidth;
  c.getContext('2d').drawImage(img, 0, 0, img.naturalWidth, 1, 0, 0, img.naturalWidth, ${STATUS_H});
};
const imagesLoaded = () => Promise.all([...document.images].map((i) => (i.complete ? null : new Promise((r) => { i.onload = r; }))));`;

// The status-bar clock: 12-hour in English, as the app shows it; 24-hour elsewhere.
export function clockFor(app, hhmm) {
  if (app !== 'en') return hhmm;
  const [h, m] = hhmm.split(':').map(Number);
  return `${((h + 11) % 12) + 1}:${String(m).padStart(2, '0')}`;
}
