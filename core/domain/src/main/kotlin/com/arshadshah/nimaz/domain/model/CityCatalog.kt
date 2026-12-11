package com.arshadshah.nimaz.domain.model

import java.text.Normalizer

data class SearchLocation(
    val name: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val region: CityRegion? = null,   // set for curated cities; null for Geocoder & recent results
    val flag: String? = null,         // country-flag emoji for curated cities; null otherwise
) {
    /**
     * Stable identity for a lazy-list `key`. Coordinates rather than the name: the same city
     * name recurs across countries, and the Geocoder and the curated catalogue can both
     * produce a row for one place with differently-cased names.
     */
    val key: String get() = "$latitude,$longitude"
}

/**
 * Geographic grouping for the curated city list shown on the Location screen.
 * `order` controls the display order of region groups in "All" mode.
 */
enum class CityRegion(val label: String, val order: Int) {
    MIDDLE_EAST("Middle East", 0),
    ASIA("Asia", 1),
    EUROPE("Europe", 2),
    AMERICAS("Americas", 3),
    AFRICA("Africa", 4),
}

/**
 * Curated set of notable cities (Muslim-majority + major diaspora), each tagged with a
 * [CityRegion] and its country-flag emoji. Flags are the one sanctioned emoji use in the app
 * (Location screen only) — see docs/ARCHITECTURE.md §7 / §9.
 */
val defaultPopularCities: List<SearchLocation> = listOf(
    // Middle East
    SearchLocation("Mecca", "Saudi Arabia", 21.4225, 39.8262, CityRegion.MIDDLE_EAST, "🇸🇦"),
    SearchLocation("Madinah", "Saudi Arabia", 24.4686, 39.6142, CityRegion.MIDDLE_EAST, "🇸🇦"),
    SearchLocation("Riyadh", "Saudi Arabia", 24.7136, 46.6753, CityRegion.MIDDLE_EAST, "🇸🇦"),
    SearchLocation("Jeddah", "Saudi Arabia", 21.4858, 39.1925, CityRegion.MIDDLE_EAST, "🇸🇦"),
    SearchLocation("Dubai", "United Arab Emirates", 25.2048, 55.2708, CityRegion.MIDDLE_EAST, "🇦🇪"),
    SearchLocation(
        "Abu Dhabi",
        "United Arab Emirates",
        24.4539,
        54.3773,
        CityRegion.MIDDLE_EAST,
        "🇦🇪"
    ),
    SearchLocation("Doha", "Qatar", 25.2854, 51.5310, CityRegion.MIDDLE_EAST, "🇶🇦"),
    SearchLocation("Kuwait City", "Kuwait", 29.3759, 47.9774, CityRegion.MIDDLE_EAST, "🇰🇼"),
    SearchLocation("Manama", "Bahrain", 26.2285, 50.5860, CityRegion.MIDDLE_EAST, "🇧🇭"),
    SearchLocation("Muscat", "Oman", 23.5880, 58.3829, CityRegion.MIDDLE_EAST, "🇴🇲"),
    SearchLocation("Jerusalem", "Palestine", 31.7683, 35.2137, CityRegion.MIDDLE_EAST, "🇵🇸"),
    SearchLocation("Amman", "Jordan", 31.9454, 35.9284, CityRegion.MIDDLE_EAST, "🇯🇴"),
    SearchLocation("Baghdad", "Iraq", 33.3152, 44.3661, CityRegion.MIDDLE_EAST, "🇮🇶"),
    SearchLocation("Tehran", "Iran", 35.6892, 51.3890, CityRegion.MIDDLE_EAST, "🇮🇷"),
    // Asia
    SearchLocation("Istanbul", "Türkiye", 41.0082, 28.9784, CityRegion.ASIA, "🇹🇷"),
    SearchLocation("Karachi", "Pakistan", 24.8607, 67.0011, CityRegion.ASIA, "🇵🇰"),
    SearchLocation("Lahore", "Pakistan", 31.5204, 74.3587, CityRegion.ASIA, "🇵🇰"),
    SearchLocation("Islamabad", "Pakistan", 33.6844, 73.0479, CityRegion.ASIA, "🇵🇰"),
    SearchLocation("Dhaka", "Bangladesh", 23.8103, 90.4125, CityRegion.ASIA, "🇧🇩"),
    SearchLocation("Delhi", "India", 28.6139, 77.2090, CityRegion.ASIA, "🇮🇳"),
    SearchLocation("Hyderabad", "India", 17.3850, 78.4867, CityRegion.ASIA, "🇮🇳"),
    SearchLocation("Jakarta", "Indonesia", -6.2088, 106.8456, CityRegion.ASIA, "🇮🇩"),
    SearchLocation("Kuala Lumpur", "Malaysia", 3.1390, 101.6869, CityRegion.ASIA, "🇲🇾"),
    SearchLocation("Singapore", "Singapore", 1.3521, 103.8198, CityRegion.ASIA, "🇸🇬"),
    // Europe
    SearchLocation("London", "United Kingdom", 51.5074, -0.1278, CityRegion.EUROPE, "🇬🇧"),
    SearchLocation("Birmingham", "United Kingdom", 52.4862, -1.8904, CityRegion.EUROPE, "🇬🇧"),
    // The app's own fallback location (`FallbackLocation`), so it can be found by name too.
    SearchLocation("Dublin", "Ireland", 53.3498, -6.2603, CityRegion.EUROPE, "🇮🇪"),
    SearchLocation("Paris", "France", 48.8566, 2.3522, CityRegion.EUROPE, "🇫🇷"),
    SearchLocation("Berlin", "Germany", 52.5200, 13.4050, CityRegion.EUROPE, "🇩🇪"),
    SearchLocation("Amsterdam", "Netherlands", 52.3676, 4.9041, CityRegion.EUROPE, "🇳🇱"),
    SearchLocation("Brussels", "Belgium", 50.8503, 4.3517, CityRegion.EUROPE, "🇧🇪"),
    SearchLocation("Sarajevo", "Bosnia and Herzegovina", 43.8563, 18.4131, CityRegion.EUROPE, "🇧🇦"),
    // Americas
    SearchLocation("New York", "United States", 40.7128, -74.0060, CityRegion.AMERICAS, "🇺🇸"),
    SearchLocation("Chicago", "United States", 41.8781, -87.6298, CityRegion.AMERICAS, "🇺🇸"),
    SearchLocation("Dearborn", "United States", 42.3223, -83.1763, CityRegion.AMERICAS, "🇺🇸"),
    SearchLocation("Toronto", "Canada", 43.6532, -79.3832, CityRegion.AMERICAS, "🇨🇦"),
    // Africa
    SearchLocation("Cairo", "Egypt", 30.0444, 31.2357, CityRegion.AFRICA, "🇪🇬"),
    SearchLocation("Casablanca", "Morocco", 33.5731, -7.5898, CityRegion.AFRICA, "🇲🇦"),
    SearchLocation("Lagos", "Nigeria", 6.5244, 3.3792, CityRegion.AFRICA, "🇳🇬"),
    SearchLocation("Kano", "Nigeria", 12.0022, 8.5920, CityRegion.AFRICA, "🇳🇬"),
    SearchLocation("Khartoum", "Sudan", 15.5007, 32.5599, CityRegion.AFRICA, "🇸🇩"),
    SearchLocation("Nairobi", "Kenya", -1.2921, 36.8219, CityRegion.AFRICA, "🇰🇪"),
)

