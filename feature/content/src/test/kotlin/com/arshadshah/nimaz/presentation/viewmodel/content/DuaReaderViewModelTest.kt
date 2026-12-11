package com.arshadshah.nimaz.presentation.viewmodel.content

import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.DuaBookmark
import com.arshadshah.nimaz.domain.usecase.DuaUseCases
import com.arshadshah.nimaz.domain.usecase.TasbihUseCases
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorKind
import com.arshadshah.nimaz.presentation.theme.QuranArabicFont
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/**
 * The dua reader's paging window, its failure states and its two writes.
 *
 * Opening a dua loads its whole category so the pager can page, and
 * `indexOfFirst(...).coerceAtLeast(0)` is what keeps a dua missing from its own category's
 * list from opening at page -1, which is a crash in the pager.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DuaReaderViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val telemetry = RecordingTelemetry()
    private val duaUseCases: DuaUseCases = mockk(relaxed = true)
    private val tasbihUseCases: TasbihUseCases = mockk(relaxed = true)
    private val favourites = MutableStateFlow<List<DuaBookmark>>(emptyList())
    private val morning = MutableStateFlow(
        listOf(testDua("d1", "morning"), testDua("d2", "morning"), testDua("d3", "morning"))
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { duaUseCases.getFavoriteDuas() } returns favourites
        every { duaUseCases.getDuasByCategory("morning") } returns morning
        every { duaUseCases.getDuasByCategory("evening") } returns
            flowOf(listOf(testDua("e1", "evening")))
        coEvery { duaUseCases.getDuaById(any()) } answers {
            val id = firstArg<String>()
            when {
                id.startsWith("d") -> testDua(id, "morning")
                id.startsWith("e") -> testDua(id, "evening")
                id == "orphan" -> testDua(id, "retired")
                else -> null
            }
        }
        every { duaUseCases.getDuasByCategory("retired") } returns flowOf(emptyList())
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = DuaReaderViewModel(
        duaUseCases = duaUseCases,
        tasbihUseCases = tasbihUseCases,
        duaSettings = duaSettings(),
        telemetry = telemetry,
        clock = Clock.fixed(Instant.ofEpochMilli(1_700_000_000_000L), ZoneOffset.UTC),
    )

    @Test
    fun `opening a dua loads its whole category, at its own page`() = runTest {
        val vm = viewModel()
        vm.onEvent(DuaReaderEvent.LoadDua("d2"))
        advanceUntilIdle()

        assertThat(vm.state.value.duas.map { it.id }).containsExactly("d1", "d2", "d3").inOrder()
        assertThat(vm.state.value.initialIndex).isEqualTo(1)
        assertThat(vm.state.value.isLoading).isFalse()
        assertThat(vm.state.value.arabicFontFamily)
            .isEqualTo(QuranArabicFont.fromId("amiri").fontFamily)
    }

    @Test
    fun `a dua whose category comes back empty opens alone, at the top`() = runTest {
        val vm = viewModel()
        vm.onEvent(DuaReaderEvent.LoadDua("orphan"))
        advanceUntilIdle()

        assertThat(vm.state.value.duas.map { it.id }).containsExactly("orphan")
        assertThat(vm.state.value.initialIndex).isEqualTo(0)
        assertThat(vm.state.value.error).isNull()
    }

    @Test
    fun `a dua missing from its own category list opens at the top, not at page -1`() = runTest {
        morning.value = listOf(testDua("d1", "morning"), testDua("d3", "morning"))
        val vm = viewModel()
        vm.onEvent(DuaReaderEvent.LoadDua("d2"))
        advanceUntilIdle()

        assertThat(vm.state.value.initialIndex).isEqualTo(0)
    }

    @Test
    fun `a dua that does not exist replaces the one on screen and says it is not found`() =
        runTest {
            val vm = viewModel()
            vm.onEvent(DuaReaderEvent.LoadDua("d1"))
            advanceUntilIdle()
            vm.onEvent(DuaReaderEvent.LoadDua("ghost"))
            advanceUntilIdle()

            assertThat(vm.state.value.duas).isEmpty()
            assertThat(vm.state.value.error?.message).isEqualTo(R.string.dua_reader_not_found)
            assertThat(vm.state.value.error?.kind).isEqualTo(NimazErrorKind.NOT_FOUND)
            assertThat(telemetry.errors).isEmpty()
        }

    @Test
    fun `a failed load is a failure, not a dua that is not there`() = runTest {
        coEvery { duaUseCases.getDuaById("boom") } throws IllegalStateException("disk")
        val vm = viewModel()
        vm.onEvent(DuaReaderEvent.LoadDua("boom"))
        advanceUntilIdle()

        assertThat(vm.state.value.error?.message).isEqualTo(R.string.error_generic)
        assertThat(vm.state.value.error?.kind).isEqualTo(NimazErrorKind.GENERIC)
        assertThat(telemetry.errors.map { it.type }).contains("load_dua")
    }

    @Test
    fun `a previously opened dua cannot overwrite the reader`() = runTest {
        val vm = viewModel()
        vm.onEvent(DuaReaderEvent.LoadDua("d1"))
        advanceUntilIdle()
        vm.onEvent(DuaReaderEvent.LoadDua("e1"))
        advanceUntilIdle()

        morning.value = listOf(testDua("d1", "morning"), testDua("d9", "morning"))
        advanceUntilIdle()

        assertThat(vm.state.value.duas.map { it.id }).containsExactly("e1")
    }

    @Test
    fun `favourites are live, and toggling one writes through the use case`() = runTest {
        val vm = viewModel()
        vm.onEvent(DuaReaderEvent.LoadDua("d1"))
        advanceUntilIdle()
        val d1 = vm.state.value.duas.first()
        assertThat(vm.state.value.isFavourite(d1)).isFalse()

        vm.onEvent(DuaReaderEvent.ToggleFavorite(d1))
        advanceUntilIdle()
        coVerify { duaUseCases.toggleFavorite("d1", "morning") }

        favourites.value = listOf(
            DuaBookmark(
                id = 0, duaId = "d1", categoryId = "morning", note = null, isFavorite = true,
                createdAt = 0, updatedAt = 0,
            )
        )
        advanceUntilIdle()
        assertThat(vm.state.value.isFavourite(d1)).isTrue()
    }

    @Test
    fun `adding to tasbih saves the dua as a custom preset`() = runTest {
        val vm = viewModel()
        vm.onEvent(DuaReaderEvent.AddToTasbih(testDua("d1", "morning")))
        advanceUntilIdle()

        coVerify {
            tasbihUseCases.insertPreset(
                match { it.name == "d1" && it.targetCount == 33 && it.createdAt == 1_700_000_000_000L }
            )
        }
    }
}
