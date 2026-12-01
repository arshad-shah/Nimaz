package com.arshadshah.nimaz.presentation.screens.settings

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import com.arshadshah.nimaz.domain.model.foldForSearch
import java.util.Locale
import kotlin.math.abs

/**
 * Formats a coordinate pair with sign-derived hemispheres, e.g. "21.4225° N, 39.8262° E".
 *
 * @param decimals places after the point. Four (~11m) where the figure is the point; two (~1km)
 *   beside a place's name, where it only has to tell two places apart and must fit a phone row.
 */
fun formatCoordinates(latitude: Double, longitude: Double, decimals: Int = 4): String {
    val ns = if (latitude >= 0) "N" else "S"
    val ew = if (longitude >= 0) "E" else "W"
    return String.format(
        Locale.US, "%.${decimals}f° %s, %.${decimals}f° %s", abs(latitude), ns, abs(longitude), ew,
    )
}

/**
 * A stored place name split into the place and its country.
 *
 * Selecting a city stores "Abbeyleix, Ireland" as one string, and the Geocoder names a GPS fix
 * the same way. The row shows the city as its title and the country in its subtitle, so this
 * splits on the **last** comma — "Washington, D.C., United States" keeps its own. A name with no
 * comma is all place and no country.
 */
data class PlaceName(val place: String, val country: String?)

fun splitPlaceName(stored: String): PlaceName {
    val cut = stored.lastIndexOf(", ")
    if (cut <= 0) return PlaceName(stored.trim(), null)
    val country = stored.substring(cut + 2).trim()
    return PlaceName(stored.substring(0, cut).trim(), country.ifEmpty { null })
}

/**
 * [text] with every occurrence of [query], ignoring case and accents, drawn in [highlight] — the letters a
 * search matched, so a reader can see *why* "Dubrovnik" answered "dub". [base], when given, spans
 * the whole text first (the chosen city's accent), and the highlight is drawn over it.
 */
fun highlightMatches(
    text: String,
    query: String,
    highlight: SpanStyle,
    base: SpanStyle? = null,
): AnnotatedString = buildAnnotatedString {
    append(text)
    if (base != null) addStyle(base, 0, text.length)
    // Folded the way search matches — case and accents ignored, one character for one, so an
    // index in the folded name is the same index in the name drawn.
    val needle = foldForSearch(query.trim())
    if (needle.isEmpty()) return@buildAnnotatedString
    val haystack = foldForSearch(text)
    var from = 0
    while (from <= text.length - needle.length) {
        val at = haystack.indexOf(needle, startIndex = from)
        if (at < 0) break
        addStyle(highlight, at, at + needle.length)
        from = at + needle.length
    }
}
