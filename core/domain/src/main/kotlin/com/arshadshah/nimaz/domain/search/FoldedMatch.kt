package com.arshadshah.nimaz.domain.search

/**
 * Whether any of [fields] contains [query], ignoring case, Arabic vowel marks, alef forms and
 * Latin diacritics — the in-memory counterpart of the folded search index (C7).
 *
 * The name catalogues are filtered in memory rather than through the index, and that filter was
 * a plain `contains`: typing الرحمن could not find ٱلرَّحْمَٰنُ, and "rahman" could not find
 * "Ar-Raḥmān", while every database-backed source already folded both sides. Folding with
 * [ArabicSearchNormaliser] is what makes the Names screens and global search agree with the
 * rest of search.
 */
fun matchesFolded(query: String, vararg fields: String): Boolean {
    val folded = ArabicSearchNormaliser.fold(query)
    if (folded.isEmpty()) return false
    return fields.any { field ->
        field.contains(query, ignoreCase = true) || ArabicSearchNormaliser.fold(field).contains(folded)
    }
}
