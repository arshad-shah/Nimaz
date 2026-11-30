package com.arshadshah.nimaz.data.qaida

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class QaidaJourneyStoreTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var store: QaidaJourneyStore
    @Before fun clean() { store = QaidaJourneyStore(context); store.reset(); store.updateSettings(QaidaLearningSettings()) }
    @Test fun `needs practice becomes due after ten minutes and survives recreation`() {
        store.record(4, 42, false, 1000)
        val restored = QaidaJourneyStore(context)
        assertThat(restored.dueCellIds(4, 600999)).isEmpty()
        assertThat(restored.dueCellIds(4, 601000)).containsExactly(42)
        assertThat(restored.dueLessonIds(601000)).containsExactly(4)
        assertThat(restored.resumeCell(4)).isEqualTo(42)
    }
    @Test fun `confidence grows interval and another attempt resets it`() {
        store.record(4, 42, true, 0)
        assertThat(store.dueCellIds(4, 86400000)).containsExactly(42)
        store.record(4, 42, true, 86400000)
        assertThat(store.dueCellIds(4, 2 * 86400000L)).isEmpty()
        assertThat(store.dueCellIds(4, 4 * 86400000L)).containsExactly(42)
        store.record(4, 42, false, 4 * 86400000L)
        assertThat(store.dueCellIds(4, 4 * 86400000L + 600000)).containsExactly(42)
    }
    @Test fun `reset clears review and resume without touching other app preferences`() {
        store.record(4, 42, false, 0); store.reset()
        assertThat(store.resumeCell(4)).isNull()
        assertThat(store.dueLessonIds(Long.MAX_VALUE)).isEmpty()
    }
    @Test fun `daily encouragement counts unique activity and starts fresh on a new day`() {
        store.recordActivity(1, 0); store.recordActivity(1, 0); store.recordActivity(2, 0)
        assertThat(store.todayCount(0)).isEqualTo(2)
        assertThat(QaidaJourneyStore(context).todayCount(0)).isEqualTo(2)
        assertThat(store.todayCount(2 * 86400000L)).isEqualTo(0)
        store.recordActivity(3, 2 * 86400000L)
        assertThat(store.todayCount(2 * 86400000L)).isEqualTo(1)
    }

    @Test fun `learning preferences survive recreation and progress reset`() {
        store.updateSettings(QaidaLearningSettings(showTransliteration = false, slowPlayback = true))
        store.record(4, 42, false, 0)
        val restored = QaidaJourneyStore(context)
        assertThat(restored.settings.value).isEqualTo(QaidaLearningSettings(false, true))
        restored.reset()
        assertThat(restored.settings.value).isEqualTo(QaidaLearningSettings(false, true))
        assertThat(QaidaJourneyStore(context).settings.value).isEqualTo(QaidaLearningSettings(false, true))
        assertThat(restored.dueLessonIds(Long.MAX_VALUE)).isEmpty()
    }

    /**
     * The review history is JSON inside SharedPreferences, so what is on disk is whatever an
     * older build wrote or a half-finished write left. None of it may throw, and none of it may
     * make a lesson look due: an unreadable entry is skipped, an entry with no due time is not
     * due, and an entry with no lesson names none.
     */
    @Test fun `unreadable or incomplete review entries are skipped rather than thrown on`() {
        context.getSharedPreferences("qaida_journey_v2", Context.MODE_PRIVATE).edit()
            .putString("cell_1", "not json")
            .putString("cell_2", """{"lesson":4}""")
            .putString("cell_3", """{"due":0}""")
            .putString("cell_x", """{"lesson":7,"due":0}""")
            .putString("cell_5", """{"lesson":6,"due":0}""")
            .commit()
        val restored = QaidaJourneyStore(context)
        assertThat(restored.dueLessonIds(1000)).containsExactly(6, 7)
        assertThat(restored.dueCellIds(6, 1000)).containsExactly(5)
        // A key that is not `cell_<number>` names no cell, even when its lesson is due.
        assertThat(restored.dueCellIds(7, 1000)).isEmpty()
        assertThat(restored.dueCellIds(6, -1)).isEmpty()
    }

    @Test fun `a corrupt entry is overwritten by the next attempt, starting from stage zero`() {
        context.getSharedPreferences("qaida_journey_v2", Context.MODE_PRIVATE).edit()
            .putString("cell_42", "{broken").commit()
        val restored = QaidaJourneyStore(context)
        restored.record(4, 42, true, 0)
        // Stage 1 after one confident answer: due a day later, not three.
        assertThat(restored.dueCellIds(4, 86_400_000L)).containsExactly(42)
    }

    @Test fun `review intervals grow 10 minutes, 1, 3, 7 then 14 days and stop there`() {
        assertThat(QaidaReviewSchedule.delayMillis(-1)).isEqualTo(10 * 60_000L)
        assertThat(QaidaReviewSchedule.delayMillis(0)).isEqualTo(10 * 60_000L)
        assertThat(QaidaReviewSchedule.delayMillis(1)).isEqualTo(86_400_000L)
        assertThat(QaidaReviewSchedule.delayMillis(2)).isEqualTo(3 * 86_400_000L)
        assertThat(QaidaReviewSchedule.delayMillis(3)).isEqualTo(7 * 86_400_000L)
        assertThat(QaidaReviewSchedule.delayMillis(4)).isEqualTo(14 * 86_400_000L)
        assertThat(QaidaReviewSchedule.delayMillis(9)).isEqualTo(14 * 86_400_000L)
    }

    @Test fun `confidence stops growing at the two-week stage`() {
        var now = 0L
        repeat(6) { store.record(4, 42, true, now); now += 15 * 86_400_000L }
        val last = now - 15 * 86_400_000L
        assertThat(store.dueCellIds(4, last + 14 * 86_400_000L - 1)).isEmpty()
        assertThat(store.dueCellIds(4, last + 14 * 86_400_000L)).containsExactly(42)
    }

    @Test fun `a lost today list counts as no activity yet`() {
        store.recordActivity(1, 0)
        context.getSharedPreferences("qaida_journey_v2", Context.MODE_PRIVATE).edit()
            .remove("today_cells").commit()
        val restored = QaidaJourneyStore(context)
        assertThat(restored.todayCount(0)).isEqualTo(0)
        restored.recordActivity(2, 0)
        assertThat(restored.todayCount(0)).isEqualTo(1)
    }
}
