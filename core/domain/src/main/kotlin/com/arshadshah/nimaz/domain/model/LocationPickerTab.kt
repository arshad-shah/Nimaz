package com.arshadshah.nimaz.domain.model

/**
 * The two tabs of the location picker: the places that are yours (where you are now, GPS and
 * recents) and the long curated catalogue by region.
 *
 * Stored by enum name in `location_picker_tab`, so the picker reopens on the tab last used.
 */
enum class LocationPickerTab {
    PLACES,
    BROWSE;

    companion object {
        /** The tab a fresh install opens on — the short list, not the catalogue. */
        val DEFAULT: LocationPickerTab = PLACES

        /** Maps a stored name back; an empty, unknown or retired name is [DEFAULT]. */
        fun fromName(name: String?): LocationPickerTab =
            entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}
