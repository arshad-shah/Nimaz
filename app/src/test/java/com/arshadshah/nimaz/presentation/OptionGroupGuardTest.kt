package com.arshadshah.nimaz.presentation

import com.arshadshah.nimaz.testing.PresentationSourceRoots
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Regression guard: choosing a value is `NimazOptionGroup`, switching a tab is
 * `NimazSegmentedControl` (#830).
 *
 * The two looked identical — a tray with a white pill — so recording a prayer's status read the
 * same as switching a list's tab. The owner's rule: a value is connected buttons whose chosen one
 * fills with colour, a tab keeps the pill. These are the files that pick a value; each one moved
 * onto the option group and must not drift back.
 */
class OptionGroupGuardTest {

    private val valuePickers = setOf(
        "PrayerTrackerDayCard.kt", // a prayer's status
        "HomePrayerCard.kt", // the same status, from Home
        "FastingDayCard.kt", // fasted / not fasting / exempt
        "RecitationSheet.kt", // repeat and speed
        "LearnToPrayScreen.kt", // man / woman
        "TafseerPageContent.kt", // the tafseer source
    )

    private val segmented = Regex("""\bNimazSegmentedControl\(""")

    /** Material 3 Expressive's toggle buttons, which only the atom may call. */
    private val rawToggle = Regex("""\b(ToggleButton|ButtonGroupDefaults\.connected\w*)\(""")

    private fun code(file: java.io.File) =
        file.readLines().filterNot { it.trimStart().startsWith("//") || it.trimStart().startsWith("*") }

    @Test
    fun `a value picker uses NimazOptionGroup, never the segmented control`() {
        val files = PresentationSourceRoots.sources(PresentationSourceRoots.ALL)
            .filter { it.name in valuePickers }
        // Every listed file must still exist, or a rename would silently retire the guard.
        assertThat(files.map { it.name }.toSet()).isEqualTo(valuePickers)

        val offenders = files.filter { file -> code(file).any(segmented::containsMatchIn) }
        assertThat(offenders.map { it.name }).isEmpty()

        val adopters = files.filter { file -> code(file).any { "NimazOptionGroup(" in it } }
        assertThat(adopters.map { it.name }.toSet()).isEqualTo(valuePickers)
    }

    @Test
    fun `no screen calls Material's toggle buttons directly`() {
        val offenders = PresentationSourceRoots.sources(PresentationSourceRoots.ALL)
            .filterNot { it.name == "NimazOptionGroup.kt" }
            .filter { file -> code(file).any(rawToggle::containsMatchIn) }
            .map { it.name }

        assertThat(offenders).isEmpty()
    }
}
