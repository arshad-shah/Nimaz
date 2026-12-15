package com.arshadshah.nimaz.data.local.database.dao

/**
 * Escapes [raw] for use inside a `LIKE` pattern declared with `ESCAPE '\'`, so `%`, `_` and the
 * backslash itself each match only themselves.
 *
 * Every `LIKE` over typed text in this package goes through it — `HelpDao.searchStrings` (#734)
 * and the Dua, Hadith, Quran and Location searches (#821). The pattern is applied in a default
 * method on the DAO that wraps a `…Like` `@Query`, so a caller passes what the person typed and
 * cannot forget the escaping.
 */
fun escapeLike(raw: String): String = buildString(raw.length) {
    for (c in raw) {
        if (c == '\\' || c == '%' || c == '_') append('\\')
        append(c)
    }
}
