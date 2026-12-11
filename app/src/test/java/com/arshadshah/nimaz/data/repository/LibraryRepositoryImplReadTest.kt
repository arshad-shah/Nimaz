package com.arshadshah.nimaz.data.repository

import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The real [LibraryRepositoryImpl], reading the licence list the About screen shows from the
 * catalogue the AboutLibraries plugin generates into `:app`. Under Robolectric the app `Context`
 * it needs is available, so this reads the actual `R.raw.aboutlibraries` — the contract tests in
 * [LibraryRepositoryImplTest] use a fake for the shape. What matters here is that it reads at
 * all, sorts the way a reader scans, finds a library by the coordinate its row carries, and parses
 * once per process rather than once per call.
 */
@RunWith(RobolectricTestRunner::class)
class LibraryRepositoryImplReadTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository =
        LibraryRepositoryImpl(ApplicationProvider.getApplicationContext(), dispatcher)

    @Test
    fun `the catalogue reads, alphabetically`() = runTest(dispatcher) {
        val libraries = repository.getLibraries()

        assertThat(libraries).isNotEmpty()
        assertThat(libraries.map { it.name.lowercase() }).isInOrder()
    }

    @Test
    fun `a library is found by its coordinate, and an unknown one finds nothing`() =
        runTest(dispatcher) {
            val first = repository.getLibraries().first()

            assertThat(repository.getLibrary(first.coordinate)).isEqualTo(first)
            assertThat(repository.getLibrary("org.example:not-a-dependency")).isNull()
        }

    @Test
    fun `the catalogue is parsed once, not once per call`() = runTest(dispatcher) {
        // The detail screen used to re-parse every entry to find one. The same instance back
        // means the second call read the cache — a re-parse builds a new list.
        val first = repository.getLibraries()

        assertThat(repository.getLibraries()).isSameInstanceAs(first)
    }

    @Test
    fun `every coordinate is unique, so it can key a route and a list row`() =
        runTest(dispatcher) {
            val coordinates = repository.getLibraries().map { it.coordinate }

            assertThat(coordinates).containsNoDuplicates()
        }
}
