package com.arshadshah.nimaz.domain.model

/**
 * The whole Madani mushaf's structure, as shipped: every surah, every page's ayah range, and —
 * worked out separately, straight from the content database's own `ayahs.page` and `ayahs.juz`
 * columns — the page and juz span of every surah and the verse every juz opens on.
 *
 * Read from `quran/madani-structure.tsv`, exported from the shipped database (the header of
 * that file has the queries). Tests feed [surahs] and [pagination] through the app's own code
 * and compare with the `expected*` figures, so "correct for the whole Qur'an" is checked against
 * the data rather than against a second copy of the same arithmetic.
 */
object QuranStructureFixture {

    /** One surah's expected span, from `ayahs` grouped by surah. */
    data class ExpectedSurahSpan(
        val surahNumber: Int,
        val pages: IntRange,
        val juz: IntRange,
    )

    /** Where a juz opens, from the first ayah carrying that juz number. */
    data class ExpectedJuzStart(val juz: Int, val surahNumber: Int, val ayahNumber: Int)

    /**
     * One row of the `juzs` table, plus the verse the juz is named by and that verse's first
     * four tokens as the database stores them (rub marker `۞` and pause marks included).
     */
    data class JuzRow(
        val juz: Int,
        val startAyahId: Int,
        val endAyahId: Int,
        val namingAyahId: Int,
        val namingAyahOpening: String,
    )

    val surahs: List<Surah>
    val pageRanges: List<PageAyahRange>
    val rukuCounts: Map<Int, Int>
    val sajdahSurahs: Set<Int>
    val expectedSurahSpans: List<ExpectedSurahSpan>
    val expectedJuzStarts: List<ExpectedJuzStart>
    val juzRows: List<JuzRow>

    /** The `juzs` table as the repository returns it. */
    val juzRanges: List<JuzRange> get() = juzRows.map { JuzRange(it.juz, it.startAyahId, it.endAyahId) }

    /** The 30 juz headings the use case builds from [juzRows]. */
    val juzHeadings: List<JuzHeading>
        get() = juzRows.map {
            JuzHeading(it.juz, it.startAyahId, it.endAyahId, QuranStructure.openingWords(it.namingAyahOpening))
        }

    /** The Madani pagination, built the way the app builds it from `ayahs.page`. */
    val pagination: MushafPagination get() = MushafPagination.from(MushafScript.MADANI, pageRanges)

    init {
        val lines = checkNotNull(
            QuranStructureFixture::class.java.classLoader
                ?.getResourceAsStream("quran/madani-structure.tsv")
        ) { "quran/madani-structure.tsv is missing from the test fixtures" }
            .bufferedReader().readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { it.split('\t') }

        val surahRows = lines.filter { it[0] == "S" }
        val pageRows = lines.filter { it[0] == "P" }
            .map { PageAyahRange(it[1].toInt(), it[2].toInt(), it[3].toInt(), it[4].toInt()) }

        // A surah's Madani start page, as the `surahs.start_page` column carries it.
        var firstAyahId = 1
        surahs = surahRows.map { row ->
            val number = row[1].toInt()
            val verses = row[2].toInt()
            val startPage = pageRows.first { firstAyahId in it.minAyahId..it.maxAyahId }.page
            firstAyahId += verses
            Surah(
                number = number,
                nameArabic = "سورة $number",
                nameEnglish = "Surah $number",
                nameTransliteration = "Surah $number",
                revelationType = RevelationType.valueOf(row[3]),
                ayahCount = verses,
                orderInMushaf = number,
                startPage = startPage,
            )
        }
        pageRanges = pageRows
        rukuCounts = surahRows.associate { it[1].toInt() to it[4].toInt() }
        sajdahSurahs = surahRows.filter { it[5] == "1" }.map { it[1].toInt() }.toSet()
        expectedSurahSpans = lines.filter { it[0] == "ES" }.map {
            ExpectedSurahSpan(
                surahNumber = it[1].toInt(),
                pages = it[2].toInt()..it[3].toInt(),
                juz = it[4].toInt()..it[5].toInt(),
            )
        }
        expectedJuzStarts = lines.filter { it[0] == "EJ" }.map {
            ExpectedJuzStart(it[1].toInt(), it[2].toInt(), it[3].toInt())
        }
        juzRows = lines.filter { it[0] == "J" }.map {
            JuzRow(it[1].toInt(), it[2].toInt(), it[3].toInt(), it[4].toInt(), it[5])
        }
    }
}
