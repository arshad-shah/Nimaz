# Device-walk design decisions: tab headers, Qaida hero, monthly cards

**Date:** 2026-12-12 · **Issues:** #783, #787, #788 · **Status:** approved 2026-12-15

These three issues from the 2026-12-12 device walk were design calls, not bugs. The owner
reviewed mockups in the visual companion and chose one option for each.

## Why

Each issue makes a screen look unfinished rather than broken:

- **#783:** the bottom tabs use four different header styles.
- **#787:** Qaida says the current lesson twice before you have scrolled at all.
- **#788:** the month's timetable hides every time behind a tap and prints the Hijri date
  twice per day.

## Approaches considered, and what was chosen

| Issue | Options shown | Chosen |
|---|---|---|
| #783 tab headers | A glass pill everywhere · B flat title with a divider · C no header, floating actions | **A, glass pill**: Quran and More use it already, and so do the screens the tabs open (Qaida, Monthly, Khatam), so moving down a level keeps one look |
| #787 Qaida hero | hero only mid-path · keep both · drop the hero | **Hero only mid-path** |
| #788 timetable | A real six-column table · B cards, trimmed · C both, with a switch | **B, cards trimmed**. A was rejected after the narrow-screen mockups: on 320dp or large text, a six-column table either wraps or scrolls sideways, and the owner did not want either |

## The design

### #783: every tab uses `NimazTopAppBar`

- **Quran, More:** unchanged. They already use `NimazTopAppBar`.
- **Home:** unchanged. It has its own hero, and its scroll-in bar (`HomeDynamicTopBar`) already
  turns into the glass pill.
- **Tasbih:** `TasbihTopBar` becomes `NimazTopAppBar(title = "Tasbih")` with the bead-colours
  (beads only) and History actions as `NimazIconButton`s. *Corrected when built:* sound and
  vibration were never header actions — they stay in the bottom pill beside Reset (owner
  decision, 2026-12-15). The Beads/Classic `NimazSegmentedControl` first moved into the content;
  on review the owner made it a top-bar dropdown like the Quran reader's reading mode.
- **Qibla:** `QiblaTopBar` becomes `NimazTopAppBar(title = "Qibla")` with the camera and
  recalibrate actions. The location and compass-accuracy line ("County Dublin · Compass: High")
  moves into the content, under the "Turn right 115°" instruction. The divider goes.
- **Tests:** the existing `QiblaTopBarTest` assertions on the accuracy text move to wherever
  the line now renders. A Tasbih test checks the mode switch still switches.

### #787: the Qaida hero appears only when "You are here" starts below the fold

- `KeepGoingCard` shows only when **the course is finished** (it carries the "review" message)
  **or the current lesson is fourth or later in the path** (index ≥ 3).
- **Why index 3:** on a phone, the hero plus button covers the first 1½ nodes. Without the hero,
  lessons 1–3 sit on the first screen, so their node and its "You are here" label already do
  the hero's job.
- **Builder's call:** a fixed index rather than measuring node positions, because the path is in
  a plain `Column` (not lazy), and measuring would make the hero appear or disappear after the
  first frame.
- **Tests:** lesson 1, 2 and 3 show no hero; lesson 4 and a finished course do.

### #788: the monthly cards, trimmed

These additions build on #794, which already opens the screen on today with today expanded.

- **Collapsed row:** the title stays ("Sat, 12 December"). The subtitle no longer repeats the
  Hijri date, which stays only in the date tile. It now shows **Fajr and Isha**
  ("Fajr 6:14 AM · Isha 6:02 PM"): the first and last times of the day, the two people
  usually look up.
- **Today's row:** the subtitle names **the next prayer**, from the same clock Home uses
  ("Maghrib 4:07 PM next"). It falls back to Fajr/Isha once Isha has passed.
- **Event tags, Ramadan fast length:** unchanged.
- **Unchanged:** expansion, share and export. A day with no computable times keeps "--:--".
- **Tests:** in `MonthlyPrayerTimesScreenTest`, a collapsed row shows Fajr and Isha and no
  Hijri subtitle, and today's row names the next prayer.

## Non-goals

- No new timetable or table layout (rejected above). No changes to the Home header.
- No change to the order of Qaida's lessons, or to the path itself.

## Left to the builder

- New strings in all six locales: the subtitle formats and the "next" label. Prayer names come
  from the existing strings.
- Docs: `docs/ARCHITECTURE.md` §8 (the tab-header rule), and `docs/TESTING.md` rows for the
  three tests.
