package com.arshadshah.nimaz.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.data.local.database.NimazDatabase
import com.arshadshah.nimaz.data.local.search.ContentSearchIndex
import com.arshadshah.nimaz.data.local.user.BookmarkDao
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * [HadithChapterScopeTest] against the content the app actually ships, when it is on this
 * machine: for every book, every chapter the list offers opens to exactly the hadiths the list
 * counted, all of them from that book.
 *
 * Skipped where `fetchNimazData` has not fetched the artifact (it needs a credential for the
 * private content repository) — the same rule as `QuranStructureFixtureMatchesShippedDbTest`.
 */
@RunWith(RobolectricTestRunner::class)
class HadithChaptersMatchShippedDbTest {

    /** The database `data.lock.json` pins, wherever `fetchNimazData` left it. */
    private fun shippedDb(): File? {
        val lock = File("../../data.lock.json").takeIf { it.exists() } ?: return null
        val text = lock.readText()
        val sha = Regex("\"sha256\"\\s*:\\s*\"([0-9a-f]{64})\"").find(text)?.groupValues?.get(1)
        val file = Regex("\"file\"\\s*:\\s*\"([^\"]+)\"").find(text)?.groupValues?.get(1)
        val gradleHome = System.getenv("GRADLE_USER_HOME")?.let(::File)
            ?: File(System.getProperty("user.home"), ".gradle")
        return listOfNotNull(
            if (sha != null && file != null) File(gradleHome, "caches/nimaz-data/$sha/$file") else null,
            File("../../app/build/generated/nimazData/assets/database/nimaz_prepopulated.db"),
        ).firstOrNull { it.exists() }
    }

    @Test
    fun `every chapter opens to exactly the hadiths the chapter list counted`() = runTest {
        val source = shippedDb()
        assumeTrue("shipped content database not fetched on this machine", source != null)
        val context = ApplicationProvider.getApplicationContext<Context>()
        // A copy: Room opens read-write, and the cached artifact is sha256-verified.
        val db = Room.databaseBuilder(context, NimazDatabase::class.java, "shipped-hadith-check")
            .createFromFile(source!!)
            .allowMainThreadQueries()
            .build()
        try {
            val repository = HadithRepositoryImpl(
                db.hadithDao(),
                mockk<BookmarkDao>(relaxed = true),
                mockk<ContentSearchIndex>(relaxed = true),
            )
            val books = repository.getAllBooks().first()
            assertThat(books).isNotEmpty()

            for (book in books) {
                val chapters = repository.getChaptersByBook(book.id).first()
                assertThat(chapters).isNotEmpty()
                for (chapter in chapters) {
                    val hadiths = repository.getHadithsByChapter(chapter.id).first()
                    assertWithMessage("${book.nameEnglish} ${chapter.id}")
                        .that(hadiths.size).isEqualTo(chapter.hadithCount)
                    assertWithMessage("${book.nameEnglish} ${chapter.id}")
                        .that(hadiths.map { it.bookId }.toSet()).containsExactly(book.id)
                }
            }

            // The case found on device, in the other direction: Bukhari's chapter 0 is
            // Bukhari's 311, opened at a Bukhari hadith.
            val bukhari = books.single { it.nameEnglish == "Sahih al-Bukhari" }
            val bukhariFirst = repository.getHadithsByChapter("${bukhari.id}_0").first()
            assertThat(bukhariFirst).hasSize(311)
            assertThat(bukhariFirst.first().reference).startsWith("bukhari:")

            val muslim = books.single { it.nameEnglish == "Sahih Muslim" }
            val muslimFirst = repository.getHadithsByChapter("${muslim.id}_0").first()
            assertThat(muslimFirst).hasSize(344)
            assertThat(muslimFirst.first().reference).startsWith("muslim:")
        } finally {
            db.close()
            context.deleteDatabase("shipped-hadith-check")
        }
    }
}
