package com.arshadshah.nimaz.data.ai

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The app and the Worker each compute the Play Integrity request hash (#708); if they disagree,
 * every Ask-with-Proof question is refused with a 403. This vector is pinned on both sides —
 * `worker/test/integrity.test.ts` asserts the same string — so a change to either breaks a test.
 * The question carries Arabic so UTF-8 encoding is part of the contract, not an accident of ASCII.
 */
class IntegrityRequestHashTest {

    @Test
    fun `matches the vector the Worker pins`() {
        assertThat(
            integrityRequestHash(
                "search-assist",
                "00000000-0000-4000-8000-000000000000",
                "What is zakat? الزكاة",
            ),
        ).isEqualTo("eBHqNlcPqBcABq4KLu6ExG517Ektag3OU0NzqEf5gUM")
    }

    @Test
    fun `a different question or id gives a different hash`() {
        val base = integrityRequestHash("search-assist", "id-00000001", "q")
        assertThat(integrityRequestHash("search-assist", "id-00000001", "q2")).isNotEqualTo(base)
        assertThat(integrityRequestHash("search-assist", "id-00000002", "q")).isNotEqualTo(base)
    }
}
