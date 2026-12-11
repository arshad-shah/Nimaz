package com.arshadshah.nimaz.core.datastore

import androidx.datastore.core.CorruptionException
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A corrupt preferences file starts again empty rather than crashing every read. */
@RunWith(RobolectricTestRunner::class)
class CorruptionRecoveryTest {

    @Test
    fun `a corrupt file is replaced with empty preferences`() = runTest {
        val recovered = resetOnCorruption("nimaz_preferences")
            .handleCorruption(CorruptionException("protobuf truncated"))

        assertThat(recovered.asMap()).isEmpty()
    }
}
