# Nimaz — Store listing and release notes

> **Owns:** the Play Store phone screenshots in `fastlane/metadata/android/<locale>/images/phoneScreenshots/`,
> the feature graphics in `fastlane/metadata/android/<locale>/images/featureGraphic.png`, the
> app icon (launcher and store), and the pipeline that regenerates them: the `src/storeShots` render classes, the
> `-PstoreShots` gate in build-logic, and `scripts/store_screenshots/`. Also the per-upload
> release notes ("What's new") — `fastlane/release_notes.rb`, its call in the Fastfile, and the
> `changelogs/` folders it writes into (§6).
> **Update when:** you change which screens are on the listing, their captions, the frame or
> feature-graphic design,
> the locales the listing ships in, how the renders are gated, the limits the listing text is
> checked against, or how a deploy's release notes are chosen, worded or published.
> **Verified by:** review only — the renders are deliberately outside every test task and CI lane.
> Look at the contact sheets before committing new images.
> The listing **text** is checked in CI by `scripts/check_store_listing.py` (§5); the release-notes
> generator by `ruby fastlane/release_notes_spec.rb` in the PR checks (§6).
> **Related:** [`TESTING.md`](TESTING.md) for the unit-test suites the renders stay out of,
> [`FONT_LICENSES.md`](FONT_LICENSES.md) for the fonts the captions are set in.

## Contents

