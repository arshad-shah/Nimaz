package com.arshadshah.nimaz.presentation.components.molecules

import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.presentation.components.organisms.isBookmarked
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The reader's marks on a Mushaf page (#718): which verses carry which glyph, and what the
 * verse popup says about a bookmark.
 */
class AyahMarkersTest {

    @Test
    fun `each verse carries exactly the marks its sources give it`() {
        val markers = ayahMarkersOf(
            bookmarkedAyahIds = setOf(1, 2),
            favouriteAyahIds = setOf(2, 3),
            ayahNotes = mapOf(3 to "a note"),
        )

        assertThat(markers).containsExactly(
            1, AyahMarkers(isBookmarked = true),
            2, AyahMarkers(isBookmarked = true, isFavourite = true),
            3, AyahMarkers(isFavourite = true, hasNote = true),
        )
        assertThat(markers.getValue(2).count).isEqualTo(2)
    }

    @Test
    fun `an unmarked verse is absent rather than mapped to nothing`() {
        assertThat(ayahMarkersOf(emptySet(), emptySet(), emptyMap())).isEmpty()
        assertThat(AyahMarkers.NONE.isEmpty).isTrue()
    }

    @Test
    fun `the popup reads the live marks over the flag stamped when the page was fetched`() {
        // The page was fetched while the verse was bookmarked; it has since been removed.
        val stale = ayah(id = 7, isBookmarked = true)

        assertThat(emptyMap<Int, AyahMarkers>().isBookmarked(stale)).isFalse()
        assertThat(mapOf(7 to AyahMarkers(isBookmarked = true)).isBookmarked(ayah(7, false))).isTrue()
        // A host that tracks no marks falls back to the ayah's own flag.
        assertThat((null as Map<Int, AyahMarkers>?).isBookmarked(stale)).isTrue()
    }

    private fun ayah(id: Int, isBookmarked: Boolean) = Ayah(
        id = id,
        surahNumber = 1,
        ayahNumber = id,
        textArabic = "",
        textSimple = "",
        juzNumber = 1,
        hizbNumber = 1,
        rubNumber = 1,
        pageNumber = 1,
        sajdaType = null,
        sajdaNumber = null,
        isBookmarked = isBookmarked,
    )
}
