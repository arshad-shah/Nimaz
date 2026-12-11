#!/usr/bin/env bash
# Regenerates the Play Store phone screenshots (and, on request, the feature graphics and the
# icon review sheets) from the current app code.
#
#   scripts/store_screenshots/build.sh                  # render + compose into fastlane/metadata
#   scripts/store_screenshots/build.sh --out /tmp/shots # write somewhere else (fastlane untouched)
#   scripts/store_screenshots/build.sh --skip-render    # re-frame the last raw renders only
#   ... --contact <dir>                                 # also write contact-<locale>.png sheets
#   ... --graphics                                      # also the 1024x500 feature graphic per locale
#   ... --icon <dir>                                    # also icon-candidate/-compare, launcher-preview
#
# Step 1 renders the real screens headlessly with Robolectric (the gated `src/storeShots` render
# classes, compiled only under -PstoreShots), one PNG per screen per app locale, into
# build/storeShots/raw/<locale>/. Step 2 (compose.mjs) frames each one — brand background,
# caption from captions.json, phone frame — at 1080x1920 into <out>/<store-locale>/. Step 3
# (graphics.mjs, with --graphics) builds each locale's feature graphic from the same renders and
# the same brand pieces (brand.mjs), beside the screenshots; --icon writes the icon review sheets to a
# directory outside fastlane. The app icon itself is written by graphics.mjs --launcher <res>.
#
# Extra Gradle arguments (an init script, --max-workers, ...) go in $STORE_SHOTS_GRADLE_ARGS.
# Needs JDK 21 + the Android SDK, Node, and Playwright with a Chromium or Chrome
# (`npm install --no-save playwright`; set STORE_SHOTS_CHROME to use an installed Chrome).
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
OUT="$ROOT/fastlane/metadata/android"
RAW="$ROOT/build/storeShots/raw"
LOCALES="en,de,fr,id,ms,tr"
RENDER=1
GRAPHICS=0
ICON=""
CONTACT=()
while [[ $# -gt 0 ]]; do
  case "$1" in
    --out) OUT="$2"; shift 2 ;;
    --raw) RAW="$2"; shift 2 ;;
    --locales) LOCALES="$2"; shift 2 ;;
    --contact) CONTACT=(--contact "$2"); shift 2 ;;
    --skip-render) RENDER=0; shift ;;
    --graphics) GRAPHICS=1; shift ;;
    --icon) ICON="$2"; shift 2 ;;
    -h|--help) sed -n '2,25p' "$0"; exit 0 ;;
    *) echo "unknown argument: $1" >&2; exit 2 ;;
  esac
done

# The modules that own a store screen, i.e. that have a src/storeShots directory.
MODULES=(feature/home feature/prayer feature/quran feature/tracker feature/content feature/settings)

if [[ $RENDER == 1 ]]; then
  rm -rf "$RAW"
  tasks=()
  for m in "${MODULES[@]}"; do
    tasks+=(":${m//\//:}:testDebugUnitTest" --tests 'com.arshadshah.nimaz.storeshots.*')
  done
  # shellcheck disable=SC2086
  (cd "$ROOT" && ./gradlew ${STORE_SHOTS_GRADLE_ARGS:-} -PstoreShots \
      -PstoreShotsOut="$RAW" -PstoreShotsLocales="$LOCALES" "${tasks[@]}")
fi

node "$ROOT/scripts/store_screenshots/compose.mjs" --raw "$RAW" --out "$OUT" "${CONTACT[@]}"
if [[ $GRAPHICS == 1 ]]; then
  node "$ROOT/scripts/store_screenshots/graphics.mjs" --raw "$RAW" --out "$OUT" "${CONTACT[@]}"
fi
if [[ -n $ICON ]]; then
  node "$ROOT/scripts/store_screenshots/graphics.mjs" --icon --out "$ICON"
fi