1. [Regenerating the screenshots](#1-regenerating-the-screenshots)
2. [How it works](#2-how-it-works)
3. [Screens and captions](#3-screens-and-captions)
4. [Feature graphic and app icon](#4-feature-graphic-and-app-icon)
5. [Listing text limits](#5-listing-text-limits)
6. [Release notes for each upload](#6-release-notes-for-each-upload)

---

## 1. Regenerating the screenshots

```bash
scripts/store_screenshots/build.sh                      # render + frame, into fastlane/metadata
scripts/store_screenshots/build.sh --out /tmp/shots \
    --contact /tmp/shots                                # anywhere else, plus a contact sheet per locale
scripts/store_screenshots/build.sh --skip-render        # re-frame the last renders (caption edits)
scripts/store_screenshots/build.sh --graphics           # ... plus a feature graphic per locale (§4)
scripts/store_screenshots/build.sh --icon /tmp/icon     # ... plus the icon review sheets, never into fastlane
node scripts/store_screenshots/graphics.mjs --launcher app/src/main/res   # rewrite the app icon (§4)
```

`--raw <dir>` points steps 2 and 3 at renders from somewhere else (another checkout's
`build/storeShots/raw`), which with `--skip-render` re-frames without Gradle at all.

It needs JDK 21 and the Android SDK (the same as any unit-test run), Node, and Playwright
(`npm install --no-save playwright`, then `npx playwright install chromium` — or point
`STORE_SHOTS_CHROME` at an installed Chrome). Extra Gradle arguments go in
`$STORE_SHOTS_GRADLE_ARGS`. No content-repo credential is needed: the Qur'an data the renders draw
is committed (see §2).

`deploy_internal` uploads whatever is in `fastlane/metadata`, so the next deploy publishes the new
set. Review the contact sheets first; commit the regenerated PNGs on their own.

## 2. How it works

**Step 1 — real screens, rendered headlessly.** Each module that owns a listed screen keeps a
render class in `src/storeShots/kotlin` (`HomeStoreShots`, `QuranStoreShots`, `ContentStoreShots`,
`PrayerStoreShots`, `TasbihStoreShots`, `SettingsStoreShots`). That directory belongs to no source
set: `configureStoreShots()` in build-logic adds it — with the shared harness in
`scripts/store_screenshots/harness/` — to the module's unit tests **only when the build runs with
`-PstoreShots`**. Without the property it is not compiled, linted or run, so it cannot slow down
or break `testDebugUnitTest`, `check` or CI.

The classes compose the real screens under Robolectric's native graphics on a 411×891dp, 420dpi
phone, dark theme, with mocked ViewModels holding realistic state: Dublin on 23 September 2026,
with that day's real prayer times from `PrayerTimeCalculator`, a clock pinned through
`ProvideNimazClock`, the real surah list and Mushaf page 562 (`QuranStoreData.kt`, generated from
the content database by `scripts/store_screenshots/export_quran_data.py`). They run once per app
locale (`en, de, fr, id, ms, tr`), and write `build/storeShots/raw/<locale>/<screen>.png`.

**Step 2 — framing.** `compose.mjs` renders each frame as HTML in headless Chromium at 1080×1920:
the app's teal palette and corner-medallion ornament, the caption in Outfit and Plus Jakarta Sans
(Amiri for Arabic, Noto Nastaliq for Urdu, right-aligned and shaped by the browser), and the
render in a phone frame under a status bar continued from the screen's own top row. Captions are
measured first and the phone is laid out a fixed gap below the tallest caption in the locale, so
every frame in a set shares one type size and one phone size.

**Shared brand pieces.** `brand.mjs` holds everything the store assets have in common — the font
faces, the background gradient, the corner-medallion ornament (parameterised by canvas size,
radius, corner and bud pitch), the phone frame with its continued status bar, and the Playwright
launch. `compose.mjs` and `graphics.mjs` both import it, so a change to the look reaches the
screenshots and the feature graphic together. Moving these into `brand.mjs` left the screenshots
unchanged: a before/after run differs by at most 2/255 per channel, the same as two runs of the
same code (Chromium's gradient dithering).

## 3. Screens and captions

`scripts/store_screenshots/captions.json` is the single list: the order on the listing, the
status-bar time for each screen, the fastlane locales (with the app locale whose renders each
shows), and every caption. `ar` and `ur` have no app strings, so they show the English screens
under translated captions; `en-GB` shares `en-US`'s.

A caption must describe what its screen actually shows. If you change a screen's state, re-read
its caption in every language.

## 4. Feature graphic and app icon

**Feature graphic.** `graphics.mjs` (run by `build.sh --graphics`) writes a 1024×500 banner per
fastlane locale, beside that locale's screenshots: the app icon and the "Nimaz" wordmark, the gold
bar, and the locale's **Home headline** from `captions.json` on the text side (left, or right in
`ar`/`ur`, set in Amiri or Noto Nastaliq like the screenshots); the locale's own Home and Mushaf
renders in the same phone frame on the other side, tilted −6°/+5° and running off the bottom edge.
There is no separate copy to translate — the banner reuses the approved headline. The headline is
tried at decreasing sizes and set at the largest at which no word overflows its column, it takes at
most three lines, and the whole block stays inside the outer 6% that some Play surfaces crop; the
script exits non-zero if a headline cannot fit. Pass `--contact <dir>` for `feature-graphics.png`,
every banner stacked. The output is 24-bit RGB, as Play requires for a feature graphic.

**App icon.** One definition in `graphics.mjs` draws the icon everywhere it appears: the
launcher's mark (`mipmap-*/ic_launcher_foreground.webp`, never regenerated) on the teal part of the
screenshot gradient — the full gradient ends in stone, which reads muddy at icon size — with a teal
glow centred on the mark. The mark's farthest pixel sits 38% of the width from the centre, inside
the circle every mask keeps.

- `graphics.mjs --launcher app/src/main/res` writes it into the app: `ic_launcher_background.webp`
  at every density (the adaptive icon's background layer, laid out so the 72dp a launcher shows
  matches the store icon and the 108dp bleed continues it for parallax), the legacy pre-26
  `ic_launcher.webp` (Studio-style inset rounded square) and `ic_launcher_round.webp` (circle) at
  every density, and `app/src/main/ic_launcher-playstore.png`, the 512×512 32-bit PNG the listing
  uses. Launcher and listing come from one render, so they cannot drift; commit the result.
- `graphics.mjs --icon --out <dir>` (or `build.sh --icon <dir>`) writes review sheets only:
  `icon-candidate.png` (the 512 icon), `icon-compare.png` (beside the committed
  `ic_launcher-playstore.png`, or `--was <png>`, rounded-square and circle-masked) and
  `launcher-preview.png` (the adaptive layers under circle, squircle and rounded-square masks, the
  108dp canvas with its safe zone, and the legacy icons). It refuses to write into `fastlane/`.

There is no monochrome layer, so Android 13 themed icons fall back to the full-colour icon. The
splash screen (`Theme.Nimaz` in `app/src/main/res/values/themes.xml`) shows only the foreground mark
on white, so it does not use the icon background.

## 5. Listing text limits

`scripts/check_store_listing.py` checks every locale's `title.txt` (30), `short_description.txt`
(80), `full_description.txt` (4,000) and every `changelogs/*.txt` (500) against Google Play's limits, and the title and short
description for price or promotion words ("free", "ad-free", "best", "#1", "download now"). It runs
in the *Docs match the code* workflow, which also triggers on `fastlane/metadata/**`.

Play counts **UTF-16 code units**, not characters: an emoji outside the Basic Multilingual Plane —
every section icon in the full descriptions (🕌 📖 🔍 …) — counts as two. A description of 3,988
characters with fourteen such icons is 4,002 to Play. Because `upload_to_play_store` sends the AAB,
the text and every image as one edit, that one over-long description rejected the whole deploy,
release included (fr-FR, December 2026). Keep each full description comfortably under the limit.

## 6. Release notes for each upload

Play shows testers the "What's new" text of the exact versionCode they installed. `supply` (what
`upload_to_play_store` runs) reads it per locale from `changelogs/<versionCode>.txt` and falls back
to that locale's `changelogs/default.txt`. Until December 2026 no numbered file ever existed, so
every internal upload carried the hand-written `default.txt` — the same list for weeks of builds.

Now the deploy lanes write one. `build_and_sign_apk_or_aab` in `fastlane/Fastfile`, right after the
version bump, calls `write_release_notes`, which runs `fastlane/release_notes.rb`:

| Step | What it does |
|---|---|
| Baseline | The newest `chore(release): bump version…` commit on `HEAD`'s first-parent line (excluding `HEAD`). Both `deploy.yml` and `internal_testing.yml` push one after each successful upload (`deploy.yml` also tags it `v<versionName>`), so it marks the previous upload. Fallback: the newest `v*` tag, then the last 20 commits. No manual tag is needed. |
| Changes | Each first-parent commit after the baseline. A `Merge pull request #N` contributes its PR title, which is in the merge body. Other commits contribute their subject, and a branch build walks its own commits. `Merge branch …` syncs and Dependabot merges are skipped. |
| Filter | `feat` → **New**, `fix` → **Fixed**, and everything else (`refactor`, `perf`, untyped titles) → **Changed**. Dropped: `chore`, `docs`, `ci`, `test`, `build`, `style`, any `deps`/`ci`/`docs` scope, and `Bump x from a to b`. A release with nothing left says *"Maintenance build: dependency updates and internal improvements, with no user-facing changes."* |
| Wording | The type is removed and the scope becomes a label (`fix(adhan): …` → `Adhan: …`). `(#123)` references are removed, and each bullet is cut at 90 characters. |
| Limit | 500 UTF-16 units, the way Play counts. A bullet that does not fit is skipped and counted in a final *"…and N more changes."* line. |
| Output | `<versionCode>.txt` in **every** locale directory, with the same English text in each. supply falls back only to that locale's own `default.txt`, so an `en-US`-only file would leave German, Arabic and other testers reading the stale translated list. Current English is more useful than an out-of-date translation for a test build. |

The numbered files are gitignored (`.gitignore`, `changelogs/[0-9]*.txt`). They exist only for the
upload. After the upload, `deploy.yml` reuses the en-US file as the `v<versionName>` tag message and
the GitHub release body, and `internal_testing.yml` prints it in the run summary. Generation never
fails a deploy: on any error the lane warns, and Play gets `default.txt` as it did before.

`default.txt` is still the hand-written, translated text, but now Play gets it only when no numbered
file exists, such as after a generation error or a manual `fastlane supply` run. Promoting an
internal build in the Play Console starts from the generated English notes, so write the
store-facing text there when you promote.

Dry run against real history (no Play access, no writes):

```bash
ruby fastlane/release_notes.rb                                   # previous upload → HEAD
ruby fastlane/release_notes.rb --from <bump-sha> --to <bump-sha> --name 3.0.212
ruby fastlane/release_notes_spec.rb                              # the spec PR checks run
```
