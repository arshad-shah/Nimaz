package com.arshadshah.nimaz.presentation.screens.dua

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material.icons.filled.Warning
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Every dua category's icon comes from the emoji code the content ships (U28).
 *
 * The codes are language-independent, so the icon is the same in every locale; what can go wrong
 * is a code this build does not map — it falls back to the mosque — or one mapped to the wrong
 * thing, as the dove on "Hardship & Calamity" was mapped to a warning triangle.
 */
class DuaCategoryIconTest {

    /** `dua_categories.icon` in data-v11, all 43 rows (🤲 is used twice). */
    private val shipped = listOf(
        "🌅", "🌙", "🤲", "☀️", "😴", "🏠", "🚪", "🕌", "🕋", "🍽️", "✨", "✈️", "🌧️", "💚",
        "🙏", "🚿", "🚻", "📣", "👕", "🌟", "🤧", "📖", "💰", "💊", "🕊️", "😤", "💳", "📜",
        "🌿", "💍", "🐫", "🌹", "🛡️", "🧎", "🌃", "🪦", "🌛", "⚔️", "🌬️", "🤍", "📿", "🤝",
    )

    @Test
    fun `no shipped category is drawn with a warning triangle`() {
        shipped.forEach { code ->
            assertThat(getCategoryIcon(code)).isNotEqualTo(Icons.Default.Warning)
        }
    }

    @Test
    fun `the mosque is only for the categories that are about the mosque or prayer`() {
        val mosque = shipped.filter { getCategoryIcon(it) == Icons.Default.Mosque }
        assertThat(mosque).containsExactly("🤲", "🕌", "🕋", "🧎")
    }

    @Test
    fun `an unknown or missing code falls back to the mosque rather than failing`() {
        assertThat(getCategoryIcon("🦄")).isEqualTo(Icons.Default.Mosque)
        assertThat(getCategoryIcon(null)).isEqualTo(Icons.Default.Mosque)
    }
}
