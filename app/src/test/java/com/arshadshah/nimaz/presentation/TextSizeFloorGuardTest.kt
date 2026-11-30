package com.arshadshah.nimaz.presentation

import com.arshadshah.nimaz.testing.PresentationSourceRoots
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Regression guard: no text in the app is set below 11sp (U24).
 *
 * The progress card, the calendar's Hijri overlay, the compass, the solar arc and the A–Z rail
 * used fixed 7–10sp sizes, under Android's readable minimum, and a fixed `sp` below the floor
 * stays unreadable for anyone who has not turned their font scale up. Widgets are excluded:
 * Glance sizes text against a launcher cell, not a screen.
 *
 * The scan matches literal `fontSize = N.sp` arguments and `.copy(fontSize = N.sp)`, which is
 * every way the offenders were written.
 */
class TextSizeFloorGuardTest {

    /**
     * Files still allowed one small size, each with the item that owns its redesign. The Quran
     * reader's 7sp khatam percentage inside a 28dp ring is Q13 (the khatam badge rebuild in the
     * Quran batch); it is listed so this guard can land first, and Q13 removes the entry.
     */
    private val pendingRedesign = setOf("QuranReaderScreen.kt")

    private val tooSmall = Regex("""fontSize\s*=\s*(\d+(?:\.\d+)?)\.sp""")

    @Test
    fun `no text outside the widgets is smaller than 11sp`() {
        val sources = PresentationSourceRoots.sources(PresentationSourceRoots.NAVIGABLE)
        assertThat(sources.size).isAtLeast(250)

        val offenders = sources.filterNot { it.name in pendingRedesign }.flatMap { file ->
            file.readLines().mapIndexedNotNull { index, line ->
                tooSmall.findAll(line)
                    .map { it.groupValues[1].toDouble() }
                    .firstOrNull { it < 11.0 }
                    ?.let { "${file.name}:${index + 1}  ${line.trim()}" }
            }
        }

        assertThat(offenders).isEmpty()
    }
}
