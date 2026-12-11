package com.arshadshah.nimaz.presentation.screens.hadith

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.HadithChapter

/**
 * The short name a reader cites a collection by, for the collection's key in the data.
 *
 * The content stores a hadith's reference as `"<collection>:<number>"` (`"bukhari:299"`), and the
 * reader printed it verbatim. Null for a key this app does not ship, so an unknown collection
 * falls back to the reference as it came rather than to a wrong name.
 */
@StringRes
internal fun hadithCollectionShortName(collectionKey: String): Int? = when (collectionKey.lowercase()) {
    "bukhari" -> R.string.hadith_reference_bukhari
    "muslim" -> R.string.hadith_reference_muslim
    "abudawud" -> R.string.hadith_reference_abudawud
    "tirmidhi" -> R.string.hadith_reference_tirmidhi
    "nasai" -> R.string.hadith_reference_nasai
    "ibnmajah" -> R.string.hadith_reference_ibnmajah
    else -> null
}

/**
 * The reference as a reader would say it: `"bukhari:299"` becomes "Bukhari 299", in the reader's
 * language. Anything that is not `<known collection>:<number>` — including the already-readable
 * "Sahih al-Bukhari 1" some rows carry — is returned unchanged.
 */
@Composable
internal fun hadithReferenceLabel(reference: String): String {
    val key = reference.substringBefore(':', missingDelimiterValue = "").trim()
    val number = reference.substringAfter(':', missingDelimiterValue = "").trim()
    val label = hadithCollectionShortName(key)?.takeIf { number.isNotEmpty() }
    return if (label != null) stringResource(label, number) else reference
}

/**
 * Whether a chapter's English name says nothing but its number ("Chapter 1").
 *
 * Some collections ship that as the name, and the reader titled itself with it and then printed
 * "Chapter 1" again underneath — the same words twice. A name like that is left out, and the
 * number alone stands.
 */
internal fun isNumberOnlyChapterName(name: String): Boolean =
    NUMBER_ONLY_CHAPTER.matches(name.trim())

private val NUMBER_ONLY_CHAPTER = Regex("""(?i)^chapter\s*\d+$""")

/**
 * The line under the reader's title: "Chapter 1 · Menstrual periods", or "Chapter 1" when the
 * chapter has no name of its own.
 */
@Composable
internal fun hadithChapterLabel(chapter: HadithChapter): String {
    val name = chapter.nameEnglish.trim().takeUnless { it.isBlank() || isNumberOnlyChapterName(it) }
    return if (name != null) {
        stringResource(R.string.hadith_chapter_titled_format, chapter.chapterNumber, name)
    } else {
        stringResource(R.string.hadith_chapter_format, chapter.chapterNumber)
    }
}
