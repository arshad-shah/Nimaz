package com.arshadshah.nimaz.presentation.viewmodel.content

import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.DuaOccasion
import com.arshadshah.nimaz.domain.usecase.DuaUseCases
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * A category's or an occasion's duas.
 *
 * Room flows never complete, and the same instance is asked for one list after another in the
 * tablet pane — so a list that is no longer on screen must not keep writing to it when the
 * table changes. Asking for the list already on screen (the screen re-entering composition)
 * must not load it again.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DuaListViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val telemetry = RecordingTelemetry()
    private val duaUseCases: DuaUseCases = mockk(relaxed = true)

    private val duasByCategory = mapOf(
        "morning" to MutableStateFlow(listOf(testDua("m1", "morning"))),
        "evening" to MutableStateFlow(listOf(testDua("e1", "evening"))),
    )
    private val duasByOccasion = MutableStateFlow(listOf(testDua("occ1", "travel")))

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        coEvery { duaUseCases.getCategoryById(any()) } answers { duaCategory(firstArg()) }
        every { duaUseCases.getDuasByCategory(any()) } answers { duasByCategory.getValue(firstArg()) }
        every { duaUseCases.getDuasByOccasion(any()) } returns duasByOccasion
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = DuaListViewModel(duaUseCases = duaUseCases, telemetry = telemetry)

    @Test
    fun `a category loads its header and its duas`() = runTest {
        val vm = viewModel()
        vm.onEvent(DuaListEvent.LoadCategory("morning"))
        advanceUntilIdle()

        assertThat(vm.state.value.category?.id).isEqualTo("morning")
        assertThat(vm.state.value.duas.map { it.id }).containsExactly("m1")
        assertThat(vm.state.value.isLoading).isFalse()
    }

    @Test
    fun `an occasion has no category header`() = runTest {
        val vm = viewModel()
        vm.onEvent(DuaListEvent.LoadOccasion(DuaOccasion.TRAVELING))
        advanceUntilIdle()

        assertThat(vm.state.value.category).isNull()
        assertThat(vm.state.value.duas.map { it.id }).containsExactly("occ1")
    }

    @Test
    fun `a previously opened list cannot overwrite the one on screen`() = runTest {
        val vm = viewModel()
        vm.onEvent(DuaListEvent.LoadOccasion(DuaOccasion.TRAVELING))
        advanceUntilIdle()
        vm.onEvent(DuaListEvent.LoadCategory("morning"))
        advanceUntilIdle()
        vm.onEvent(DuaListEvent.LoadCategory("evening"))
        advanceUntilIdle()

        // Room wakes every live collector when the duas table changes.
        duasByOccasion.value = listOf(testDua("occ2", "travel"))
        duasByCategory.getValue("morning").value = listOf(testDua("m2", "morning"))
        advanceUntilIdle()

        assertThat(vm.state.value.duas.map { it.id }).containsExactly("e1")
        assertThat(vm.state.value.category?.id).isEqualTo("evening")
    }

    @Test
    fun `asking again for the list on screen does not load it again, and it stays live`() =
        runTest {
            val vm = viewModel()
            vm.onEvent(DuaListEvent.LoadCategory("morning"))
            advanceUntilIdle()
            vm.onEvent(DuaListEvent.LoadCategory("morning"))
            advanceUntilIdle()

            verify(exactly = 1) { duaUseCases.getDuasByCategory("morning") }
            duasByCategory.getValue("morning").value =
                listOf(testDua("m1", "morning"), testDua("m2", "morning"))
            advanceUntilIdle()
            assertThat(vm.state.value.duas.map { it.id }).containsExactly("m1", "m2")
        }

    @Test
    fun `a failed list says so in translated copy, and asking again retries it`() = runTest {
        every { duaUseCases.getDuasByOccasion(any()) } returns
            flow { throw IllegalStateException("no such table: duas") }
        val vm = viewModel()
        vm.onEvent(DuaListEvent.LoadOccasion(DuaOccasion.TRAVELING))
        advanceUntilIdle()

        assertThat(vm.state.value.isLoading).isFalse()
        assertThat(vm.state.value.error?.message).isEqualTo(R.string.dua_category_load_failed)
        assertThat(vm.state.value.error?.details).isEqualTo("no such table: duas")
        assertThat(telemetry.errors.map { it.type }).contains("load_occasion")

        every { duaUseCases.getDuasByOccasion(any()) } returns duasByOccasion
        vm.onEvent(DuaListEvent.LoadOccasion(DuaOccasion.TRAVELING))
        advanceUntilIdle()

        assertThat(vm.state.value.error).isNull()
        assertThat(vm.state.value.duas.map { it.id }).containsExactly("occ1")
    }
}
