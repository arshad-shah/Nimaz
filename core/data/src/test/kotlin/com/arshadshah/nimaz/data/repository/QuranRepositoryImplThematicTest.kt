package com.arshadshah.nimaz.data.repository

import com.arshadshah.nimaz.data.local.database.dao.QuranDao
import com.arshadshah.nimaz.data.local.database.entity.AyahThemeEntity
import com.arshadshah.nimaz.data.local.database.entity.QuranTopicAyahEntity
import com.arshadshah.nimaz.data.local.database.entity.QuranTopicEntity
import com.arshadshah.nimaz.data.local.database.entity.SurahOverviewEntity
import com.arshadshah.nimaz.data.local.database.entity.SurahOverviewSectionEntity
import com.arshadshah.nimaz.data.local.database.entity.TopicWithSurahCount
import com.arshadshah.nimaz.data.local.search.ContentSearchIndex
import com.arshadshah.nimaz.data.local.search.SearchKind
import com.arshadshah.nimaz.data.local.user.BookmarkDao
import com.arshadshah.nimaz.data.local.user.ReadingProgressDao
import com.arshadshah.nimaz.domain.model.SurahOverviewGroup
import com.arshadshah.nimaz.domain.model.TopicTree
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

/**
 * The thematic layer (schemaVersion 24) — the half of [QuranRepositoryImpl] that turns three
 * overlapping topic hierarchies into something a screen can render.
 *
 * What is pinned here is the logic that fails *quietly*, not the mapping:
 *
 *  - a breadcrumb is a loop over parent columns that are **content**, regenerated per release
 *    elsewhere. A cycle in them hangs a screen forever, and the visited-set guard is the only
 *    thing between the app and that. It is not exercised by data that ships, which is exactly
 *    why it needs a test;
 *  - `getTopicDetail` cites the whole **subtree**, not the node. Asking only for a node's own
 *    citations is what made "Doctrine" open on "0 verses";
 *  - `hasThematicContent` is memoised, and a memo that re-queries is invisible except as a
 *    slow screen.
 */
class QuranRepositoryImplThematicTest {

    private lateinit var quranDao: QuranDao
    private lateinit var bookmarkDao: BookmarkDao
    private lateinit var readingProgressDao: ReadingProgressDao
    private lateinit var searchIndex: ContentSearchIndex
    private lateinit var repository: QuranRepositoryImpl

    @Before
    fun setUp() {
        quranDao = mockk(relaxed = true)
        bookmarkDao = mockk(relaxed = true)
        readingProgressDao = mockk(relaxed = true)
        searchIndex = mockk(relaxed = true)
        coEvery { searchIndex.isAvailable() } returns false
        repository = QuranRepositoryImpl(quranDao, bookmarkDao, readingProgressDao, searchIndex)
    }

    // ── the surah overview ────────────────────────────────────────────────────

    @Test
    fun `a surah with no overview row reports none rather than an empty one`() = runTest {
        coEvery { quranDao.getSurahOverview(9) } returns null

        assertThat(repository.getSurahOverview(9)).isNull()
        // The sections query must not run for a surah that has no overview to hang them on.
        coVerify(exactly = 0) { quranDao.getSurahOverviewSections(any()) }
    }

    @Test
    fun `an overview carries its sections in the group each one declares`() = runTest {
        coEvery { quranDao.getSurahOverview(2) } returns
            SurahOverviewEntity(surahNumber = 2, summary = "The longest surah.")
        coEvery { quranDao.getSurahOverviewSections(2) } returns listOf(
            section(position = 1, heading = "Guidance", group = "name"),
            section(position = 2, heading = "Law", group = "theme"),
        )

        val overview = repository.getSurahOverview(2)!!

        assertThat(overview.summary).isEqualTo("The longest surah.")
        assertThat(overview.sections.map { it.heading }).containsExactly("Guidance", "Law").inOrder()
        assertThat(overview.sections.map { it.group })
            .containsExactly(SurahOverviewGroup.NAME, SurahOverviewGroup.THEME)
            .inOrder()
    }

