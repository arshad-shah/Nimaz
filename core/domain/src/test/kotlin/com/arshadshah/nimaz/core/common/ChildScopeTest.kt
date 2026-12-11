package com.arshadshah.nimaz.core.common

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Test

/**
 * `childScope` is what lets a `Service` cancel its own work in `onDestroy` without cancelling the
 * application scope it was launched from — and, the other way round, lets a test's `TestScope`
 * stop everything a class launched on a child of it.
 */
class ChildScopeTest {

    private val dispatcher = StandardTestDispatcher()
    private val parent = TestScope(dispatcher)

    @Test
    fun `cancelling the child leaves the parent and its siblings running`() {
        val child = parent.childScope()
        val sibling = parent.launch { delay(1_000) }
        val inChild = child.launch { delay(1_000) }

        child.cancel()
        parent.advanceUntilIdle()

        assertThat(inChild.isCancelled).isTrue()
        assertThat(sibling.isCompleted).isTrue()
        assertThat(sibling.isCancelled).isFalse()
    }

    @Test
    fun `one failure in the child does not cancel its other work`() {
        val child = parent.childScope(CoroutineExceptionHandler { _, _ -> })
        child.launch { throw IllegalStateException("boom") }
        val survivor = child.launch { delay(10) }

        parent.advanceUntilIdle()

        assertThat(survivor.isCompleted).isTrue()
        assertThat(survivor.isCancelled).isFalse()
    }

    @Test
    fun `cancelling the parent cancels the child`() {
        val child = parent.childScope()
        val inChild = child.launch { delay(1_000) }

        parent.cancel()
        parent.advanceUntilIdle()

        assertThat(inChild.isCancelled).isTrue()
        assertThat(child.coroutineContext[Job]!!.isCancelled).isTrue()
    }

    @Test
    fun `the context given replaces the parent's dispatcher`() {
        val other = StandardTestDispatcher(dispatcher.scheduler)
        val child = parent.childScope(other)

        assertThat(child.coroutineContext[CoroutineDispatcher]).isSameInstanceAs(other)
    }
}
