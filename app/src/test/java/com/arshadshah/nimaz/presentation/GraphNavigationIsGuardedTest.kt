package com.arshadshah.nimaz.presentation

import com.arshadshah.nimaz.testing.PresentationSourceRoots
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test

/**
 * Every navigation a feature graph wires goes through the double-tap guard (#706).
 *
 * A graph callback that calls `navController.navigate(…)` or `navController.popBackStack()`
 * directly runs on every tap, including the second tap of a double tap that lands while the first
 * one's transition is still fading the screen out. That popped Home along with Qibla — an empty
 * back stack, a blank NavHost — and pushed a reader twice. `navigateFrom`, `popBackStackFrom` and
 * `navigateInAppFrom` drop a call whose destination is no longer on top.
 *
 * Nothing in the compiler prefers the guarded call: the bare one is a member of `NavController`
 * and always resolves. So this reads the graphs.
 */
class GraphNavigationIsGuardedTest {

    private companion object {
        val UNGUARDED = Regex("""\bnavController\.(navigate|popBackStack|navigateInApp)\(""")
        val GUARDED = Regex("""\bnavController\.(navigateFrom|popBackStackFrom|navigateInAppFrom)\(""")

        /** 247 when the guard went in; a floor, so a scan that reads nothing cannot pass. */
        const val MINIMUM_GUARDED_CALLS = 240
    }

    private fun graphs() = PresentationSourceRoots.sources(PresentationSourceRoots.NAVIGABLE)
        .filter { it.name.endsWith("Graph.kt") && it.name != "NavGraph.kt" }

    @Test
    fun `no feature graph navigates unguarded`() {
        val offenders = graphs().flatMap { file ->
            file.readLines().withIndex()
                .filter { (_, line) -> UNGUARDED.containsMatchIn(line) }
                .map { (index, line) -> "${file.invariantSeparatorsPath}:${index + 1}  ${line.trim()}" }
        }.sorted()

        assertWithMessage(
            "These graph callbacks navigate without the double-tap guard:\n" +
                offenders.joinToString("\n") { "  $it" } +
                "\n\nUse navController.navigateFrom(backStackEntry, …) / " +
                "popBackStackFrom(backStackEntry) / navigateInAppFrom(backStackEntry, …), with the " +
                "entry taggedComposable hands the destination (#706)."
        ).that(offenders).isEmpty()
    }

    @Test
    fun `the scan reaches the graphs`() {
        val guarded = graphs().sumOf { file -> GUARDED.findAll(file.readText()).count() }
        assertWithMessage("found $guarded guarded calls — a scan that reads no graph passes the test above")
            .that(guarded).isAtLeast(MINIMUM_GUARDED_CALLS)
    }
}
