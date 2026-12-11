# Nimaz — Store listing screenshots

> **Owns:** the Play Store phone screenshots in `fastlane/metadata/android/<locale>/images/phoneScreenshots/`
> and the pipeline that regenerates them: the `src/storeShots` render classes, the
> `-PstoreShots` gate in build-logic, and `scripts/store_screenshots/`.
> **Update when:** you change which screens are on the listing, their captions, the frame design,
> the locales the listing ships in, or how the renders are gated.
> **Verified by:** review only — the renders are deliberately outside every test task and CI lane.
> Look at the contact sheets before committing new images.
> **Related:** [`TESTING.md`](TESTING.md) for the unit-test suites the renders stay out of,
> [`FONT_LICENSES.md`](FONT_LICENSES.md) for the fonts the captions are set in.

---

## 1. Regenerating the screenshots

```bash
scripts/store_screenshots/build.sh                      # render + frame, into fastlane/metadata
scripts/store_screenshots/build.sh --out /tmp/shots \
    --contact /tmp/shots                                # anywhere else, plus a contact sheet per locale
scripts/store_screenshots/build.sh --skip-render        # re-frame the last renders (caption edits)
```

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

## 3. Screens and captions

`scripts/store_screenshots/captions.json` is the single list: the order on the listing, the
status-bar time for each screen, the fastlane locales (with the app locale whose renders each
shows), and every caption. `ar` and `ur` have no app strings, so they show the English screens
under translated captions; `en-GB` shares `en-US`'s.

A caption must describe what its screen actually shows. If you change a screen's state, re-read
its caption in every language.
