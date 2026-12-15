package com.arshadshah.nimaz.presentation

import com.arshadshah.nimaz.testing.PresentationSourceRoots
import org.junit.Test
import java.io.File

/**
 * Regression guard: a screen-level empty state is never a bare lazy `item { NimazEmptyState(…) }`.
 *
 * A lazy item is measured with no height constraint, so an empty state composed in one cannot
 * centre itself: it lands at the top of the list, right under the top bar, with the rest of the
 * screen blank. Every empty state in the app had drifted there. The fix is in the design system —
 * `nimazEmptyStateItem(listState) { NimazEmptyState(…) }` in a lazy list, or
 * `NimazEmptyStateContainer` outside one (`docs/ARCHITECTURE.md` §8) — and this keeps a new
 * screen from reaching for the bare form again.
 *
 * Checks `item {` and `item(…) {` in both `LazyColumn` and the lazy grids. A small empty state
 * that genuinely belongs to one section of a list, inside a card, is the one legitimate exception:
 * mark its line with `// empty-state: inline` and say why.
 */
class LazyColumnEmptyStateGuardTest {

    @Test
    fun `no lazy item composes a bare NimazEmptyState`() {
        PresentationSourceRoots.assertAllExist(PresentationSourceRoots.ALL)
        val roots = PresentationSourceRoots.ALL.map { File(it) }

        // `item` as a call, not `items`, `nimazEmptyStateItem` or a property ending in `item`.
        val itemCall = Regex("""(?<![A-Za-z0-9_.])item\s*([({])""")

        val offenders = mutableListOf<String>()
        roots.asSequence()
            .flatMap { it.walkTopDown() }
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                // Comments blanked (newlines kept, so line numbers hold): KDoc that *names* the
                // bare form, as the helper's own does, is not a call site.
                val raw = file.readText()
                val text = withoutComments(raw)
                itemCall.findAll(text).forEach { match ->
                    val body = lambdaBodyAfter(text, match.groups[1]!!.range.first) ?: return@forEach
                    if ("NimazEmptyState(" !in body) return@forEach
                    val rawBody = raw.substring(match.range.first, (match.range.first + body.length + 64).coerceAtMost(raw.length))
                    if ("empty-state: inline" in rawBody) return@forEach
                    val line = text.substring(0, match.range.first).count { it == '\n' } + 1
                    offenders += "${file.name}:$line"
                }
            }

        assert(offenders.isEmpty()) {
            "A lazy item composes NimazEmptyState directly, so it sits at the top of the screen " +
                "instead of centred (${offenders.size} site(s)). Use " +
                "`nimazEmptyStateItem(listState) { NimazEmptyState(…) }`:\n" +
                offenders.joinToString("\n")
        }
    }

    /**
     * The trailing lambda of the call whose argument list or lambda starts at [start]: skips a
     * balanced `(…)` if there is one, then returns the balanced `{…}` that follows, or null.
     */
    private fun lambdaBodyAfter(text: String, start: Int): String? {
        var i = start
        if (text[i] == '(') {
            i = matching(text, i, '(', ')') ?: return null
            i++
            while (i < text.length && text[i].isWhitespace()) i++
            if (i >= text.length || text[i] != '{') return null
        }
        val end = matching(text, i, '{', '}') ?: return null
        return text.substring(i, end + 1)
    }

    /** [source] with `//` and `/* */` comments replaced by spaces, newlines kept. */
    private fun withoutComments(source: String): String =
        Regex("""/\*[\s\S]*?\*/|(?<!:)//[^\n]*""").replace(source) { m ->
            m.value.replace(Regex("[^\n]"), " ")
        }

    private fun matching(text: String, openIndex: Int, open: Char, close: Char): Int? {
        var depth = 0
        for (i in openIndex until text.length) {
            when (text[i]) {
                open -> depth++
                close -> {
                    depth--
                    if (depth == 0) return i
                }
            }
        }
        return null
    }
}
