package com.arshadshah.nimaz.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.data.local.database.NimazDatabase
import com.arshadshah.nimaz.data.local.user.CustomPresetDao
import com.arshadshah.nimaz.data.local.user.TasbihSessionDao
import com.arshadshah.nimaz.domain.model.DefaultTasbihPresets
import com.google.common.truth.Truth.assertWithMessage
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * `seedMissingDefaults` run against the content artifact the app actually ships (#710).
 *
 * The seeder writes into the **content** database, which `ContentArtifactInstaller` replaces on
 * every content release, so each row it adds is lost at the next one along with the presetId
 * sessions and favourites point at. It is kept only because the artifact still lacks seven of
 * `DefaultTasbihPresets.addedDefaults`; deleting it today would take those adhkar away from every
 * install. It is retired when nimaz-data ships them — `tasbih-default-seeder` in
 * `docs/retirement.yaml`.
 *
 * Two things are pinned against the artifact:
 *
 * 1. The seeder never adds a dhikr the artifact already carries under another spelling. It
 *    de-duplicates on `name`, and the code said "SubhanAllahi wa bihamdih" where the artifact says
 *    "SubhanAllahi wa bihamdihi" — so every install showed that dhikr twice.
 * 2. Exactly which defaults the seeder still adds. When this list changes because the artifact
 *    gained them, that is the signal to retire the seeder, not to edit the list.
 *
 * Skipped where `fetchNimazData` has not fetched the artifact (it needs a credential for the
 * private content repository) — the same rule as `HadithChaptersMatchShippedDbTest`.
 */
@RunWith(RobolectricTestRunner::class)
class TasbihDefaultsMatchShippedDbTest {

    private var db: NimazDatabase? = null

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

    @Before
    fun setUp() {
        val source = shippedDb()
        assumeTrue("shipped content database not fetched on this machine", source != null)
        val context = ApplicationProvider.getApplicationContext<Context>()
        // A copy: Room opens read-write, and the cached artifact is sha256-verified.
        db = Room.databaseBuilder(context, NimazDatabase::class.java, "shipped-tasbih-check")
            .createFromFile(source!!)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db?.close()
        ApplicationProvider.getApplicationContext<Context>().deleteDatabase("shipped-tasbih-check")
    }

    private fun repository(database: NimazDatabase) = TasbihRepositoryImpl(
        database.tasbihDao(),
        mockk<TasbihSessionDao>(relaxed = true),
        mockk<CustomPresetDao>(relaxed = true) {
            coEvery { find(any()) } returns null
            coEvery { maxId() } returns null
            every { observe() } returns flowOf(emptyList())
        },
    )

    /** What seeding a fresh install of the shipped artifact adds, by name. */
    private suspend fun namesSeededIntoShippedDb(): List<String> {
        val database = db!!
        val before = database.tasbihDao().getAllPresetNames().toSet()
        repository(database).seedMissingDefaults()
        return database.tasbihDao().getAllPresetNames().filterNot { it in before }
    }

    @Test
    fun `seeding never adds a dhikr the shipped artifact already carries`() = runTest {
        val shipped = db!!.tasbihDao().getAllPresetsSync()
        val shippedArabic = shipped.associate { it.arabic.trim() to it.name }
        val seeded = namesSeededIntoShippedDb()
        val duplicates = DefaultTasbihPresets.allDefaults
            .filter { it.name in seeded }
            .mapNotNull { d -> shippedArabic[d.arabicText?.trim()]?.let { "${d.name} (artifact: $it)" } }

        assertWithMessage(
            "seedMissingDefaults matches on name, so a default spelled differently from the " +
                "artifact's row is seeded a second time beside it"
        ).that(duplicates).isEmpty()
    }

    @Test
    fun `the seeder adds exactly the defaults the shipped artifact still lacks`() = runTest {
        assertWithMessage(
            "The shipped artifact's tasbih_presets changed. If it now carries these adhkar, " +
                "retire the seeder (tasbih-default-seeder in docs/retirement.yaml) instead of " +
                "editing this list."
        ).that(namesSeededIntoShippedDb()).containsExactly(
            "La ilaha illallahu wahdah",
            "Asbahna wa asbahal-mulku lillah",
            "Bismillahilladhi la yadurr",
            "Radeetu billahi Rabba",
            "Amsayna wa amsal-mulku lillah",
            "A'udhu bikalimatillahit-tammat",
            "Allahumma bika amsayna",
        )
    }
}
