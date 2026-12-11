package com.arshadshah.nimaz.presentation

import com.arshadshah.nimaz.testing.PresentationSourceRoots
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Regression guard: screens follow the app's theme, not the phone's (Q10).
 *
 * The app has its own Light / Dark / System setting. `isSystemInDarkTheme()` reads the *phone*,
 * so the tajweed colours were the light palette on a dark page whenever the two disagreed.
 * Components read `LocalIsDarkTheme`, which `NimazTheme` resolves from the setting; the theme
 * itself is the one place allowed to ask the phone, for the System choice.
 */
class AppThemeNotSystemThemeGuardTest {

    private val allowed = setOf("Theme.kt")

    @Test
    fun `nothing but the theme asks the phone whether it is dark`() {
        val offenders = PresentationSourceRoots.sources(PresentationSourceRoots.NAVIGABLE)
            .filterNot { it.name in allowed }
            .filter { file -> file.readText().contains("isSystemInDarkTheme()") }
            .map { it.name }

        assertThat(offenders).isEmpty()
    }
}
