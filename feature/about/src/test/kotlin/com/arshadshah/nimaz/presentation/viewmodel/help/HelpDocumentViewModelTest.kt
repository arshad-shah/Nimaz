package com.arshadshah.nimaz.presentation.viewmodel.help

import androidx.lifecycle.SavedStateHandle
import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.HelpGuideDetail
import com.arshadshah.nimaz.domain.model.HelpTopic
import com.arshadshah.nimaz.domain.model.HelpTopicDetail
import com.arshadshah.nimaz.domain.repository.SettingsRepository
import com.arshadshah.nimaz.domain.usecase.HelpUseCases
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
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
 * A help topic and a help guide, each loaded by the id its route carries.
 *
 * The id is read from the destination's `SavedStateHandle` under the route's own property name
 * (`Route.HelpTopicDetail::topicId.name`). These tests spell the key out as a literal on purpose:
 * it is the key Navigation writes, so renaming the route's field shows up here rather than as a
 * crash on the device.
 * The rest is what a document screen needs from its state: loading first, then the document, an
 * error that a retry can clear, and absence told apart from failure.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HelpDocumentViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val telemetry = RecordingTelemetry()
    private val language = MutableStateFlow("en")
    private val prefs: SettingsRepository = mockk(relaxed = true) {
        every { appLanguage } returns language
    }
    private val useCases: HelpUseCases = mockk(relaxed = true)

    private val topic = HelpTopicDetail(
        topic = HelpTopic("wudu", "water", "blue", "Wudu", "How to perform wudu", 0, 1),
        questions = emptyList(),
        guides = emptyList(),
    )
    private val guide = HelpGuideDetail(
        id = "make-wudu",
        title = "Make wudu",
        estimatedMinutes = 3,
        steps = emptyList(),
    )

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun topicViewModel(id: String = "wudu") =
        HelpTopicViewModel(SavedStateHandle(mapOf("topicId" to id)), useCases, prefs, telemetry)

    private fun guideViewModel(id: String = "make-wudu") =
        HelpGuideViewModel(SavedStateHandle(mapOf("guideId" to id)), useCases, prefs, telemetry)

    @Test
    fun `a topic loads the id its route carries, in the app language`() = runTest {
        language.value = "tr"
        every { useCases.getTopicDetail("wudu", "tr") } returns flowOf(topic)

        val vm = topicViewModel()
        assertThat(vm.state.value.isLoading).isTrue()
        advanceUntilIdle()

        assertThat(vm.state.value).isEqualTo(HelpDocumentUiState(content = topic, isLoading = false))
        assertThat(telemetry.featureUsages.map { it.action }).contains("open_topic")
    }

    @Test
    fun `a guide loads the id its route carries`() = runTest {
        every { useCases.getGuide("make-wudu", "en") } returns flowOf(guide)

        val vm = guideViewModel()
        advanceUntilIdle()

        assertThat(vm.state.value.content).isEqualTo(guide)
        assertThat(telemetry.featureUsages.map { it.action }).contains("open_guide")
    }

    @Test
    fun `a changed language reloads the document in it`() = runTest {
        every { useCases.getTopicDetail("wudu", any()) } returns flowOf(topic)
        topicViewModel()
        advanceUntilIdle()

        language.value = "ar"
        advanceUntilIdle()

        verify { useCases.getTopicDetail("wudu", "ar") }
    }

    @Test
    fun `a failed load says so, and a retry re-runs it even with the language unchanged`() = runTest {
        var attempt = 0
        every { useCases.getGuide("make-wudu", any()) } answers {
            attempt++
            if (attempt == 1) flow { throw IllegalStateException("locked") } else flowOf(guide)
        }

        val vm = guideViewModel()
        advanceUntilIdle()
        assertThat(vm.state.value.error?.message).isEqualTo(R.string.help_guide_load_failed)
        assertThat(vm.state.value.isLoading).isFalse()
        assertThat(telemetry.errors.map { it.domain }).contains("help")

        vm.onEvent(HelpDocumentEvent.Retry)
        advanceUntilIdle()

        assertThat(vm.state.value).isEqualTo(HelpDocumentUiState(content = guide, isLoading = false))
    }

    @Test
    fun `a topic that is not in the catalogue is absent, not failed`() = runTest {
        every { useCases.getTopicDetail(any(), any()) } returns flowOf(null)

        val vm = topicViewModel(id = "gone")
        advanceUntilIdle()

        assertThat(vm.state.value).isEqualTo(HelpDocumentUiState<HelpTopicDetail>(isLoading = false))
    }
}
