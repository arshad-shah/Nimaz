package com.arshadshah.nimaz.presentation.screens.settings

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** The Location screen's pure text helpers: the place/country split and the search highlight. */
class LocationFormatTest {

    private val bold = SpanStyle(fontWeight = FontWeight.Bold, color = Color.Red)

    @Test
    fun `a stored name splits into the place and its country on the last comma`() {
        assertThat(splitPlaceName("Abbeyleix, Ireland")).isEqualTo(PlaceName("Abbeyleix", "Ireland"))
        assertThat(splitPlaceName("Washington, D.C., United States"))
            .isEqualTo(PlaceName("Washington, D.C.", "United States"))
    }

    @Test
    fun `a name with no country is all place`() {
        assertThat(splitPlaceName("Cairo")).isEqualTo(PlaceName("Cairo", null))
        // What a GPS fix the Geocoder could not name is stored as.
        assertThat(splitPlaceName("")).isEqualTo(PlaceName("", null))
        assertThat(splitPlaceName("Somewhere, ")).isEqualTo(PlaceName("Somewhere", null))
    }

    @Test
    fun `short coordinates keep two places`() {
        assertThat(formatCoordinates(52.9157, -7.3485, decimals = 2)).isEqualTo("52.92° N, 7.35° W")
        // The default is unchanged for every other caller.
        assertThat(formatCoordinates(21.4225, 39.8262)).isEqualTo("21.4225° N, 39.8262° E")
    }

    @Test
    fun `every match of the query is marked, whatever its case`() {
        val text = highlightMatches("Dubai Dubrovnik", "dub", bold)
        assertThat(text.text).isEqualTo("Dubai Dubrovnik")
        assertThat(text.spanStyles.map { it.start to it.end }).containsExactly(0 to 3, 6 to 9)
    }

    @Test
    fun `accents are ignored, the way search matches`() {
        val text = highlightMatches("Zürich", "zur", bold)
        assertThat(text.spanStyles.map { it.start to it.end }).containsExactly(0 to 3)
    }

    @Test
    fun `no query, or one that is not there, marks nothing`() {
        assertThat(highlightMatches("Dublin", "", bold).spanStyles).isEmpty()
        assertThat(highlightMatches("Dublin", "  ", bold).spanStyles).isEmpty()
        assertThat(highlightMatches("Dublin", "xyz", bold).spanStyles).isEmpty()
        assertThat(highlightMatches("Dub", "Dublin", bold).spanStyles).isEmpty()
    }

    @Test
    fun `the chosen city's accent spans the whole name, under the highlight`() {
        val base = SpanStyle(fontWeight = FontWeight.SemiBold)
        val text = highlightMatches("Dublin", " dub ", bold, base = base)
        assertThat(text.spanStyles.map { Triple(it.start, it.end, it.item) })
            .containsExactly(Triple(0, 6, base), Triple(0, 3, bold)).inOrder()
    }
}
