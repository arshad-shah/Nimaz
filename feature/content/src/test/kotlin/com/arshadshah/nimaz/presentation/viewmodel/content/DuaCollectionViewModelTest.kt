package com.arshadshah.nimaz.presentation.viewmodel.content

import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.DuaCategory
import com.arshadshah.nimaz.domain.repository.settings.DuaDisplaySettings
import com.arshadshah.nimaz.domain.usecase.DuaUseCases
import com.google.common.truth.Truth.assertThat
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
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
 * The dua collection: the sort the screen's menu toggles, and what a failed load leaves.
 *
 * The sort is curated `displayOrder` — the order a scholar chose — or A–Z by **lowercased**
 * English name; sorting without lowercasing puts every capitalised name first, which reads as
 * no order at all.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DuaCollectionViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val telemetry = RecordingTelemetry()
    private val duaUseCases: DuaUseCases = mockk(relaxed = true)
    private val categories = MutableStateFlow<List<DuaCategory>>(emptyList())
    private val sortAlphabetical = MutableStateFlow(false)
    private lateinit var settings: DuaDisplaySettings

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { duaUseCases.getAllCategories() } returns categories
        settings = duaSettings(sortAlphabetical)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = DuaCollectionViewModel(
        duaUseCases = duaUseCases,
        duaSettings = settings,
        telemetry = telemetry,
    )

    @Test
    fun `the curated order is the shipped display order`() = runTest {
        categories.value = listOf(
            duaCategory("c", "Zuhr", displayOrder = 3),
            duaCategory("a", "Morning", displayOrder = 1),
            duaCategory("b", "Evening", displayOrder = 2),
        )
        val vm = viewModel()
        advanceUntilIdle()

        assertThat(vm.state.value.categories.map { it.nameEnglish })
            .containsExactly("Morning", "Evening", "Zuhr").inOrder()
        assertThat(vm.state.value.isLoading).isFalse()
    }

    @Test
    fun `alphabetical order is by lowercased English name, and follows the preference live`() =
        runTest {
            categories.value = listOf(
                duaCategory("b", "Banana adhkar", displayOrder = 1),
                duaCategory("a", "apple adhkar", displayOrder = 2),
            )
            val vm = viewModel()
            advanceUntilIdle()

            sortAlphabetical.value = true
            advanceUntilIdle()

            assertThat(vm.state.value.categories.map { it.nameEnglish })
                .containsExactly("apple adhkar", "Banana adhkar").inOrder()
            assertThat(vm.state.value.sortAlphabetical).isTrue()
        }

    @Test
    fun `toggling the sort persists the order it is moving to, and records where it landed`() =
        runTest {
            val vm = viewModel()
            advanceUntilIdle()

            vm.onEvent(DuaCollectionEvent.ToggleCategoriesSort)
            advanceUntilIdle()
            coVerify { settings.setDuaCategoriesSortAlphabetical(true) }

            sortAlphabetical.value = true
            advanceUntilIdle()
            vm.onEvent(DuaCollectionEvent.ToggleCategoriesSort)
            advanceUntilIdle()
            coVerify { settings.setDuaCategoriesSortAlphabetical(false) }
        }

    @Test
    fun `a failed load says so in translated copy, and a retry that succeeds clears it`() =
        runTest {
            var fail = true
            every { duaUseCases.getAllCategories() } answers {
                if (fail) flow { throw IllegalStateException("no such table: dua_categories") }
                else categories
            }
            val vm = viewModel()
            advanceUntilIdle()

            assertThat(vm.state.value.isLoading).isFalse()
            assertThat(vm.state.value.error?.message).isEqualTo(R.string.dua_collection_load_failed)
            assertThat(vm.state.value.error?.details).isEqualTo("no such table: dua_categories")
            assertThat(telemetry.errors.map { it.type }).contains("load_categories")

            // The error used to survive a successful retry, and the screen checks it first.
            fail = false
            categories.value = listOf(duaCategory("a"))
            vm.onEvent(DuaCollectionEvent.Retry)
            advanceUntilIdle()

            assertThat(vm.state.value.error).isNull()
            assertThat(vm.state.value.categories).hasSize(1)
        }
}
