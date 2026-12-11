package com.arshadshah.nimaz.domain.model

/**
 * The marks a Qaida lesson teaches, and which characters of a cell show them.
 *
 * The rule the Qaida colours by: **only the mark the lesson is teaching is coloured**, and each
 * mark keeps one colour everywhere. A cell's `highlight_group` (from the shipped content) names
 * what it teaches; [forGroup] turns that free text into a [QaidaMark], and [highlights] finds the
 * characters of the cell's Arabic that carry it. The colour itself is the UI's business — it is
 * chosen by [QaidaMark.family], so a fatha and a fathatayn share red because both say "a".
 */
enum class QaidaMark(val family: QaidaMarkFamily) {
    FATHA(QaidaMarkFamily.A),
    KASRA(QaidaMarkFamily.I),
    DAMMA(QaidaMarkFamily.U),
    FATHATAYN(QaidaMarkFamily.A),
    KASRATAYN(QaidaMarkFamily.I),
    DAMMATAYN(QaidaMarkFamily.U),
    STANDING_FATHA(QaidaMarkFamily.A),
    STANDING_KASRA(QaidaMarkFamily.I),
    INVERTED_DAMMA(QaidaMarkFamily.U),

    /** A long vowel: the madd letter after its vowel, or the madda sign. */
    MADD(QaidaMarkFamily.MADD),

    /** A soft waw or yaa: carrying a sukoon after a fatha. */
    LEEN(QaidaMarkFamily.MADD),
    SUKOON(QaidaMarkFamily.SUKOON),
    SHADDA(QaidaMarkFamily.SHADDA),
}

/** One colour per family: what the mark sounds like, not how it is drawn. */
enum class QaidaMarkFamily { A, I, U, MADD, SUKOON, SHADDA }

object QaidaMarks {

    private const val FATHATAN = 'ً'
    private const val DAMMATAN = 'ٌ'
    private const val KASRATAN = 'ٍ'
    private const val FATHA = 'َ'
    private const val DAMMA = 'ُ'
    private const val KASRA = 'ِ'
    private const val SHADDA = 'ّ'
    private const val SUKOON = 'ْ'
    private const val MADDAH = 'ٓ'
    private const val SUBSCRIPT_ALEF = 'ٖ'
    private const val INVERTED_DAMMA = 'ٗ'
    private const val DAGGER_ALEF = 'ٰ'
    private const val ALEF = 'ا'
    private const val ALEF_MADDA = 'آ'
    private const val WAW = 'و'
    private const val YAA = 'ي'
    private const val ALEF_MAKSURA = 'ى'

    /**
     * Every `highlight_group` the content ships (data-v11), and what it teaches.
     *
     * `muqattaat` (lesson 3) teaches the elongation of the disjoined letters' names, which the
     * text marks with the madda sign and the dagger alif — so it is [QaidaMark.MADD].
     * `word` (lesson 17) and a missing group (lessons 1, 2, 6, 9) teach no single mark.
     */
    private val GROUPS: Map<String, QaidaMark> = mapOf(
        "fatha" to QaidaMark.FATHA,
        "kasra" to QaidaMark.KASRA,
        "damma" to QaidaMark.DAMMA,
        "tanween_fath" to QaidaMark.FATHATAYN,
        "tanween_kasr" to QaidaMark.KASRATAYN,
        "tanween_damm" to QaidaMark.DAMMATAYN,
        "standing_fatha" to QaidaMark.STANDING_FATHA,
        "standing_kasra" to QaidaMark.STANDING_KASRA,
        "inverted_damma" to QaidaMark.INVERTED_DAMMA,
        "madd" to QaidaMark.MADD,
        "muqattaat" to QaidaMark.MADD,
        "leen" to QaidaMark.LEEN,
        "sukoon" to QaidaMark.SUKOON,
        "shadda" to QaidaMark.SHADDA,
    )

