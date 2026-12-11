package com.arshadshah.nimaz.presentation

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File

/**
 * Q15: the Quran screens use the design system's icon button, not Material's bare one.
 *
 * The recitation bar's previous, next and settings were 38dp plain `IconButton`s, and eleven more
 * plain ones (top-bar actions, a 36dp khatam tick on every verse) were spread through the Quran
 * screens. `NimazIconButton` lays out at least 48dp and is announced as a button.
 */
class QuranUsesDesignSystemIconButtonsTest {

    private val plainIconButton = Regex("""(?<![A-Za-z])(IconButton|FilledIconButton)\(""")

    @Test
    fun `no plain IconButton in the Quran screens`() {
        val sources = File("src/main/kotlin").walkTopDown().filter { it.extension == "kt" }.toList()
        assertThat(sources.size).isAtLeast(80)

        val offenders = sources.flatMap { file ->
            file.readLines().mapIndexedNotNull { index, line ->
                "${file.name}:${index + 1}".takeIf {
                    !line.trimStart().startsWith("import") && plainIconButton.containsMatchIn(line)
                }
            }
        }

        assertThat(offenders).isEmpty()
    }
}
