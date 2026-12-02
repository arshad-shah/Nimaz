package com.arshadshah.nimaz.domain.model

/**
 * A Qur'an reference as the name catalogues write it — "2:255", or a passage "2:30-39" — as the
 * verse it opens on (U19). The chips on the Names and Prophets pages looked and announced as
 * buttons and did nothing; this is what lets them open the reader.
 *
 * Returns null for anything that is not a real surah and verse, so a malformed reference shows
 * as a disabled chip rather than opening the wrong place.
 */
object VerseReference {

    private val PATTERN = Regex("""^\s*(\d{1,3})\s*:\s*(\d{1,3})(?:\s*-\s*\d{1,3})?\s*$""")

    fun parse(text: String): ContentTarget.Ayah? {
        val match = PATTERN.matchEntire(text) ?: return null
        val surah = match.groupValues[1].toInt()
        val ayah = match.groupValues[2].toInt()
        if (surah !in 1..114 || ayah < 1) return null
        return ContentTarget.Ayah(surah, ayah)
    }
}
