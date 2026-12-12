package com.arshadshah.nimaz.presentation.viewmodel.tracker

import androidx.lifecycle.SavedStateHandle
import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.domain.model.TasbihCategory
import com.arshadshah.nimaz.domain.model.TasbihPreset
import com.arshadshah.nimaz.domain.usecase.TasbihUseCases
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * The custom-dhikr form's state outlives what the composable cannot (#705): a rotation (the
 * screen's `LaunchedEffect` re-firing `Open`), process death (a new ViewModel over the same
 * [SavedStateHandle]), and a slow first read of the preset being edited.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AddPresetViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private val existing = TasbihPreset(
        id = 42L,
        name = "Stored name",
        arabicText = "ذِكْر",
        transliteration = "Dhikr",
        translation = "Remembrance",
        targetCount = 100,
        category = TasbihCategory.EVENING,
        reference = "a reference",
        isDefault = false,
        displayOrder = 3,
        createdAt = 1_000L,
        updatedAt = 2_000L,
    )

    private var read = CompletableDeferred(existing)
    private var reads = 0
    private val updated = mutableListOf<TasbihPreset>()
    private var failWrites = false

    private val useCases: TasbihUseCases = mockk(relaxed = true) {
        every { getPresetById } returns mockk {
            coEvery { this@mockk.invoke(any()) } coAnswers { reads++; read.await() }
        }
        every { updatePreset } returns mockk {
            coEvery { this@mockk.invoke(any()) } answers {
                if (failWrites) error("disk full")
                updated += firstArg<TasbihPreset>()
            }
        }
    }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(saved: SavedStateHandle = SavedStateHandle()) =
        AddPresetViewModel(saved, useCases, RecordingTelemetry())

    @Test
    fun `a repeated Open keeps the edits`() = runTest {
        val vm = viewModel()
        vm.onEvent(AddPresetEvent.Open(42L))
        advanceUntilIdle()
        vm.onEvent(AddPresetEvent.UpdateName("Renamed"))

        // The LaunchedEffect again, after a rotation. Was: `seeded` lived in plain remember,
        // reset, and the fields were re-seeded from the stored preset over the edit.
        vm.onEvent(AddPresetEvent.Open(42L))
        advanceUntilIdle()

        assertThat(vm.uiState.value.name).isEqualTo("Renamed")
        assertThat(reads).isEqualTo(1)
    }

    @Test
    fun `the typed fields survive process death, and the record does not overwrite them`() = runTest {
        val saved = SavedStateHandle()
        viewModel(saved).apply {
            onEvent(AddPresetEvent.Open(42L))
            advanceUntilIdle()
            onEvent(AddPresetEvent.UpdateName("Renamed"))
            onEvent(AddPresetEvent.UpdateTargetCount(7))
            onEvent(AddPresetEvent.SelectCategory(TasbihCategory.MORNING))
        }

        // A fresh ViewModel over the same handle: what Android hands back after killing the app.
        val restored = viewModel(saved)
        restored.onEvent(AddPresetEvent.Open(42L))
        advanceUntilIdle()

        val state = restored.uiState.value
        assertThat(state.name).isEqualTo("Renamed")
        assertThat(state.targetCount).isEqualTo(7)
        assertThat(state.category).isEqualTo(TasbihCategory.MORNING)
        // Untouched fields come back too, and the record is reloaded so Save still updates.
        assertThat(state.translation).isEqualTo("Remembrance")
        assertThat(state.isEdit).isTrue()
    }

    @Test
    fun `the create form's draft survives process death`() = runTest {
        val saved = SavedStateHandle()
        viewModel(saved).apply {
            onEvent(AddPresetEvent.Open(null))
            onEvent(AddPresetEvent.UpdateArabicText("سبحان الله"))
        }

        val restored = viewModel(saved)
        restored.onEvent(AddPresetEvent.Open(null))
        advanceUntilIdle()

        assertThat(restored.uiState.value.arabicText).isEqualTo("سبحان الله")
        assertThat(restored.uiState.value.isEdit).isFalse()
    }

    @Test
    fun `typing during a slow load survives it`() = runTest {
        read = CompletableDeferred()
        val vm = viewModel()
        vm.onEvent(AddPresetEvent.Open(42L))
        advanceUntilIdle()

        vm.onEvent(AddPresetEvent.UpdateName("Typed first"))
        read.complete(existing)
        advanceUntilIdle()

        assertThat(vm.uiState.value.name).isEqualTo("Typed first")
        // Fields the user had not reached still take the stored values.
        assertThat(vm.uiState.value.translation).isEqualTo("Remembrance")
        assertThat(vm.uiState.value.targetCount).isEqualTo(100)
    }

    @Test
    fun `a built-in preset id opens the create form`() = runTest {
        read = CompletableDeferred(existing.copy(isDefault = true))
        val vm = viewModel()
        vm.onEvent(AddPresetEvent.Open(42L))
        advanceUntilIdle()

        // Built-ins are not editable here; seeding one would offer to "save" over it.
        assertThat(vm.uiState.value.isEdit).isFalse()
        assertThat(vm.uiState.value.name).isEmpty()
    }

    @Test
    fun `a failed write keeps the form and does not report completion`() = runTest {
        failWrites = true
        val vm = viewModel()
        vm.onEvent(AddPresetEvent.Open(42L))
        advanceUntilIdle()

        vm.onEvent(AddPresetEvent.Save)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertThat(state.saveComplete).isFalse()
        assertThat(state.isSaving).isFalse()
        assertThat(state.name).isEqualTo("Stored name")
    }

    @Test
    fun `a second Save while the first is writing is ignored`() = runTest {
        val vm = viewModel()
        vm.onEvent(AddPresetEvent.Open(42L))
        advanceUntilIdle()

        vm.onEvent(AddPresetEvent.Save)
        vm.onEvent(AddPresetEvent.Save)
        advanceUntilIdle()

        assertThat(updated).hasSize(1)
        assertThat(vm.uiState.value.saveComplete).isTrue()
    }
}
