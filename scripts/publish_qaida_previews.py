"""Promote a complete fresh Roborazzi run into the Qaida preview documents."""
import argparse, hashlib, json, shutil, struct
from pathlib import Path

FLOWS = ['journey','journey-done','settings','reset','lesson','lesson-read','cell','cell-audio','letter-card','celebration','celebration-review','review-tomorrow','locked','loading','downloading','audio-error','letters','letter-detail']
# English only: a 360dp phone at 130% text, and an 1280dp tablet (list-detail).
EXTRAS = ['journey@small','lesson@small','cell@small','celebration@small','tablet','tablet-dark']
LOCALES = {'en':'English','tr':'Türkçe','id':'Bahasa Indonesia','ms':'Bahasa Melayu','fr':'Français','de':'Deutsch'}
ROOT = Path(__file__).resolve().parents[1]

def filename(flow, locale='en', dark=False):
    return flow + ('' if locale == 'en' else '-'+locale) + ('-dark' if dark else '') + '.png'

def publish(source, source_sha):
    names = [filename(f,l,d) for f in FLOWS for l in LOCALES for d in [False,True]] + [e + '.png' for e in EXTRAS]
    records = []
    # Validate the complete incoming set before touching any existing document or screenshot.
    for name in names:
        p = source/name
        data = p.read_bytes()
        if data[:8] != b'\x89PNG\r\n\x1a\n' or len(data) < 1024:
            raise ValueError(f'Invalid capture: {p}')
        width,height = struct.unpack('>II',data[16:24])
        if width < 300 or height < 500:
            raise ValueError(f'Unexpected viewport: {p}: {width}×{height}')
        records.append({'file':name,'sha256':hashlib.sha256(data).hexdigest(),'width':width,'height':height})
    doc = ROOT/'docs/specs/qaida-journey'
    target = doc/'previews';target.mkdir(exist_ok=True)
    # A flow that no longer exists must not linger as if it were current.
    for stale in target.glob('*.png'):
        if stale.name not in names: stale.unlink()
    for name in names: shutil.copy2(source/name,target/name)
    header = f'# Qaida screen previews\n\nNative Compose screens captured with Roborazzi on Robolectric.\nSource commit: `{source_sha}`. {len(names)} captures: {len(FLOWS)} flows in six languages and both themes, plus a 360dp phone at 130% text and a tablet.\n\nProgress and audio availability are test fixtures; these are actual app layouts, not browser reconstructions.\n\n'
    for locale,label in LOCALES.items():
        header += f'## {label}\n\n| Flow | Light | Dark |\n| --- | --- | --- |\n'
        for flow in FLOWS:
            header += f'| {flow.replace("-"," ").title()} | ![Light](previews/{filename(flow,locale)}) | ![Dark](previews/{filename(flow,locale,True)}) |\n'
        header += '\n'
    header += '## Small phone (360dp, 130% text) and tablet (1280dp)\n\n| Flow | Capture |\n| --- | --- |\n'
    for extra in EXTRAS:
        header += f'| {extra} | ![{extra}](previews/{extra}.png) |\n'
    header += '\n'
    header += '## Regeneration\n\nRun `bash scripts/record_qaida_previews.sh` with JDK 21 and the project Android SDK available. Only a complete successful capture run replaces this document.\n'
    (doc/'PREVIEWS.md').write_text(header)
    (doc/'previews/capture-manifest.json').write_text(json.dumps({'renderer':'Roborazzi 1.50.0 / Robolectric','source_sha':source_sha,'captures':records},indent=2)+'\n')
    print(f'Updated the preview document with {len(names)} native captures.')

if __name__ == '__main__':
    parser=argparse.ArgumentParser();parser.add_argument('source',type=Path);parser.add_argument('--source-sha',required=True)
    args=parser.parse_args();publish(args.source,args.source_sha)
