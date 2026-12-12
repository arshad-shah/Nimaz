package com.arshadshah.nimaz.widget.prayertracker

import com.arshadshah.nimaz.domain.model.PrayerName
import com.arshadshah.nimaz.domain.model.PrayerRecord
import com.arshadshah.nimaz.domain.model.PrayerStatus
import com.arshadshah.nimaz.domain.repository.PrayerRepository
import com.arshadshah.nimaz.domain.time.TodayProvider
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import org.junit.After

/**
 * What the prayer-tracker widget shows.
 *
 * The widget is the app's most-glanced-at surface, and until now nothing asserted a single value
 * on it: `PrayerTrackerWorker.doWork()` returns early when no widget is placed, which is always
 * the case on a test device, so `WidgetWorkersTest` never reached this code (#474).
 *
 * Rewritten against [PrayerRepository] in PR 13 of #551. It mocked [PrayerName]-less `PrayerDao`
 * rows before, because the data source injected the DAO directly — a widget reaching past its
 * repository into `:core:database`. Two of these tests changed shape as a result, and both got
 * stronger for it; see `only the prayed status counts` and `sunrise is not one of the five`.
 */
class PrayerTrackerWidgetDataSourceTest {

    private val prayerRepository: PrayerRepository = mockk(relaxed = true)
    private val todayProvider: TodayProvider = mockk(relaxed = true)

    /** A Wednesday, so the three-letter label is unambiguous. */
    private val wednesday = LocalDate.of(2026, 8, 12)

    private fun dataSource() = PrayerTrackerWidgetDataSource(prayerRepository, todayProvider)

    private fun record(name: PrayerName, status: PrayerStatus) = PrayerRecord(
        id = 0L,
        date = 0L,
        prayerName = name,
        status = status,
        prayedAt = null,
        scheduledTime = 0L,
        isJamaah = false,
        isQadaFor = null,
        note = null,
        createdAt = 0L,
        updatedAt = 0L,
    )

    private fun given(vararg records: PrayerRecord) {
        every { todayProvider.today() } returns wednesday
        coEvery { prayerRepository.getPrayerRecordsForDate(any()) } returns flowOf(records.toList())
    }

    @Test
    fun `no records means nothing prayed`() = runTest {
        given()

        val data = dataSource().load()

        assertThat(data.prayedCount).isEqualTo(0)
        assertThat(data.totalCount).isEqualTo(5)
        assertThat(listOf(data.fajr, data.dhuhr, data.asr, data.maghrib, data.isha))
            .containsExactly(false, false, false, false, false)
    }

    @Test
    fun `each prayer maps to its own flag`() = runTest {
        given(
            record(PrayerName.FAJR, PrayerStatus.PRAYED),
            record(PrayerName.ASR, PrayerStatus.PRAYED),
            record(PrayerName.ISHA, PrayerStatus.PRAYED),
        )

        val data = dataSource().load()

        assertThat(data.fajr).isTrue()
        assertThat(data.dhuhr).isFalse()
        assertThat(data.asr).isTrue()
        assertThat(data.maghrib).isFalse()
        assertThat(data.isha).isTrue()
        assertThat(data.prayedCount).isEqualTo(3)
    }

    /**
     * A prayer is ticked exactly when its status [PrayerStatus.countsAsPrayed] — on time or late —
     * the same rule as the stats, the perfect days and the nightly summary. The widget used to
     * tick only `PRAYED`, so a Fajr logged Late read "3 of 5" here while the 23:00 summary said
     * "4 of 5 prayed" for the same day (#699).
     *
     * A **qada** prayer is still not ticked: it is a missed prayer made up later, not one prayed in
     * its time. `PrayerStatus.entries` walks every status, so one added later joins this for free.
     */
    @Test
    fun `a prayer is ticked when it counts as prayed, late included and qada not`() = runTest {
        PrayerStatus.entries.forEach { status ->
            given(record(PrayerName.FAJR, status))

            val data = dataSource().load()

            assertWithMessage("$status").that(data.fajr).isEqualTo(status.countsAsPrayed)
            assertWithMessage("$status").that(data.prayedCount).isEqualTo(if (status.countsAsPrayed) 1 else 0)
        }
        assertThat(PrayerStatus.LATE.countsAsPrayed).isTrue()
        assertThat(PrayerStatus.QADA.countsAsPrayed).isFalse()
    }

    /**
     * The count and the five flags used to be computed from ten separate string comparisons —
     * the same expression written twice per prayer — so they could disagree. They now derive
     * from one list, and this is what holds that.
     */
    @Test
    fun `the count always agrees with the flags`() = runTest {
        given(
            record(PrayerName.FAJR, PrayerStatus.PRAYED),
            record(PrayerName.DHUHR, PrayerStatus.PRAYED),
            record(PrayerName.ASR, PrayerStatus.PRAYED),
            record(PrayerName.MAGHRIB, PrayerStatus.PRAYED),
            record(PrayerName.ISHA, PrayerStatus.PRAYED),
        )

        val data = dataSource().load()

        val flagged = listOf(data.fajr, data.dhuhr, data.asr, data.maghrib, data.isha).count { it }
        assertThat(data.prayedCount).isEqualTo(flagged)
        assertThat(data.prayedCount).isEqualTo(5)
    }

    private val originalLocale: Locale = Locale.getDefault()

    @After
    fun restoreLocale() = Locale.setDefault(originalLocale)

    @Test
    fun `the date label is the day abbreviation, capitalised`() = runTest {
        Locale.setDefault(Locale.US)
        given()

        assertThat(dataSource().load().dateLabel).isEqualTo("Wed")
    }

    /**
     * D7: the label used to be `DayOfWeek.name` cut to three letters, so it read "Mon" in every
     * language. It now comes from the locale, the way the Hijri date widget's weekday already did.
     */
    @Test
    fun `the date label follows the device locale`() = runTest {
        Locale.setDefault(Locale.GERMANY)
        val monday = LocalDate.of(2026, 8, 10)
        every { todayProvider.today() } returns monday
        coEvery { prayerRepository.getPrayerRecordsForDate(any()) } returns flowOf(emptyList())

        val label = dataSource().load().dateLabel

        assertThat(label).isEqualTo(DayOfWeek.MONDAY.getDisplayName(TextStyle.SHORT, Locale.GERMANY))
        assertThat(label).isEqualTo("Mo.")
    }

    /**
     * The widget shows five, and a sixth row must not make it show six.
     *
     * The old test fed the DAO a row named `"tahajjud"` — a string no `PrayerName` parses, which
     * cannot occur now that the repository returns the enum. The real risk it was groping at is
     * live and typed: [PrayerName] has **six** entries, because `SUNRISE` is one of them. It is a
     * time rather than a prayer, `PrayerRepository` will hand one over like any other record, and
     * writing `PrayerName.entries` in the data source instead of the explicit five is all it
     * would take to make the widget read "3 of 6".
     */
    @Test
    fun `sunrise is not one of the five`() = runTest {
        given(
            record(PrayerName.FAJR, PrayerStatus.PRAYED),
            record(PrayerName.SUNRISE, PrayerStatus.PRAYED),
        )

        val data = dataSource().load()

        assertThat(data.prayedCount).isEqualTo(1)
        assertThat(data.totalCount).isEqualTo(5)
    }
}
