package com.arshadshah.nimaz.domain.usecase.khatam

import com.arshadshah.nimaz.domain.model.KhatamReminder
import com.arshadshah.nimaz.domain.repository.settings.KhatamReminderSettings
import com.arshadshah.nimaz.domain.usecase.notification.RescheduleNotificationsUseCase
import com.google.common.truth.Truth.assertThat
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Test

/** The khatam form's write path onto the one global khatam reminder (#700). */
class KhatamReminderUseCasesTest {

    private val enabled = MutableStateFlow(false)
    private val time = MutableStateFlow("06:00")
    private val writes = mutableListOf<String>()

    private val settings = object : KhatamReminderSettings {
        override val khatamReminderEnabled = enabled
        override suspend fun setKhatamReminderEnabled(enabled: Boolean) {
            writes += "enabled"
            this@KhatamReminderUseCasesTest.enabled.value = enabled
        }
        override val khatamReminderTime = time
        override suspend fun setKhatamReminderTime(time: String) {
            writes += "time"
            this@KhatamReminderUseCasesTest.time.value = time
        }
    }

    private val reschedule: RescheduleNotificationsUseCase = mockk(relaxed = true)
    private val useCases = KhatamReminderUseCases(settings, reschedule)

    @Test
    fun `current reads both preferences`() = runTest {
        enabled.value = true
        time.value = "21:30"

        assertThat(useCases.current()).isEqualTo(KhatamReminder(enabled = true, time = "21:30"))
    }

    @Test
    fun `a change is stored and the alarms are re-armed`() = runTest {
        useCases.set(KhatamReminder(enabled = true, time = "21:30"))

        assertThat(enabled.value).isTrue()
        assertThat(time.value).isEqualTo("21:30")
        coVerify(exactly = 1) { reschedule() }
    }

    @Test
    fun `only the preference that changed is written`() = runTest {
        useCases.set(KhatamReminder(enabled = true, time = "06:00"))

        assertThat(writes).containsExactly("enabled")
    }

    @Test
    fun `setting what is already stored writes nothing and re-arms nothing`() = runTest {
        useCases.set(KhatamReminder(enabled = false, time = "06:00"))

        assertThat(writes).isEmpty()
        coVerify(exactly = 0) { reschedule() }
    }
}
