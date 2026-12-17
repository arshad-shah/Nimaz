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