/** Groups curated cities by region, preserving [CityRegion.order]; skips regions with no cities. */
fun groupCitiesByRegion(cities: List<SearchLocation>): List<Pair<CityRegion, List<SearchLocation>>> =
    cities.mapNotNull { city -> city.region?.let { it to city } }
        .groupBy({ it.first }, { it.second })
        .toList()
        .sortedBy { it.first.order }

/** Returns all cities when [region] is null, otherwise only that region's cities. */
fun citiesForRegion(cities: List<SearchLocation>, region: CityRegion?): List<SearchLocation> =
    if (region == null) cities else cities.filter { it.region == region }


/**
 * [text] lower-cased with its accents dropped — "Türkiye" reads as "turkiye" — one character for
 * one character, so an index found in the folded text is the same index in the original (the
 * search highlight relies on that).
 */
fun foldForSearch(text: String): String = buildString(text.length) {
    text.forEach { c ->
        val base = if (c.code < 0x80) c else Normalizer.normalize(c.toString(), Normalizer.Form.NFD)[0]
        append(base.lowercaseChar())
    }
}

/**
 * The curated cities that [query] could be the start of, best first.
 *
 * A city matches when the query, ignoring case and accents, starts its name or its country, or
 * any word in either ("lum" finds Kuala Lumpur, "turk" finds Istanbul through Türkiye). Cities
 * whose *name* matches come before those matched only through their country; otherwise the
 * catalogue's order is kept. A blank query matches nothing.
 *
 * This is what makes search work offline and on a partial word: the device Geocoder answers
 * "dub" with nothing, while the catalogue holds Dubai and Dublin.
 */
fun searchCuratedCities(cities: List<SearchLocation>, query: String): List<SearchLocation> {
    val needle = foldForSearch(query.trim())
    if (needle.isEmpty()) return emptyList()
    // The whole field first, so a query with a space in it ("kuala l") still matches.
    fun matches(field: String): Boolean {
        val folded = foldForSearch(field)
        return folded.startsWith(needle) ||
            folded.split(' ', '-', '\'', '’').any { it.startsWith(needle) }
    }
    val byName = cities.filter { matches(it.name) }
    val byCountry = cities.filter { it !in byName && matches(it.country) }
    return byName + byCountry
}

/**
 * [local] followed by those of [remote] that are not already in it. A remote place is the same as
 * a local one when the names agree (ignoring case and accents) and either the countries agree or
 * the two points are within about 50 km — the Geocoder's "Dublin" is a few hundred metres from
 * the catalogue's, while Dublin, Ohio is another city.
 */
fun mergeSearchResults(local: List<SearchLocation>, remote: List<SearchLocation>): List<SearchLocation> =
    local + remote.filterNot { r ->
        local.any { l ->
            foldForSearch(l.name) == foldForSearch(r.name) && (
                foldForSearch(l.country) == foldForSearch(r.country) ||
                    (kotlin.math.abs(l.latitude - r.latitude) < SAME_PLACE_DEGREES &&
                        kotlin.math.abs(l.longitude - r.longitude) < SAME_PLACE_DEGREES)
                )
        }
    }

/** About 50 km of latitude: two places of one name this close are the same place. */
private const val SAME_PLACE_DEGREES = 0.5
