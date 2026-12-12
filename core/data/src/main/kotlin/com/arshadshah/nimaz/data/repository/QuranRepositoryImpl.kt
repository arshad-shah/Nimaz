package com.arshadshah.nimaz.data.repository

import com.arshadshah.nimaz.core.common.mapItems
import com.arshadshah.nimaz.data.local.database.dao.PageAyahRangeRow
import com.arshadshah.nimaz.data.local.user.BookmarkDao
import com.arshadshah.nimaz.data.local.user.BookmarkEntity
import com.arshadshah.nimaz.data.local.user.BookmarkKind
import com.arshadshah.nimaz.data.local.user.ReadingProgressDao
import com.arshadshah.nimaz.data.local.database.dao.QuranDao
import com.arshadshah.nimaz.data.local.database.dao.AyahWithText
import com.arshadshah.nimaz.data.local.database.entity.AyahEntity
import com.arshadshah.nimaz.data.local.database.entity.AyahThemeEntity
import com.arshadshah.nimaz.data.local.database.entity.QuranBookmarkEntity
import com.arshadshah.nimaz.data.local.database.entity.QuranFavoriteEntity
import com.arshadshah.nimaz.data.local.database.entity.QuranTopicEntity
import com.arshadshah.nimaz.data.local.database.entity.ReadingProgressEntity
import com.arshadshah.nimaz.data.local.database.entity.SurahEntity
import com.arshadshah.nimaz.data.local.search.ContentSearchIndex
import com.arshadshah.nimaz.data.local.search.SearchKind
import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.domain.model.AyahTheme
import com.arshadshah.nimaz.domain.model.JuzRange
import com.arshadshah.nimaz.domain.model.MushafPageLayout
import com.arshadshah.nimaz.domain.model.MushafScript
import com.arshadshah.nimaz.domain.model.PageAyahRange
import com.arshadshah.nimaz.domain.model.QuranBookmark
import com.arshadshah.nimaz.domain.model.QuranFavorite
import com.arshadshah.nimaz.domain.model.QuranSearchResult
import com.arshadshah.nimaz.domain.model.QuranTopic
import com.arshadshah.nimaz.domain.model.QuranTranslation
import com.arshadshah.nimaz.domain.model.ReadingProgress
import com.arshadshah.nimaz.domain.model.RevelationType
import com.arshadshah.nimaz.domain.model.SajdaType
import com.arshadshah.nimaz.domain.model.SearchType
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.domain.model.SurahInfo
import com.arshadshah.nimaz.domain.model.SurahOverview
import com.arshadshah.nimaz.domain.model.SurahOverviewGroup
import com.arshadshah.nimaz.domain.model.SurahOverviewSection
import com.arshadshah.nimaz.domain.model.SurahTopic
import com.arshadshah.nimaz.domain.model.SurahWithAyahs
import com.arshadshah.nimaz.domain.model.TopicCitation
import com.arshadshah.nimaz.domain.model.TopicDetail
import com.arshadshah.nimaz.domain.model.TopicTree
import com.arshadshah.nimaz.domain.model.Translator
import com.arshadshah.nimaz.domain.repository.QuranRepository
import com.arshadshah.nimaz.domain.search.SearchMatch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class QuranRepositoryImpl @Inject constructor(
    private val quranDao: QuranDao,
    private val bookmarkDao: BookmarkDao,
    private val readingProgressDao: ReadingProgressDao,
    private val searchIndex: ContentSearchIndex
) : QuranRepository {

    /**
     * Normalises a translator id against the catalogue. Every read path that takes a
     * `translatorId` goes through here, so an id that is unknown — a stale preference, say —
     * resolves to [QuranTranslation.DEFAULT] rather than querying for rows that cannot exist.
     * Returns null for a null id so "no translation" stays a cheap no-op.
     *
     * All 15 translations arrive in the content artifact, so there is nothing to seed: this
     * used to double as the lazy seeding hook until `QuranTranslationSeeder` was retired at
     * versionCode 385 (`docs/retirement.yaml`).
     */
    private fun translationId(translatorId: String?): String? {
        if (translatorId == null) return null
        return QuranTranslation.fromId(translatorId).id
    }

    /**
     * Whether this install's artifact carries the thematic layer, resolved once.
     *
     * It cannot change while the process lives: the content database is replaced wholesale by
     * a release, never written to at runtime. Two `COUNT(*)`s on every screen that wants to
     * know would be two queries to learn a constant.
     */
    @Volatile
    private var thematicContent: Boolean? = null

    override fun getAllSurahs(): Flow<List<Surah>> {
        return quranDao.getAllSurahs().mapItems { it.toDomain() }
    }

    override suspend fun getSurahByNumber(surahNumber: Int): Surah? {
        return quranDao.getSurahByNumber(surahNumber)?.toDomain()
    }

    override fun getSurahsByRevelationType(type: RevelationType): Flow<List<Surah>> {
        val typeString = when (type) {
            RevelationType.MECCAN -> "meccan"
            RevelationType.MEDINAN -> "medinan"
        }
        return quranDao.getSurahsByRevelationType(typeString).mapItems { it.toDomain() }
    }

    override fun searchSurahs(query: String, match: SearchMatch): Flow<List<Surah>> {
        // The index carries the Arabic name too, which the `LIKE` below never could reach:
        // سورة الفاتحة is stored with its marks and nobody types them.
        return flow {
            if (searchIndex.isAvailable()) {
                val numbers = searchIndex.refs(query, SearchKind.SURAH, match = match)
                    .mapNotNull(String::toIntOrNull)
                    .distinct()
                // The index ranks; `getSurahsByNumbers` sorts by number. Put the rank back.
                emit(quranDao.getSurahsByNumbers(numbers).map { it.toDomain() }.inOrderOf(numbers) { it.number })
            } else if (match == SearchMatch.ALL_WORDS) {
                // The scan can only ask for a contiguous substring, which is the phrase pass's
                // question; answering it again here would only double-count the phrase hits.
                emit(emptyList())
            } else {
                emitAll(quranDao.searchSurahs(query).mapItems { it.toDomain() })
            }
        }
    }

    override fun getAyahsBySurah(surahNumber: Int): Flow<List<Ayah>> {
        // Get surah by number first to get the id
        return quranDao.getAllSurahs().map { surahs ->
            val surah = surahs.find { it.number == surahNumber }
            surah?.id
        }.combine(quranDao.getAllSurahs()) { surahId, _ ->
            surahId
        }.map { surahId ->
            if (surahId != null) {
                quranDao.getAyahsWithTextBySurah(surahId).first().map { it.toDomain() }
            } else {
                emptyList()
            }
        }
    }

    override suspend fun getAyahsByIds(ayahIds: List<Int>): List<Ayah> {
        if (ayahIds.isEmpty()) return emptyList()
        return quranDao.getAyahsWithTextByIds(ayahIds).map { it.toDomain() }
    }

    override suspend fun getAyahById(ayahId: Int): Ayah? {
        return quranDao.getAyahWithTextById(ayahId)?.toDomain()
    }

    override fun getAyahsByJuz(juzNumber: Int, translatorId: String?): Flow<List<Ayah>> {
        return quranDao.getAyahsWithTextByJuz(juzNumber).map { entities ->
            // Fetch translations if translatorId is provided
            val translation = translationId(translatorId)
            val translationMap = if (translation != null && entities.isNotEmpty()) {
                val ayahIds = entities.map { it.ayah.id }
                quranDao.getTranslationsForAyahs(ayahIds, translation)
                    .first()
                    .associate { it.ayahId to it.text }
            } else {
                emptyMap()
            }
            entities.map { entity -> entity.toDomain(translationMap[entity.ayah.id]) }
        }.withLiveBookmarks { ayahs, bookmarked -> ayahs.markBookmarked(bookmarked) }
    }

    override fun getAyahsByPage(
        pageNumber: Int,
        translatorId: String?,
        script: MushafScript
    ): Flow<List<Ayah>> {
        val entityFlow = if (!script.isLineAccurate) {
            quranDao.getAyahsWithTextByPage(pageNumber)
        } else {
            // A line-accurate edition does not paginate by `ayahs.page`, so resolve the
            // page's span through its own layout table and fetch that id range (#325).
            // Emits an empty page rather than the unrelated Madani page when the span is
            // unknown.
            flow {
                val range = layoutRanges(script).firstOrNull { it.page == pageNumber }
                if (range == null) {
                    emit(emptyList())
                } else {
                    emitAll(quranDao.getAyahsWithTextByRange(range.minAyahId, range.maxAyahId))
                }
            }
        }
        return entityFlow.map { entities ->
            // Fetch translations if translatorId is provided
            val translation = translationId(translatorId)
            val translationMap = if (translation != null && entities.isNotEmpty()) {
                val ayahIds = entities.map { it.ayah.id }
                quranDao.getTranslationsForAyahs(ayahIds, translation)
                    .first()
                    .associate { it.ayahId to it.text }
            } else {
                emptyMap()
            }
            entities.map { entity -> entity.toDomain(translationMap[entity.ayah.id]) }
        }.withLiveBookmarks { ayahs, bookmarked -> ayahs.markBookmarked(bookmarked) }
    }

    /**
     * Overlay the live bookmark flags on a verse flow.
     *
     * The verses come from the content database and the bookmarks from the user's, so a flow
     * that read the bookmarked ids once was never told about a later bookmark. The Mushaf pages
     * render from those flows, and their popup then offered to bookmark a verse that already
     * was — and the toggle, which works from the database's truth, deleted it (#703). Combining
     * here keeps the expensive part (rows, translations) to the content flow's own emissions;
     * a bookmark write only re-runs the flag pass.
     */
    private fun <T> Flow<T>.withLiveBookmarks(mark: (T, Set<Int>) -> T): Flow<T> =
        combine(
            bookmarkDao.observeBookmarkedIds(BookmarkKind.AYAH)
                .map { it.toSet() }
                .distinctUntilChanged()
        ) { content, bookmarked -> mark(content, bookmarked) }

    private fun List<Ayah>.markBookmarked(bookmarked: Set<Int>): List<Ayah> =
        map { it.copy(isBookmarked = it.id in bookmarked) }

    override fun getSajdaAyahs(): Flow<List<Ayah>> {
        return quranDao.getSajdaAyahsWithText().mapItems { it.toDomain() }
    }

    override suspend fun getJuzRanges(): List<JuzRange> =
        quranDao.getJuzs().first().map { JuzRange(it.number, it.startAyahId, it.endAyahId) }

    override suspend fun getPageAyahRanges(script: MushafScript): List<PageAyahRange> =
        if (script.isLineAccurate) {
            layoutRanges(script)
        } else {
            quranDao.getPageAyahRanges().map { it.toDomain() }
        }

    /**
     * A line-accurate edition's page→ayah mapping, memoised per edition — each is several
     * hundred immutable rows that both the Page tab and every page fetch consult.
     */
    private suspend fun layoutRanges(script: MushafScript): List<PageAyahRange> {
        cachedLayoutRanges[script]?.let { return it }
        return layoutRangesMutex.withLock {
            cachedLayoutRanges[script]?.let { return@withLock it }
            quranDao.getLayoutPageAyahRanges(script.name)
                .map { it.toDomain() }
                .also { cachedLayoutRanges[script] = it }
        }
    }

    private val cachedLayoutRanges = ConcurrentHashMap<MushafScript, List<PageAyahRange>>()
    private val layoutRangesMutex = Mutex()

    override suspend fun getMushafPageLayout(page: Int, script: MushafScript): MushafPageLayout {
        val textSource = script.textSource ?: return MushafPageLayout(page, emptyList())
        return MushafLayoutMapper.toPageLayout(
            page,
            quranDao.getMushafLayoutByPage(script.name, textSource, page)
        )
    }

    override fun getSurahWithAyahs(surahNumber: Int, translatorId: String?): Flow<SurahWithAyahs?> {
        val surahFlow = quranDao.getAllSurahs().map { surahs ->
            surahs.find { it.number == surahNumber }?.toDomain()
        }

        return surahFlow.map { surah ->
            if (surah != null) {
                val surahEntity = quranDao.getSurahByNumber(surahNumber)
                val ayahEntities = surahEntity?.let {
                    quranDao.getAyahsWithTextBySurah(it.id).first()
                } ?: emptyList()

                // Fetch translations if translatorId is provided
                val translation = translationId(translatorId)
                val translationMap = if (translation != null && ayahEntities.isNotEmpty()) {
                    val ayahIds = ayahEntities.map { it.ayah.id }
                    quranDao.getTranslationsForAyahs(ayahIds, translation)
                        .first()
                        .associate { it.ayahId to it.text }
                } else {
                    emptyMap()
                }

                val ayahs = ayahEntities.map { ayah -> ayah.toDomain(translationMap[ayah.ayah.id]) }

                SurahWithAyahs(surah = surah, ayahs = ayahs)
            } else {
                null
            }
        }.withLiveBookmarks { surah, bookmarked ->
            surah?.copy(ayahs = surah.ayahs.markBookmarked(bookmarked))
        }
    }

    /**
     * Driven by the [QuranTranslation] catalogue rather than by which translations happen to
     * be in the DB: translations are seeded lazily, so a DISTINCT over `translations` would
     * only ever list the ones already opened — and it had no display name or language to
     * report either.
     */
    override suspend fun getAvailableTranslators(): List<Translator> =
        QuranTranslation.entries.map { translation ->
            Translator(
                id = translation.id,
                name = translation.translator,
                languageCode = translation.language.code
            )
        }

    override fun getTranslationsForAyahs(
        ayahIds: List<Int>,
        translatorId: String
    ): Flow<Map<Int, String>> = flow {
        val translation = translationId(translatorId) ?: return@flow
        emitAll(
            quranDao.getTranslationsForAyahs(ayahIds, translation).map { translations ->
                translations.associate { it.ayahId to it.text }
            }
        )
    }

    override fun searchQuran(
        query: String,
        translatorId: String?,
        match: SearchMatch,
    ): Flow<List<QuranSearchResult>> {
        return flow {
            // Get all surahs for name lookup
            val surahs = quranDao.getAllSurahs().first()
            val surahMap = surahs.associate { it.id to it.nameEnglish }

            if (searchIndex.isAvailable()) {
                emit(searchQuranByIndex(query, translatorId, surahMap, match))
                return@flow
            }
            // See searchSurahs: the scan has no every-word question to answer.
            if (match == SearchMatch.ALL_WORDS) {
                emit(emptyList())
                return@flow
            }

            // Search Arabic text
            val arabicResults = quranDao.searchAyahsWithText(query).first().map { ayah ->
                QuranSearchResult(
                    ayah = ayah.toDomain(),
                    surahName = surahMap[ayah.ayah.surahId] ?: "Surah ${ayah.ayah.surahId}",
                    matchedText = ayah.textUthmani.orEmpty(),
                    searchType = SearchType.ARABIC
                )
            }

            // If translatorId provided, also search translations
            val translatorKey = translationId(translatorId)
            val translationResults = if (translatorKey != null) {
                quranDao.searchTranslations(query, translatorKey).first().mapNotNull { translation ->
                    quranDao.getAyahWithTextById(translation.ayahId)?.let { ayah ->
                        QuranSearchResult(
                            ayah = ayah.toDomain(),
                            surahName = surahMap[ayah.ayah.surahId] ?: "Surah ${ayah.ayah.surahId}",
                            matchedText = translation.text,
                            searchType = SearchType.TRANSLATION
                        )
                    }
                }
            } else emptyList()

            emit((arabicResults + translationResults).distinctBy { it.ayah.id })
        }
    }

    /**
     * The same search, through the index the artifact ships (#330).
     *
     * The `LIKE` path above it is not dead code and not a fallback in the apologetic
     * sense: `createFromAsset` copies the artifact once, on first install, so a phone
     * that installed before the index shipped does not have one and never will without
     * a reinstall. For those installs this is the search they already had. For everyone
     * else, Arabic works for the first time — and both paths return the same shape, so
     * nothing above the repository knows which one ran.
     */
    private suspend fun searchQuranByIndex(
        query: String,
        translatorId: String?,
        surahMap: Map<Int, String>,
        match: SearchMatch,
    ): List<QuranSearchResult> {
        // Two scripts (Uthmani and simple) index the same ayah, so an id can come back twice.
        val arabicIds = searchIndex.refs(query, SearchKind.QURAN, match = match)
            .mapNotNull(String::toIntOrNull)
            .distinct()
        // Every lookup below sorts by id; `inOrderOf` puts the index's ranking back.
        val arabicResults = quranDao.getAyahsWithTextByIds(arabicIds).inOrderOf(arabicIds) { it.ayah.id }.map { ayah ->
            QuranSearchResult(
                ayah = ayah.toDomain(),
                surahName = surahMap[ayah.ayah.surahId] ?: "Surah ${ayah.ayah.surahId}",
                matchedText = ayah.textUthmani.orEmpty(),
                searchType = SearchType.ARABIC
            )
        }

        val translatorKey = translationId(translatorId)
        val translationResults = if (translatorKey == null) emptyList() else {
            // Narrowed by `source`, so a hit in the Bengali translation cannot surface
            // for a reader who has Sahih International selected. All fifteen are indexed.
            val ids = searchIndex
                .refs(query, SearchKind.TRANSLATION, source = translatorKey, match = match)
                .mapNotNull(String::toIntOrNull)
            val ayahs = quranDao.getAyahsWithTextByIds(ids).associateBy { it.ayah.id }
            quranDao.getTranslationsByAyahIds(ids, translatorKey).inOrderOf(ids) { it.ayahId }.mapNotNull { translation ->
                ayahs[translation.ayahId]?.let { ayah ->
                    QuranSearchResult(
                        ayah = ayah.toDomain(),
                        surahName = surahMap[ayah.ayah.surahId] ?: "Surah ${ayah.ayah.surahId}",
                        matchedText = translation.text,
                        searchType = SearchType.TRANSLATION
                    )
                }
            }
        }

        return (arabicResults + translationResults).distinctBy { it.ayah.id }
    }

    // Bookmarks, favourites and the reading position are the user's, and come from the user's
    // database. A verse can be bookmarked *and* favourited: that was two tables and is now two
    // flags on one row, which is why toggling one must not disturb the other.

    override fun getAllBookmarks(): Flow<List<QuranBookmark>> {
        return bookmarkDao.bookmarks(BookmarkKind.AYAH).mapItems { it.toQuranBookmark() }
    }

    override fun isAyahBookmarked(ayahId: Int): Flow<Boolean> {
        return bookmarkDao.observeIsBookmarked(BookmarkKind.AYAH, ayahId)
    }

    override suspend fun toggleBookmark(ayahId: Int, surahNumber: Int, ayahNumber: Int) {
        val existing = bookmarkDao.find(BookmarkKind.AYAH, ayahId)
        val now = System.currentTimeMillis()
        when {
            existing == null -> bookmarkDao.upsert(
                mark(ayahId, surahNumber, ayahNumber, bookmarked = true, favourite = false, now = now)
            )
            // Clearing the flag rather than the row, so a favourite on the same verse survives.
            existing.bookmarked && existing.favourite ->
                bookmarkDao.clearBookmark(BookmarkKind.AYAH, ayahId, now)
            existing.bookmarked -> bookmarkDao.delete(BookmarkKind.AYAH, ayahId)
            else -> bookmarkDao.upsert(existing.copy(bookmarked = true, updatedAt = now))
        }
    }

    override suspend fun addBookmark(
        ayahId: Int,
        surahNumber: Int,
        ayahNumber: Int,
        note: String?,
        color: String?
    ) {
        val existing = bookmarkDao.find(BookmarkKind.AYAH, ayahId)
        val now = System.currentTimeMillis()
        bookmarkDao.upsert(
            mark(
                ayahId, surahNumber, ayahNumber,
                bookmarked = true,
                favourite = existing?.favourite ?: false,
                note = note,
                colour = color,
                createdAt = existing?.createdAt ?: now,
                now = now,
            )
        )
    }

    override suspend fun updateBookmark(bookmark: QuranBookmark) {
        val existing = bookmarkDao.find(BookmarkKind.AYAH, bookmark.ayahId)
        bookmarkDao.upsert(
            mark(
                bookmark.ayahId, bookmark.surahNumber, bookmark.ayahNumber,
                bookmarked = true,
                favourite = existing?.favourite ?: false,
                note = bookmark.note,
                colour = bookmark.color,
                createdAt = bookmark.createdAt,
                now = System.currentTimeMillis(),
            )
        )
    }

    override suspend fun deleteBookmark(ayahId: Int) {
        val existing = bookmarkDao.find(BookmarkKind.AYAH, ayahId) ?: return
        if (existing.favourite) {
            bookmarkDao.clearBookmark(BookmarkKind.AYAH, ayahId, System.currentTimeMillis())
        } else {
            bookmarkDao.delete(BookmarkKind.AYAH, ayahId)
        }
    }

    override fun getAllFavorites(): Flow<List<QuranFavorite>> {
        return bookmarkDao.favourites(BookmarkKind.AYAH).mapItems { it.toQuranFavorite() }
    }

    override fun getFavoriteAyahIds(): Flow<List<Int>> {
        return bookmarkDao.favourites(BookmarkKind.AYAH).map { rows -> rows.map { it.targetId } }
    }

    override suspend fun toggleFavorite(ayahId: Int, surahNumber: Int, ayahNumber: Int) {
        val existing = bookmarkDao.find(BookmarkKind.AYAH, ayahId)
        val now = System.currentTimeMillis()
        when {
            existing == null -> bookmarkDao.upsert(
                mark(ayahId, surahNumber, ayahNumber, bookmarked = false, favourite = true, now = now)
            )
            existing.favourite && existing.bookmarked ->
                bookmarkDao.clearFavourite(BookmarkKind.AYAH, ayahId, now)
            existing.favourite -> bookmarkDao.delete(BookmarkKind.AYAH, ayahId)
            else -> bookmarkDao.upsert(existing.copy(favourite = true, updatedAt = now))
        }
    }

    override fun getReadingProgress(): Flow<ReadingProgress?> {
        return readingProgressDao.observe().map { entity -> entity?.toDomain() }
    }

    override suspend fun updateReadingPosition(surah: Int, ayah: Int, page: Int, juz: Int) {
        val existing = readingProgressDao.get()
        readingProgressDao.upsert(
            ReadingProgressEntity(
                id = 1,
                lastReadSurah = surah,
                lastReadAyah = ayah,
                lastReadPage = page,
                lastReadJuz = juz,
                totalAyahsRead = existing?.totalAyahsRead ?: 0,
                currentKhatmaCount = existing?.currentKhatmaCount ?: 0,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    override suspend fun incrementAyahsRead(count: Int) {
        val existing = readingProgressDao.get() ?: ReadingProgressEntity(
            id = 1,
            lastReadSurah = 1,
            lastReadAyah = 1,
            lastReadPage = 1,
            lastReadJuz = 1,
            totalAyahsRead = 0,
            currentKhatmaCount = 0,
        )
        readingProgressDao.upsert(
            existing.copy(
                totalAyahsRead = existing.totalAyahsRead + count,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    override suspend fun getSurahInfo(surahNumber: Int): SurahInfo? {
        return quranDao.getSurahInfo(surahNumber)?.let { entity ->
            SurahInfo(
                description = entity.description,
                themes = entity.themes.split(",").map { it.trim() }
            )
        }
    }

    override fun getSurahRukuCounts(): Flow<Map<Int, Int>> =
        quranDao.getAllSurahStructure().map { rows ->
            rows.associate { it.surahId to it.rukuCount }
        }

    // ---- The thematic layer (schemaVersion 24) ----

    override suspend fun getSurahOverview(surahNumber: Int): SurahOverview? {
        val overview = quranDao.getSurahOverview(surahNumber) ?: return null
        return SurahOverview(
            surahNumber = overview.surahNumber,
            summary = overview.summary,
            sections = quranDao.getSurahOverviewSections(surahNumber).map { section ->
                SurahOverviewSection(
                    position = section.position,
                    heading = section.heading,
                    group = SurahOverviewGroup.fromWire(section.group),
                    body = section.body,
                )
            },
        )
    }

    override suspend fun getThemesForSurah(surahNumber: Int): List<AyahTheme> =
        quranDao.getThemesForSurah(surahNumber).map { it.toDomain() }

    override suspend fun getThemeForAyah(surahNumber: Int, ayahNumber: Int): AyahTheme? =
        quranDao.getThemeForAyah(surahNumber, ayahNumber)?.toDomain()

    override suspend fun getTopicTreeRoots(tree: TopicTree): List<QuranTopic> =
        quranDao.getRootTopics(tree.wire).map { it.toDomain() }

    override suspend fun getTopicChildren(topicId: Int, tree: TopicTree): List<QuranTopic> =
        quranDao.getChildTopics(tree.wire, topicId).map { it.toDomain() }

    override suspend fun getBranchTopicIds(tree: TopicTree): Set<Int> =
        quranDao.getBranchTopicIds(tree.wire).toSet()

    override suspend fun getAllTopics(): List<QuranTopic> =
        quranDao.getAllTopics().map { it.toDomain() }

    override suspend fun getTopicAyahIds(): Map<Int, List<Int>> =
        quranDao.getAllTopicAyahPairs().groupBy({ it.topicId }, { it.ayahId })

    override suspend fun getTopicBreadcrumbs(
        topicIds: List<Int>,
        tree: TopicTree
    ): Map<Int, List<QuranTopic>> {
        if (topicIds.isEmpty()) return emptyMap()

        val known = quranDao.getTopics(topicIds).associate { it.topicId to it.toDomain() }
        // Whichever hierarchy actually places this topic. Search spans all three, so a result
        // from the ontology must not come back pathless because the thematic tab was selected.
        fun treeFor(topic: QuranTopic): TopicTree =
            listOf(tree, TopicTree.THEMATIC, TopicTree.ONTOLOGY, TopicTree.INDEX)
                .firstOrNull { topic.belongsTo(it) && topic.parentIn(it) != null }
                ?: tree

        val trails = topicIds.mapNotNull { id -> known[id]?.let { id to ArrayDeque<QuranTopic>() } }
            .toMap()
        // Each topic climbs one level per pass and the whole frontier is fetched together, so
        // the cost is the depth of the deepest result, not the number of results. `seen` per
        // trail keeps a cycle in the corpus's parents from looping forever, the same guard
        // getTopicDetail uses.
        var frontier = topicIds.mapNotNull { id -> known[id]?.let { id to it } }
        val seen = frontier.associate { (id, _) -> id to mutableSetOf(id) }
        repeat(MAX_BREADCRUMB_DEPTH) {
            val wanted = frontier.mapNotNull { (_, topic) -> topic.parentIn(treeFor(topic)) }
                .distinct()
            if (wanted.isEmpty()) return@repeat
            val parents = quranDao.getTopics(wanted).associate { it.topicId to it.toDomain() }
            frontier = frontier.mapNotNull { (rootId, topic) ->
                val parentId = topic.parentIn(treeFor(topic)) ?: return@mapNotNull null
                if (seen.getValue(rootId).add(parentId).not()) return@mapNotNull null
                val parent = parents[parentId] ?: return@mapNotNull null
                trails.getValue(rootId).addFirst(parent)
                rootId to parent
            }
        }
        return trails.mapValues { (_, trail) -> trail.toList() }
    }

    /**
     * A topic, its place in [tree], and everything reachable from it in one call.
     *
     * The breadcrumb is walked upwards with a visited set. The corpus's parents are validated
     * acyclic at import, so the guard is not for the data that ships — it is for the next
     * corpus, and the cost of being wrong is a screen that hangs.
     */
    /**
     * [topicId] and every descendant of it in [tree].
     *
     * Breadth-first over the parent columns with a visited set: those columns are content,
     * regenerated per release elsewhere, and a cycle in them must mislabel a screen rather than
     * hang one.
     */
    private suspend fun subtreeIds(topicId: Int, tree: TopicTree): List<Int> {
        val ids = mutableListOf(topicId)
        val seen = mutableSetOf(topicId)
        var frontier = listOf(topicId)
        while (frontier.isNotEmpty()) {
            val next = frontier.flatMap { parent ->
                quranDao.getChildTopics(tree.wire, parent).map { it.topicId }
            }.filter { seen.add(it) }
            ids += next
            frontier = next
        }
        return ids
    }

    override suspend fun getTopicDetail(topicId: Int, tree: TopicTree): TopicDetail? {
        val topic = quranDao.getTopic(topicId)?.toDomain() ?: return null

        val breadcrumb = ArrayDeque<QuranTopic>()
        val seen = mutableSetOf(topic.id)
        var parentId = topic.parentIn(tree)
        while (parentId != null && seen.add(parentId)) {
            val parent = quranDao.getTopic(parentId)?.toDomain() ?: break
            breadcrumb.addFirst(parent)
            parentId = parent.parentIn(tree)
        }

        val related = topic.relatedTopicIds
            .takeIf { it.isNotEmpty() }
            ?.let { ids -> quranDao.getTopics(ids).map { it.toDomain() } }
            .orEmpty()

        return TopicDetail(
            topic = topic,
            tree = tree,
            breadcrumb = breadcrumb.toList(),
            children = quranDao.getChildTopics(tree.wire, topicId).map { it.toDomain() },
            related = related,
            // The whole subtree's verses, not just this node's. A branch is cited through its
            // children, so asking only for its own citations is what made "Doctrine" open on
            // "0 verses" — a title with nothing under it, in a section whose whole claim is
            // 2,512 hand-indexed subjects.
            citations = quranDao.getTopicAyahsIn(subtreeIds(topicId, tree)).map {
                TopicCitation(
                    ayahId = it.ayahId,
                    surahNumber = it.surahNumber,
                    ayahNumber = it.ayahNumber,
                )
            },
        )
    }

    override suspend fun getTopicsForAyah(ayahId: Int): List<QuranTopic> =
        quranDao.getTopicsForAyah(ayahId).map { it.toDomain() }

    override suspend fun getTopicsForSurah(surahNumber: Int): List<SurahTopic> =
        quranDao.getTopicsForSurah(surahNumber).map {
            SurahTopic(topic = it.topic.toDomain(), versesInSurah = it.versesHere)
        }

    override suspend fun countTopicsForSurah(surahNumber: Int): Int =
        quranDao.countTopicsForSurah(surahNumber)

    /**
     * Topic search, through the shipped FTS index where there is one.
     *
     * The index carries each topic's Arabic name and description as well as its name, folded,
     * so "الله" and "resurrection" both reach rows the `LIKE` fallback cannot: the fallback
     * matches the English name and nothing else. Index order is relevance order, and
     * `getTopics` does not preserve it, so the ids are re-sorted back into it here.
     */
    override suspend fun searchTopics(query: String, limit: Int): List<QuranTopic> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (!searchIndex.isAvailable()) {
            return quranDao.searchTopicsByName(trimmed, limit).map { it.toDomain() }
        }
        val ids = searchIndex.refs(trimmed, SearchKind.TOPIC)
            .mapNotNull(String::toIntOrNull)
            .distinct()
            .take(limit)
        if (ids.isEmpty()) return emptyList()
        val rank = ids.withIndex().associate { (index, id) -> id to index }
        return quranDao.getTopics(ids)
            .map { it.toDomain() }
            .sortedBy { rank[it.id] ?: Int.MAX_VALUE }
    }

    override suspend fun hasThematicContent(): Boolean {
        thematicContent?.let { return it }
        val present = quranDao.countThemes() > 0 && quranDao.countTopics() > 0
        thematicContent = present
        return present
    }

    // Extension functions for mapping
    private fun AyahThemeEntity.toDomain(): AyahTheme = AyahTheme(
        surahNumber = surahNumber,
        ayahFrom = ayahFrom,
        ayahTo = ayahTo,
        theme = theme,
        ayahCount = ayahCount,
    )

    /**
     * `related_topic_ids` is a comma-separated list, which is the shape the corpus stores it
     * in for the seventeen topics that have one. A table for seventeen rows would be a table
     * nothing ever joins.
     */
    private fun QuranTopicEntity.toDomain(): QuranTopic = QuranTopic(
        id = topicId,
        name = name,
        arabicName = arabicName,
        description = description,
        wikiLink = wikiLink,
        ayahCount = ayahCount,
        parentId = parentId,
        thematicParentId = thematicParentId,
        ontologyParentId = ontologyParentId,
        isThematic = isThematic == 1,
        isOntology = isOntology == 1,
        relatedTopicIds = relatedTopicIds.split(',').mapNotNull { it.trim().toIntOrNull() },
    )

    private fun SurahEntity.toDomain(): Surah {
        return Surah(
            number = number,
            nameArabic = nameArabic,
            nameEnglish = nameEnglish,
            nameTransliteration = nameTransliteration,
            revelationType = RevelationType.fromString(revelationType),
            ayahCount = versesCount,
            orderInMushaf = orderRevealed,
            startPage = startPage
        )
    }

    /**
     * A verse row plus the text and structure resolved beside it (schemaVersion 22).
     *
     * `textArabic` is the Uthmani rendering — the one that carries the mushaf pause marks — and
     * `textSimple` is now a genuinely different string rather than the same bytes under a second
     * name. Before this, `ayahs.text_arabic` and `.text_uthmani` were byte-identical in all 6,236
     * rows, so a reader who chose the plain script got the Uthmani one and could not tell.
     *
     * `rubNumber` was hard-coded to `0` with the comment "Not available in database". It is the
     * quarter from `hizb_quarters` now.
     */
    private fun AyahWithText.toDomain(translation: String? = null): Ayah {
        return Ayah(
            id = ayah.id,
            surahNumber = ayah.surahId,
            ayahNumber = ayah.numberInSurah,
            textArabic = textUthmani.orEmpty(),
            textSimple = textSimple ?: textUthmani.orEmpty(),
            juzNumber = ayah.juz,
            hizbNumber = ayah.hizb,
            rubNumber = ayah.rubNumber ?: 0,
            pageNumber = ayah.page,
            sajdaType = SajdaType.fromString(sajdaKind),
            sajdaNumber = sajdaSequence,
            translation = translation,
            transliteration = ayah.transliteration,
            textTajweed = ayah.textTajweed,
            rukuNumber = ayah.rukuNumber,
            // A division is marked once, on one verse, as in a printed Mushaf — not on
            // every verse inside it. Which verse differs by division: the ʿayn closes a
            // rukūʿ, so it lands on the section's last verse, while the ۞ opens a hizb
            // quarter and lands on its first.
            isRukuEnd = ayah.rukuEndAyahId != null && ayah.rukuEndAyahId == ayah.id,
            isRubStart = ayah.rubStartAyahId != null && ayah.rubStartAyahId == ayah.id
        )
    }

    private fun QuranBookmarkEntity.toDomain(): QuranBookmark {
        return QuranBookmark(
            id = id,
            ayahId = ayahId,
            surahNumber = surahNumber,
            ayahNumber = ayahNumber,
            note = note,
            color = color,
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }

    private fun QuranBookmark.toEntity(): QuranBookmarkEntity {
        return QuranBookmarkEntity(
            id = id,
            ayahId = ayahId,
            surahNumber = surahNumber,
            ayahNumber = ayahNumber,
            note = note,
            color = color,
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }

    private fun QuranFavoriteEntity.toDomain(): QuranFavorite {
        return QuranFavorite(
            ayahId = ayahId,
            surahNumber = surahNumber,
            ayahNumber = ayahNumber,
            createdAt = createdAt
        )
    }

    private fun ReadingProgressEntity.toDomain(): ReadingProgress {
        return ReadingProgress(
            lastReadSurah = lastReadSurah,
            lastReadAyah = lastReadAyah,
            lastReadPage = lastReadPage,
            lastReadJuz = lastReadJuz,
            totalAyahsRead = totalAyahsRead,
            currentKhatmaCount = currentKhatmaCount,
            updatedAt = updatedAt
        )
    }

    private fun PageAyahRangeRow.toDomain(): PageAyahRange {
        return PageAyahRange(
            page = page,
            minAyahId = minAyahId,
            maxAyahId = maxAyahId,
            ayahCount = ayahCount
        )
    }

    /** One consolidated row, built for a verse. */
    private fun mark(
        ayahId: Int,
        surahNumber: Int,
        ayahNumber: Int,
        bookmarked: Boolean,
        favourite: Boolean,
        note: String? = null,
        colour: String? = null,
        createdAt: Long = System.currentTimeMillis(),
        now: Long,
    ) = BookmarkEntity(
        kind = BookmarkKind.AYAH,
        targetId = ayahId,
        bookmarked = bookmarked,
        favourite = favourite,
        note = note,
        colour = colour,
        contextId = surahNumber,
        ordinal = ayahNumber,
        createdAt = createdAt,
        updatedAt = now,
    )

    private fun BookmarkEntity.toQuranBookmark() = QuranBookmark(
        id = 0,
        ayahId = targetId,
        surahNumber = contextId ?: 0,
        ayahNumber = ordinal ?: 0,
        note = note,
        color = colour,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private fun BookmarkEntity.toQuranFavorite() = QuranFavorite(
        ayahId = targetId,
        surahNumber = contextId ?: 0,
        ayahNumber = ordinal ?: 0,
        createdAt = createdAt,
    )

    private companion object {
        /** The ontology is the deepest of the three at five levels; this is headroom on that. */
        const val MAX_BREADCRUMB_DEPTH = 8
    }
}
