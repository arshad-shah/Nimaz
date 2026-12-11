package com.arshadshah.nimaz.presentation.viewmodel.about

import androidx.lifecycle.SavedStateHandle
import com.arshadshah.nimaz.core.monitoring.RecordingTelemetry
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.OpenSourceLibrary
import com.arshadshah.nimaz.domain.usecase.licenses.LicensesUseCases
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorKind
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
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
 * One library's detail, loaded from the coordinate its route carries.
 *
 * The route argument arrives through `SavedStateHandle` under the property name, which is what
 * type-safe navigation does — so a handle built from a map here is the same shape the
 * `Route.LicenseDetail` back-stack entry hands Hilt.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LicenseDetailViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val telemetry = RecordingTelemetry()
    private val useCases: LicensesUseCases = mockk(relaxed = true)

    private val compose = OpenSourceLibrary(
        name = "Compose UI",
        coordinate = "androidx.compose.ui:ui",
        version = "1.7.0",
        author = "Google",
        website = null,
        licenses = emptyList(),
    )

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(coordinate: String? = compose.coordinate) = LicenseDetailViewModel(
        SavedStateHandle(
            coordinate?.let { mapOf(LicenseDetailViewModel.ARG_COORDINATE to it) } ?: emptyMap(),
        ),
        useCases,
        telemetry,
    )

    @Test
    fun `it opens loading`() {
        assertThat(viewModel().state.value.isLoading).isTrue()
    }

    @Test
    fun `the library the route names is loaded by its coordinate`() = runTest(dispatcher) {
        coEvery { useCases.getLibrary(compose.coordinate) } returns compose

        val vm = viewModel()
        advanceUntilIdle()

        assertThat(vm.state.value).isEqualTo(LicenseDetailUiState(library = compose, isLoading = false))
        coVerify(exactly = 1) { useCases.getLibrary(compose.coordinate) }
    }

    @Test
    fun `a coordinate that matches nothing is not found, not a crash`() = runTest(dispatcher) {
        coEvery { useCases.getLibrary(any()) } returns null

        val vm = viewModel("org.example:gone")
        advanceUntilIdle()

        val state = vm.state.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.library).isNull()
        assertThat(state.error?.message).isEqualTo(R.string.license_detail_library_not_found)
        // A missing library is a real answer, not a thrown failure — so nothing is reported
        // to telemetry, but the reader is still told.
        assertThat(state.error?.kind).isEqualTo(NimazErrorKind.NOT_FOUND)
        assertThat(telemetry.errors).isEmpty()
    }

    @Test
    fun `a route with no coordinate is not found rather than a crash`() = runTest(dispatcher) {
        coEvery { useCases.getLibrary("") } returns null

        val vm = viewModel(coordinate = null)
        advanceUntilIdle()

        assertThat(vm.state.value.error?.kind).isEqualTo(NimazErrorKind.NOT_FOUND)
    }

    @Test
    fun `a lookup that throws is reported, not swallowed into an empty screen`() =
        runTest(dispatcher) {
            // Distinct from "not found": the list is bundled, so a *throw* here means the asset
            // itself failed to parse, and the screen must say the load failed rather than
            // render a blank library.
            coEvery { useCases.getLibrary(any()) } throws IllegalStateException("asset missing")

            val vm = viewModel()
            advanceUntilIdle()

            val state = vm.state.value
            assertThat(state.isLoading).isFalse()
            assertThat(state.library).isNull()
            assertThat(state.error?.message).isEqualTo(R.string.licenses_load_failed)
            assertThat(state.error?.kind).isEqualTo(NimazErrorKind.GENERIC)
            assertThat(state.error?.details).isEqualTo("asset missing")
            assertThat(telemetry.errors).hasSize(1)
        }
}