    @Test
    fun `a section whose group is not a known wire value still renders`() = runTest {
        coEvery { quranDao.getSurahOverview(1) } returns
            SurahOverviewEntity(surahNumber = 1, summary = "The Opening.")
        coEvery { quranDao.getSurahOverviewSections(1) } returns
            listOf(section(position = 1, heading = "Odd", group = "a-group-from-a-newer-corpus"))

        val sections = repository.getSurahOverview(1)!!.sections

        // A corpus that adds a group must not make an older build drop the section.
        assertThat(sections).hasSize(1)
        assertThat(sections.single().group).isEqualTo(SurahOverviewGroup.OTHER)
    }

    // ── themes ────────────────────────────────────────────────────────────────

    @Test
    fun `a surah's themes come back as verse spans, not as single verses`() = runTest {
        coEvery { quranDao.getThemesForSurah(12) } returns listOf(
            AyahThemeEntity(
                surahNumber = 12, ayahFrom = 4, ayahTo = 6,
                theme = "The dream", keywords = "dream,stars", ayahCount = 3,
            )
        )

        val theme = repository.getThemesForSurah(12).single()

        assertThat(theme.ayahFrom).isEqualTo(4)
        assertThat(theme.ayahTo).isEqualTo(6)
        assertThat(theme.ayahCount).isEqualTo(3)
        assertThat(theme.theme).isEqualTo("The dream")
    }

    @Test
    fun `a verse outside every theme span reports no theme`() = runTest {
        coEvery { quranDao.getThemeForAyah(12, 99) } returns null

        assertThat(repository.getThemeForAyah(12, 99)).isNull()
    }

    @Test
    fun `a verse inside a span reports the span's theme`() = runTest {
        coEvery { quranDao.getThemeForAyah(12, 5) } returns AyahThemeEntity(
            surahNumber = 12, ayahFrom = 4, ayahTo = 6,
            theme = "The dream", keywords = "dream", ayahCount = 3,
        )

        assertThat(repository.getThemeForAyah(12, 5)!!.theme).isEqualTo("The dream")
    }

    // ── the three hierarchies ─────────────────────────────────────────────────

    @Test
    fun `a topic's comma separated related ids become a list of ints`() = runTest {
        coEvery { quranDao.getAllTopics() } returns
            listOf(topic(id = 1, relatedTopicIds = "4, 5 ,not-a-number,6"))

        val related = repository.getAllTopics().single().relatedTopicIds

        // Whitespace and a junk entry from a hand-edited corpus must not lose the real ids.
        assertThat(related).containsExactly(4, 5, 6).inOrder()
    }

    @Test
    fun `a topic with no related ids reports an empty list rather than a zero`() = runTest {
        coEvery { quranDao.getAllTopics() } returns listOf(topic(id = 1, relatedTopicIds = ""))

        assertThat(repository.getAllTopics().single().relatedTopicIds).isEmpty()
    }

    @Test
    fun `the thematic and ontology flags are read as flags, not as counts`() = runTest {
        coEvery { quranDao.getAllTopics() } returns
            listOf(topic(id = 1, isThematic = 1, isOntology = 0))

        val subject = repository.getAllTopics().single()

        assertThat(subject.isThematic).isTrue()
        assertThat(subject.isOntology).isFalse()
    }

    // ── breadcrumbs ───────────────────────────────────────────────────────────

    // ── the detail screen ─────────────────────────────────────────────────────

    @Test
    fun `a topic id that does not exist opens nothing rather than an empty screen`() = runTest {
        coEvery { quranDao.getTopic(1) } returns null

        assertThat(repository.getTopicDetail(1, TopicTree.THEMATIC)).isNull()
        coVerify(exactly = 0) { quranDao.getTopicAyahsIn(any()) }
    }

