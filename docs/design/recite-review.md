# Recite along design review

These 360px HTML studies illustrate the verse list. Android validation remains pending.

![Overflow menu and expanded player](recite-entry.png)

![Setup, following, word popup and summary](recite-along.png)

![Finding, paused, lost and following again](recite-states.png)

Keep the compact player height fixed and replace its playback controls in place. Confine status to the subline and pulse. Keep page turns on the existing follow scroll and retain the 900dp tablet cap. Skip the summary for sessions under one verse.

## Android acceptance checks

- Capture 96 golden images covering three reader layouts, two themes, font scales 1.0 and 1.3, tajweed on and off, and four listening states at 360dp. Compare text positions and line breaks with the idle reader.
- Verify that the hint underline clears the next line’s vowel marks on the 16-line IndoPak page. Use a background tint where clearance is insufficient.
- Preserve stop sign colour and existing rule colours. Apply heaviness colour only to otherwise uncoloured letters and include heaviness in the tap explanation even when another rule takes priority. Keep glyph weight, spacing and size unchanged.

## Compatibility with dev 755eb0d6

The preview shows a surah without an active khatam, with translation enabled. It approximates the Compose components. Keep the existing conditional Passages, Tajweed colour guide and reading mode actions. Use the existing title pill, inline ayah end markers and the reciter, repeat, speed and playback follow controls in RecitationSheet.

- QuranReaderScreen currently drives scrolling and highlights from active audio. Give the reader an independent listening position, select one source at a time and preserve the visible-page guard. Do not mark the audio player active to start listening.
- AudioBottomBar currently returns early while idle. The overflow entry must work from that state. Render the listening variant in the same slot even when playback is stopped. Preserve the reader anchor when the previously absent bar appears. Check tablet and khatam layouts separately.
- AyahArabicLine strips a leading basmalah where appropriate and adds inline apparatus. Resolve word ranges against the rendered string before appending ornaments. Preserve TajweedParser annotations and accessibility underlines. Prefer a hint tint where a rule is already underlined. Route only hits on confirmed hints to the word popup.

### Data check

Run `python3 scripts/check_recitation_layout.py` with Python 3.11+ after fetchNimazData. The script checks the uncompressed asset against data.lock.json. On data-v13, schema 25, all 6,236 verses are present. Compared with Uthmani, space-separated token counts differ for 2,771 Simple verses, 4,607 verses in each IndoPak source and 2,750 concatenated tajweed rows. Differences include non-spoken signs. For example, 1:2 has four Uthmani tokens and a fifth marker token in IndoPak.

All 13-, 15- and 16-line ranges cover their own source in order. The 15- and 16-line layouts share INDOPAK. The 13-line layout uses INDOPAK_13. Madani has no corresponding fixed layout rows. These checks do not establish Tilawa alignment. Validate a per-source mapping to spoken word positions and suppress ambiguous highlights and hints. Never reuse raw character offsets across sources.

The generator change in this PR does not update the pinned database. Its final ruled segment in 106:4 still uses mp, which the reader resolves as ma. Verify ml in a regenerated nimaz-data artifact and sync the pin before claiming the correction ships.
