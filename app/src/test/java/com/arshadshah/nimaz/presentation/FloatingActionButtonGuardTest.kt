package com.arshadshah.nimaz.presentation

import com.arshadshah.nimaz.testing.PresentationSourceRoots
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Regression guard: a floating action button is `NimazFab`, never Material's directly (#830).
 *
 * Four screens called `FloatingActionButton(…)` with their own colours until #830 moved them onto
 * the `NimazFab` atom — the extended, labelled Expressive FAB — which is rule 8 for this control.
 * The atom itself is the one file allowed to name Material's.
 */
class FloatingActionButtonGuardTest {

    private val allowed = setOf("NimazFab.kt")
    private val rawFab = Regex("""\b(Small|Medium|Large)?(Extended)?FloatingActionButton\(""")

    @Test
    fun `no screen draws a raw Material floating action button`() {
        val offenders = PresentationSourceRoots.sources(PresentationSourceRoots.ALL)
            .filterNot { it.name in allowed }
            .filter { file ->
                file.readLines().any { line -> !line.trimStart().startsWith("//") && rawFab.containsMatchIn(line) }
            }
            .map { it.name }

        assertThat(offenders).isEmpty()
    }
}