    @Test
    fun `a branch cites the verses of its whole subtree, not just its own`() = runTest {
        // "Doctrine" holds no citations itself; its children carry them all.
        coEvery { quranDao.getTopic(1) } returns topic(id = 1, name = "Doctrine", isThematic = 1)
        coEvery { quranDao.getChildTopics("thematic", 1) } returns
            listOf(topic(id = 2, name = "Tawhid", thematicParentId = 1, isThematic = 1))
        coEvery { quranDao.getChildTopics("thematic", 2) } returns
            listOf(topic(id = 3, name = "Names", thematicParentId = 2, isThematic = 1))
        coEvery { quranDao.getChildTopics("thematic", 3) } returns emptyList()
        coEvery { quranDao.getTopicAyahsIn(listOf(1, 2, 3)) } returns listOf(
            QuranTopicAyahEntity(topicId = 3, ayahId = 262, surahNumber = 2, ayahNumber = 255)
        )

        val detail = repository.getTopicDetail(1, TopicTree.THEMATIC)!!

        assertThat(detail.citations.map { it.ayahId }).containsExactly(262)
        assertThat(detail.children.map { it.name }).containsExactly("Tawhid")
    }

    @Test
    fun `a cycle among children stops the subtree walk`() = runTest {
        coEvery { quranDao.getTopic(1) } returns topic(id = 1, name = "A", isThematic = 1)
        coEvery { quranDao.getChildTopics("thematic", 1) } returns listOf(topic(id = 2, name = "B"))
        coEvery { quranDao.getChildTopics("thematic", 2) } returns listOf(topic(id = 1, name = "A"))
        coEvery { quranDao.getTopicAyahsIn(any()) } returns emptyList()

        val detail = repository.getTopicDetail(1, TopicTree.THEMATIC)!!

        assertThat(detail.children.map { it.name }).containsExactly("B")
        // The walk visits each id once, so it terminates: 2 points back at 1 and 1 is not
        // re-expanded. Without the visited set this never returns.
        coVerify { quranDao.getTopicAyahsIn(listOf(1, 2)) }
    }

    @Test
    fun `a detail's breadcrumb walks upwards and stops at a cycle`() = runTest {
        coEvery { quranDao.getTopic(3) } returns
            topic(id = 3, name = "Leaf", thematicParentId = 2, isThematic = 1)
        coEvery { quranDao.getTopic(2) } returns
            topic(id = 2, name = "Mid", thematicParentId = 3, isThematic = 1)
        coEvery { quranDao.getTopicAyahsIn(any()) } returns emptyList()

        val detail = repository.getTopicDetail(3, TopicTree.THEMATIC)!!

        assertThat(detail.breadcrumb.map { it.name }).containsExactly("Mid")
    }

    @Test
    fun `a detail's breadcrumb ends where the corpus loses the parent`() = runTest {
        coEvery { quranDao.getTopic(3) } returns
            topic(id = 3, name = "Leaf", thematicParentId = 77, isThematic = 1)
        coEvery { quranDao.getTopic(77) } returns null
        coEvery { quranDao.getTopicAyahsIn(any()) } returns emptyList()

        assertThat(repository.getTopicDetail(3, TopicTree.THEMATIC)!!.breadcrumb).isEmpty()
    }

    @Test
    fun `related topics are fetched only when the topic declares some`() = runTest {
        coEvery { quranDao.getTopic(1) } returns topic(id = 1, relatedTopicIds = "")
        coEvery { quranDao.getTopicAyahsIn(any()) } returns emptyList()

        val detail = repository.getTopicDetail(1, TopicTree.THEMATIC)!!

        assertThat(detail.related).isEmpty()
        coVerify(exactly = 0) { quranDao.getTopics(any()) }
    }

    @Test
    fun `a topic that declares related ids resolves them to topics`() = runTest {
        coEvery { quranDao.getTopic(1) } returns topic(id = 1, relatedTopicIds = "4,5")
        coEvery { quranDao.getTopics(listOf(4, 5)) } returns
            listOf(topic(id = 4, name = "Sabr"), topic(id = 5, name = "Shukr"))
        coEvery { quranDao.getTopicAyahsIn(any()) } returns emptyList()

        val detail = repository.getTopicDetail(1, TopicTree.THEMATIC)!!

        assertThat(detail.related.map { it.name }).containsExactly("Sabr", "Shukr")
        assertThat(detail.tree).isEqualTo(TopicTree.THEMATIC)
    }

