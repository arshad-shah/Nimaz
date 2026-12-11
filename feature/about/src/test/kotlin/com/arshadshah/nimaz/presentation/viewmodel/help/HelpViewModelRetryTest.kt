package com.arshadshah.nimaz.presentation.viewmodel.help

import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.domain.model.HelpTopic
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import com.arshadshah.nimaz.domain.usecase.HelpUseCases
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * Retry on Help home.
 *
 * Topics are collected from `appLanguage.flatMapLatest { … }`, and `appLanguage` is a preference:
 * when the language has not changed there is nothing to re-emit, so a retry that only re-collected
 * would do nothing at all and the button would look broken. That is what the retry tick is for.
 * (A topic's and a guide's retries are `HelpDocumentViewModelTest`'s.)
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HelpViewModelRetryTest {

    private val dispatcher = StandardTestDispatcher()
    private val telemetry = RecordingTelemetry()
    private lateinit var useCases: HelpUseCases
    private lateinit var prefs: SettingsRepository
    private val language = MutableStateFlow("en")

    private val topic = HelpTopic(
        id = "wudu",
        iconKey = "water",
        colorKey = "blue",
        title = "Wudu",
        subtitle = "How to perform wudu",
        order = 0,
        itemCount = 1,
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        useCases = mockk(relaxed = true)
        prefs = mockk(relaxed = true)
        every { prefs.appLanguage } returns language
        every { useCases.search(any(), any()) } returns flowOf(emptyList())
        every { useCases.getTopics(any()) } returns flowOf(listOf(topic))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a retry re-runs the topic list even though the language has not changed`() = runTest {
        var attempt = 0
        every { useCases.getTopics(any()) } answers {
            attempt++
            if (attempt == 1) flow { throw IllegalStateException("database is locked") }
            else flowOf(listOf(topic))
        }

        val vm = HelpViewModel(useCases, prefs, telemetry)
        advanceUntilIdle()
        assertThat(vm.homeState.value.error).isNotNull()

        vm.onEvent(HelpEvent.Retry)
        advanceUntilIdle()

        assertThat(vm.homeState.value.topics).containsExactly(topic)
        assertThat(vm.homeState.value.error).isNull()
        assertThat(vm.homeState.value.isLoading).isFalse()
    }
}