    /**
     * The mark a cell teaches. Exact groups first; a group the table does not know still matches
     * a vowel it names ("Lesson 4 - KASRA marks"), so a renamed group degrades to the right
     * colour rather than to none.
     */
    fun forGroup(group: String?): QaidaMark? {
        val key = group?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        GROUPS[key]?.let { return it }
        return when {
            "kasra" in key -> QaidaMark.KASRA
            "damma" in key -> QaidaMark.DAMMA
            "fatha" in key -> QaidaMark.FATHA
            else -> null
        }
    }

    /** The marks a lesson teaches, in the order its cells first teach them. */
    fun taughtIn(groups: List<String?>): List<QaidaMark> =
        groups.mapNotNull(::forGroup).distinct()

    /**
     * The indices of [text] that show [mark] — and nothing else, so a lesson about the dagger
     * alif does not also colour the fatha beside it.
     */
    fun highlights(text: String, mark: QaidaMark?): Set<Int> {
        if (mark == null) return emptySet()
        val single: Char? = when (mark) {
            QaidaMark.FATHA -> FATHA
            QaidaMark.KASRA -> KASRA
            QaidaMark.DAMMA -> DAMMA
            QaidaMark.FATHATAYN -> FATHATAN
            QaidaMark.KASRATAYN -> KASRATAN
            QaidaMark.DAMMATAYN -> DAMMATAN
            QaidaMark.STANDING_FATHA -> DAGGER_ALEF
            QaidaMark.STANDING_KASRA -> SUBSCRIPT_ALEF
            QaidaMark.INVERTED_DAMMA -> INVERTED_DAMMA
            QaidaMark.SUKOON -> SUKOON
            QaidaMark.SHADDA -> SHADDA
            QaidaMark.MADD, QaidaMark.LEEN -> null
        }
        if (single != null) return text.indices.filter { text[it] == single }.toSet()
        return if (mark == QaidaMark.LEEN) leenLetters(text) else maddSigns(text)
    }

    /** Convenience for one cell: what its group teaches, where. */
    fun highlights(text: String, group: String?): Set<Int> = highlights(text, forGroup(group))

    private fun Char.isMark(): Boolean = code in 0x064B..0x065F || this == DAGGER_ALEF

    /** The marks written on the letter at [index] (the run of combining marks after it). */
    private fun marksAfter(text: String, index: Int): String {
        var end = index + 1
        while (end < text.length && text[end].isMark()) end++
        return text.substring(index + 1, end)
    }

    /** The marks on the letter before [index]: the run of combining marks just before it. */
    private fun marksBefore(text: String, index: Int): String {
        var start = index
        while (start > 0 && text[start - 1].isMark()) start--
        return text.substring(start, index)
    }

    /**
     * Long vowels: alif after a fatha, waw after a damma, yaa after a kasra — each carrying no
     * vowel of its own — plus the madda sign, written either as its own mark or inside آ.
     * In lesson 3 the disjoined letters' names are drawn long by the madda and the dagger alif.
     */
    private fun maddSigns(text: String): Set<Int> = text.indices.filter { i ->
        val ch = text[i]
        when (ch) {
            MADDAH, ALEF_MADDA, DAGGER_ALEF -> true
            ALEF, ALEF_MAKSURA -> FATHA in marksBefore(text, i) && marksAfter(text, i).none { it in VOWELS }
            WAW -> DAMMA in marksBefore(text, i) && marksAfter(text, i).none { it in VOWELS }
            YAA -> KASRA in marksBefore(text, i) && marksAfter(text, i).none { it in VOWELS }
            else -> false
        }
    }.toSet()

    /** Soft letters: a waw or yaa carrying a sukoon, after a fatha. */
    private fun leenLetters(text: String): Set<Int> = text.indices.filter { i ->
        (text[i] == WAW || text[i] == YAA) &&
            FATHA in marksBefore(text, i) && SUKOON in marksAfter(text, i)
    }.toSet()

    private val VOWELS = setOf(FATHA, KASRA, DAMMA, FATHATAN, KASRATAN, DAMMATAN, SUKOON, SHADDA)
}