    // ── a surah's subjects ────────────────────────────────────────────────────

    @Test
    fun `a surah's subjects carry the count of verses in this surah, not across the Quran`() =
        runTest {
            coEvery { quranDao.getTopicsForSurah(112) } returns listOf(
                TopicWithSurahCount(topic = topic(id = 1, name = "Allah", ayahCount = 153), versesHere = 2)
            )

            val subject = repository.getTopicsForSurah(112).single()

            // Ordering a surah's subjects by the Quran-wide count is what this projection exists
            // to prevent; the domain model must expose the local count.
            assertThat(subject.versesInSurah).isEqualTo(2)
            assertThat(subject.topic.ayahCount).isEqualTo(153)
        }

    @Test
    fun `a verse's subjects come back as topics`() = runTest {
        coEvery { quranDao.getTopicsForAyah(262) } returns listOf(topic(id = 1, name = "Tawhid"))

        assertThat(repository.getTopicsForAyah(262).map { it.name }).containsExactly("Tawhid")
    }

    @Test
    fun `a surah's subject count is asked of the database, not derived from a list`() = runTest {
        coEvery { quranDao.countTopicsForSurah(2) } returns 431

        assertThat(repository.countTopicsForSurah(2)).isEqualTo(431)
        coVerify(exactly = 0) { quranDao.getTopicsForSurah(any()) }
    }

    // ── topic search ──────────────────────────────────────────────────────────

    // ── the thematic-content probe ────────────────────────────────────────────

    @Test
    fun `an install whose artifact carries the thematic layer is asked once`() = runTest {
        coEvery { quranDao.countThemes() } returns 1200
        coEvery { quranDao.countTopics() } returns 2512

        assertThat(repository.hasThematicContent()).isTrue()
        assertThat(repository.hasThematicContent()).isTrue()

        // The content database is replaced wholesale by a release, never written to at runtime,
        // so two COUNT(*)s per screen would be two queries to learn a constant.
        coVerify(exactly = 1) { quranDao.countThemes() }
    }

    @Test
    fun `topics without themes does not count as thematic content`() = runTest {
        coEvery { quranDao.countThemes() } returns 0
        coEvery { quranDao.countTopics() } returns 2512

        assertThat(repository.hasThematicContent()).isFalse()
        // Short-circuits: no point counting topics when there are no themes.
        coVerify(exactly = 0) { quranDao.countTopics() }
    }

    @Test
    fun `themes without topics does not count as thematic content`() = runTest {
        coEvery { quranDao.countThemes() } returns 1200
        coEvery { quranDao.countTopics() } returns 0

        assertThat(repository.hasThematicContent()).isFalse()
    }

    // ── fixtures ──────────────────────────────────────────────────────────────

    private fun section(position: Int, heading: String, group: String) =
        SurahOverviewSectionEntity(
            surahNumber = 2,
            position = position,
            heading = heading,
            group = group,
            body = "body",
        )

    private fun topic(
        id: Int,
        name: String = "Topic $id",
        parentId: Int? = null,
        thematicParentId: Int? = null,
        ontologyParentId: Int? = null,
        isThematic: Int = 1,
        isOntology: Int = 0,
        ayahCount: Int = 0,
        relatedTopicIds: String = "",
    ) = QuranTopicEntity(
        topicId = id,
        name = name,
        arabicName = "",
        parentId = parentId,
        thematicParentId = thematicParentId,
        ontologyParentId = ontologyParentId,
        description = "",
        wikiLink = "",
        isThematic = isThematic,
        isOntology = isOntology,
        ayahCount = ayahCount,
        relatedTopicIds = relatedTopicIds,
    )
}
