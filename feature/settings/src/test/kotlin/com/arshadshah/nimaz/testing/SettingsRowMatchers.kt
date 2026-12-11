package com.arshadshah.nimaz.testing

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onLast

/**
 * The tappable settings **row** carrying [title], as opposed to the `Text` that renders the title.
 *
 * Two problems make a bare `onNodeWithText(title)` wrong on these screens, and both of them read
 * as the screen being broken rather than as a test artefact:
 *
 * - **A section header repeats its rows' words.** "Translation" is a section *and* a row on the
 *   Quran settings screen; "Mushaf Script" is a header and a dropdown label. `onNodeWithText`
 *   finds two nodes and fails with "expected exactly 1".
 * - **A disabled row is not merged.** `NimazSettingsItem` only attaches `Modifier.clickable` when
 *   it is enabled, so on a disabled row there is no merged parent and the match lands on the raw
 *   `Text` — which reports neither `enabled` nor `disabled`, and `assertIsNotEnabled` fails
 *   against a row that is, in fact, correctly disabled.
 *
 * Requiring a click action solves both: it picks the merged row over the header, and it is the
 * exact property "this row is off-limits" is about.
 */
fun ComposeContentTestRule.settingsRow(title: String): SemanticsNodeInteraction =
    onNode(hasText(title) and hasClickAction())

/**
 * Asserts that no *enabled* tappable row carries [title] — the shape a *disabled* settings row
 * takes.
 *
 * A disabled navigation row drops its `clickable`; a disabled **switch** row keeps its
 * `toggleable` (so TalkBack can still say "switch, off, disabled") but marks it disabled, and a
 * disabled click action cannot be performed. Either way the assertion that matters is that
 * nothing *enabled* is left to tap. A row that merely looked disabled and still fired its event
 * would be worse than one that was never dimmed.
 */
fun ComposeContentTestRule.assertSettingsRowNotTappable(title: String) {
    onNode(hasText(title) and hasClickAction() and isEnabled()).assertDoesNotExist()
}

/**
 * The same two, for a row that sits **inside an accordion**.
 *
 * Only an accordion's header is a tap target, so a row in its body keeps its own node; matching
 * in the unmerged tree keeps that true even where a parent merges its descendants.
 */
fun ComposeContentTestRule.accordionRow(title: String): SemanticsNodeInteraction =
    onAllNodes(hasAnyDescendant(hasText(title)) and hasClickAction(), useUnmergedTree = true)
        .onLast()

/**
 * How many *enabled* tappable things enclose [title] in the unmerged tree.
 *
 * Inside an accordion the answer is the assertion. An **enabled** row gives one — the row
 * itself, since the accordion's body is not a tap target (only its header is); a **disabled**
 * one gives none, because a disabled `NimazSettingsItem` either drops its `clickable` or keeps a
 * *disabled* `toggleable`, and only enabled click actions are counted.
 */
fun ComposeContentTestRule.tappableAncestorCount(title: String): Int =
    onAllNodes(
        hasAnyDescendant(hasText(title)) and hasClickAction() and isEnabled(),
        useUnmergedTree = true,
    )
        .fetchSemanticsNodes()
        .size
