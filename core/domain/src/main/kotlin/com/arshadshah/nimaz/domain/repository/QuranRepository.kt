package com.arshadshah.nimaz.domain.repository

import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.domain.model.AyahTheme
import com.arshadshah.nimaz.domain.model.MushafPageLayout
import com.arshadshah.nimaz.domain.model.MushafScript
import com.arshadshah.nimaz.domain.model.PageAyahRange
import com.arshadshah.nimaz.domain.model.QuranBookmark
import com.arshadshah.nimaz.domain.model.QuranFavorite
import com.arshadshah.nimaz.domain.model.QuranSearchResult
import com.arshadshah.nimaz.domain.model.QuranTopic
import com.arshadshah.nimaz.domain.model.ReadingProgress
import com.arshadshah.nimaz.domain.model.RevelationType
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.domain.model.SurahInfo
import com.arshadshah.nimaz.domain.model.SurahOverview
import com.arshadshah.nimaz.domain.model.SurahTopic
import com.arshadshah.nimaz.domain.model.SurahWithAyahs
import com.arshadshah.nimaz.domain.model.TopicDetail
import com.arshadshah.nimaz.domain.model.TopicTree
import com.arshadshah.nimaz.domain.model.Translator
import com.arshadshah.nimaz.domain.model.JuzRange
import com.arshadshah.nimaz.domain.search.SearchMatch
import kotlinx.coroutines.flow.Flow

interface QuranRepository {
    // Surah operations
    fun getAllSurahs(): Flow<List<Surah>>
    suspend fun getSurahByNumber(surahNumber: Int): Surah?
    fun getSurahsByRevelationType(type: RevelationType): Flow<List<Surah>>
    fun searchSurahs(query: String, match: SearchMatch = SearchMatch.AUTO): Flow<List<Surah>>

    // Ayah operations
    fun getAyahsBySurah(surahNumber: Int): Flow<List<Ayah>>
    suspend fun getAyahById(ayahId: Int): Ayah?

    /** Batched [getAyahById]; order is not guaranteed, look results up by id. */
    suspend fun getAyahsByIds(ayahIds: List<Int>): List<Ayah>
    fun getAyahsByJuz(juzNumber: Int, translatorId: String? = null): Flow<List<Ayah>>
    /**
     * The ayahs printed on [pageNumber] of [script]'s edition. Ayah-flow editions (Madani)
     * come from the `ayahs.page` column; line-accurate editions are resolved through their
     * own pagination, so the reader, the page info bar and khatam page marking all act on
     * the ayahs actually on the rendered page (#325).
     */
    fun getAyahsByPage(
        pageNumber: Int,
        translatorId: String? = null,
        script: MushafScript = MushafScript.DEFAULT
    ): Flow<List<Ayah>>

    fun getSajdaAyahs(): Flow<List<Ayah>>

    /** [script]'s page→ayah mapping, ordered by page. Empty when the edition has no data. */
    suspend fun getPageAyahRanges(script: MushafScript = MushafScript.DEFAULT): List<PageAyahRange>

    /** The content database's `juzs` table, ordered by juz. Empty when it has no rows. */
    suspend fun getJuzRanges(): List<JuzRange>

    /**
     * [script]'s line-accurate layout of [page], grouped by printed line. Returns an empty
     * [MushafPageLayout] for an ayah-flow edition or a page with no layout data. Triggers
     * that edition's one-time seeding on first use.
     */
    suspend fun getMushafPageLayout(
        page: Int,
        script: MushafScript = MushafScript.DEFAULT
    ): MushafPageLayout

    // Surah with Ayahs
    fun getSurahWithAyahs(surahNumber: Int, translatorId: String?): Flow<SurahWithAyahs?>

    // Translation operations
    /** Every translation the app ships, in catalogue order. */
    suspend fun getAvailableTranslators(): List<Translator>
    fun getTranslationsForAyahs(ayahIds: List<Int>, translatorId: String): Flow<Map<Int, String>>

    // Search operations
    fun searchQuran(
        query: String,
        translatorId: String?,
        match: SearchMatch = SearchMatch.AUTO,
    ): Flow<List<QuranSearchResult>>

    // Bookmark operations
    fun getAllBookmarks(): Flow<List<QuranBookmark>>
    suspend fun getBookmarkByAyahId(ayahId: Int): QuranBookmark?
    fun isAyahBookmarked(ayahId: Int): Flow<Boolean>
    suspend fun toggleBookmark(ayahId: Int, surahNumber: Int, ayahNumber: Int)
    suspend fun addBookmark(
        ayahId: Int,
        surahNumber: Int,
        ayahNumber: Int,
        note: String?,
        color: String?
    )

