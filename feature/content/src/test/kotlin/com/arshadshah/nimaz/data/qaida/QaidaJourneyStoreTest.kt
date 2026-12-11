package com.arshadshah.nimaz.data.qaida

import com.arshadshah.nimaz.domain.model.QaidaLearningSettings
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
    private val preferences get() = context.getSharedPreferences("qaida_journey_v2", Context.MODE_PRIVATE)
    private lateinit var store: QaidaJourneyStore
    @Before fun clean() { store = QaidaJourneyStore(context); store.reset(); store.updateSettings(QaidaLearningSettings()) }

    @Test fun `the resume position survives recreation`() {
        assertThat(store.resumeCell(4)).isNull()
        store.setResume(4, 42)
        assertThat(QaidaJourneyStore(context).resumeCell(4)).isEqualTo(42)
        assertThat(QaidaJourneyStore(context).resumeCell(5)).isNull()
    }

    @Test fun `reset clears resume positions`() {
        store.setResume(4, 42); store.reset()
        assertThat(store.resumeCell(4)).isNull()
    }

    @Test fun `learning preferences survive recreation and progress reset`() {
        store.updateSettings(QaidaLearningSettings(showTransliteration = false, slowPlayback = true))
        store.setResume(4, 42)
        val restored = QaidaJourneyStore(context)
        assertThat(restored.settings.value).isEqualTo(QaidaLearningSettings(false, true))
        restored.reset()
        assertThat(restored.settings.value).isEqualTo(QaidaLearningSettings(false, true))
        assertThat(QaidaJourneyStore(context).settings.value).isEqualTo(QaidaLearningSettings(false, true))
        assertThat(restored.resumeCell(4)).isNull()
    }

    /**
     * Builds before the Qaida rebuild kept a self-check review schedule here (`cell_<id>` JSON
     * and a `today_*` count). Nothing reads or writes it now, and it is left where it is rather
     * than migrated; resetting the journey is still what clears it.
     */
    @Test fun `reset also clears what older builds wrote for the review schedule`() {
        preferences.edit()
            .putString("cell_42", """{"lesson":4,"stage":1,"due":0}""")
            .putLong("today_day", 0)
            .putStringSet("today_cells", setOf("42"))
            .commit()
        QaidaJourneyStore(context).reset()
        assertThat(preferences.all.keys.filterNot { it.startsWith("setting_") }).isEmpty()
    }
}