    suspend fun updateBookmark(bookmark: QuranBookmark)
    suspend fun deleteBookmark(ayahId: Int)

    // Favorite operations
    fun getAllFavorites(): Flow<List<QuranFavorite>>
    fun getFavoriteAyahIds(): Flow<List<Int>>
    suspend fun toggleFavorite(ayahId: Int, surahNumber: Int, ayahNumber: Int)

    // Reading progress
    fun getReadingProgress(): Flow<ReadingProgress?>
    suspend fun updateReadingPosition(surah: Int, ayah: Int, page: Int, juz: Int)
    suspend fun incrementAyahsRead(count: Int)

    // Surah info
    suspend fun getSurahInfo(surahNumber: Int): SurahInfo?

    /**
     * How many rukūʿ each surah is divided into, keyed by surah number.
     *
     * From `surah_structure`, which answers it in one row per surah rather than a scan of
     * `rukus`. Empty on a device whose structure table has not been filled yet, so callers
     * must treat a missing surah as "unknown" and show nothing.
     */
    fun getSurahRukuCounts(): Flow<Map<Int, Int>>

    /**
     * The thematic layer (schemaVersion 24). Every method here answers "nothing" rather than
     * throwing on a device whose artifact predates it — the tables exist from the migration,
     * the rows arrive with the artifact, and the gap between the two is a normal state.
     */
    suspend fun getSurahOverview(surahNumber: Int): SurahOverview?
    suspend fun getThemesForSurah(surahNumber: Int): List<AyahTheme>
    suspend fun getThemeForAyah(surahNumber: Int, ayahNumber: Int): AyahTheme?
    suspend fun getTopicTreeRoots(tree: TopicTree): List<QuranTopic>

    /**
     * One topic's children in [tree]. Empty for a leaf, which is most of the 2,512 topics.
     *
     * Separate from [getTopicDetail] because expanding a node needs the children and nothing
     * else, and the detail resolves a breadcrumb, the related topics and every citation —
     * 153 rows for "Allah" — to answer a question about one column.
     */
    suspend fun getTopicChildren(topicId: Int, tree: TopicTree): List<QuranTopic>

    /** The ids in [tree] that have children, so a row knows whether it is a branch. */
    suspend fun getBranchTopicIds(tree: TopicTree): Set<Int>

    /**
     * Every topic in the catalogue, for the recursive roll-up of verse counts.
     *
     * Deliberately unfiltered by tree: a topic belongs to more than one hierarchy, and the fold
     * is cheaper over one list than over three near-identical ones.
     */
    suspend fun getAllTopics(): List<QuranTopic>

    /**
     * Every citation, as verse ids keyed by topic id. With [getAllTopics] this is the whole
     * subject index, which [com.arshadshah.nimaz.domain.model.TopicCatalog] counts over.
     */
    suspend fun getTopicAyahIds(): Map<Int, List<Int>>

    /**
     * Where each of [topicIds] sits, root-first and excluding the topic itself.
     *
     * For a *set* of topics at once, because the caller is a search result list: resolving one
     * breadcrumb at a time would be a query per level per row. This walks all of them upwards
     * together, one query per level of depth, so sixty results cost about five queries rather
     * than two hundred.
     *
     * [tree] is the preferred hierarchy; a topic that is not in it is placed in whichever of
     * the three it does belong to, since search spans all three and a result with no path at
     * all is the thing the path is there to prevent.
     */
    suspend fun getTopicBreadcrumbs(
        topicIds: List<Int>,
        tree: TopicTree
    ): Map<Int, List<QuranTopic>>

    suspend fun getTopicDetail(topicId: Int, tree: TopicTree): TopicDetail?
    suspend fun getTopicsForAyah(ayahId: Int): List<QuranTopic>

    /**
     * Which subjects this surah speaks about, and how many of its verses each one takes.
     *
     * The surah-scoped counterpart to [getTopicTreeRoots]: a reader who arrived from a surah is
     * asking what *this* surah is about, and the three hierarchies' roots — the same 20-odd
     * nouns for all 114 surahs — cannot answer that. Ordered by weight inside the surah.
     */
    suspend fun getTopicsForSurah(surahNumber: Int): List<SurahTopic>

    /** How many subjects [getTopicsForSurah] would return, without returning them. */
    suspend fun countTopicsForSurah(surahNumber: Int): Int

    suspend fun searchTopics(query: String, limit: Int = 60): List<QuranTopic>

    /** Whether this install's artifact actually carries the thematic layer at all. */
    suspend fun hasThematicContent(): Boolean

    // Data initialization
    suspend fun initializeQuranData()
    suspend fun isDataInitialized(): Boolean
}
