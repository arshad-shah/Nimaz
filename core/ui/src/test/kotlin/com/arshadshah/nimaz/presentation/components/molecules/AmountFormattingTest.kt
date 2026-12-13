package com.arshadshah.nimaz.presentation.components.molecules

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * What a person may type into a money field, and what it should read back as. Grouping is
 * applied as you type, so the rule has to survive a partially-typed number — not just a
 * finished one.
 */
class AmountFormattingTest {

    @Test
    fun `thousands are grouped as you type`() {
        assertThat(
            _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.formatAmountInput(
                "42180"
            )
        ).isEqualTo("42,180")
        assertThat(
            _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.formatAmountInput(
                "1234567"
            )
        ).isEqualTo("1,234,567")
    }

    @Test
    fun `a decimal point survives and is never grouped`() {
        assertThat(
            _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.formatAmountInput(
                "42180.5"
            )
        ).isEqualTo("42,180.5")
        assertThat(
            _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.formatAmountInput(
                "42180.50"
            )
        ).isEqualTo("42,180.50")
    }

    @Test
    fun `a trailing point is kept so the next keystroke lands after it`() {
        // The field this replaced parsed every keystroke to a Double and re-rendered it, so
        // the point vanished the instant you typed it and a decimal amount was unenterable.
        assertThat(
            _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.formatAmountInput(
                "42180."
            )
        ).isEqualTo("42,180.")
    }

    @Test
    fun `more than two decimals are refused rather than silently rounded`() {
        // Rounding someone's money without telling them is worse than not accepting the key.
        assertThat(
            _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.formatAmountInput(
                "10.555"
            )
        ).isEqualTo("10.55")
    }

    @Test
    fun `junk is dropped, not rejected wholesale`() {
        assertThat(
            _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.formatAmountInput(
                "4a2b1"
            )
        ).isEqualTo("421")
        assertThat(
            _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.formatAmountInput(
                ""
            )
        ).isEqualTo("")
    }

    @Test
    fun `a second decimal point is ignored`() {
        assertThat(
            _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.formatAmountInput(
                "10.5.5"
            )
        ).isEqualTo("10.55")
    }

    @Test
    fun `already-grouped text re-groups to the same thing`() {
        // The field is fed its own output on every keystroke, so the rule has to be
        // idempotent — otherwise the separators multiply as you type.
        assertThat(
            _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.formatAmountInput(
                "42,180"
            )
        ).isEqualTo("42,180")
        assertThat(
            _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.formatAmountInput(
                _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.formatAmountInput(
                    "1234567"
                )
            )
        ).isEqualTo("1,234,567")
    }

    @Test
    fun `a leading point is left alone rather than grown a zero`() {
        // Someone mid-typing ".5" has not finished. Inserting the 0 they did not type moves
        // their cursor, and they were going to be at "0.5" in one more keystroke anyway.
        assertThat(
            _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.formatAmountInput(
                ".5"
            )
        ).isEqualTo(".5")
    }

    @Test
    fun `parsing reverses the grouping`() {
        assertThat(
            _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.parseAmountInput(
                "42,180.50"
            )
        ).isEqualTo(42180.50)
        assertThat(
            _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.parseAmountInput(
                "1,234,567"
            )
        ).isEqualTo(1234567.0)
        assertThat(
            _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.parseAmountInput(
                ".5"
            )
        ).isEqualTo(0.5)
    }

    @Test
    fun `a half-typed amount parses to the number so far, not to zero`() {
        // "42,180." is a real intermediate state and the calculator recomputes on every
        // keystroke. Parsing it to 0.0 would blank the running total mid-entry.
        assertThat(
            _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.parseAmountInput(
                "42,180."
            )
        ).isEqualTo(42180.0)
        assertThat(
            _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.parseAmountInput(
                ""
            )
        ).isEqualTo(0.0)
        assertThat(
            _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.parseAmountInput(
                "."
            )
        ).isEqualTo(0.0)
    }

    @Test
    fun `a stored amount renders without trailing noise`() {
        // What a saved Double looks like when it comes back into the field. 42180.0 is
        // "42,180", not "42,180.0" — the zero decimals are not something anyone typed.
        assertThat(
            _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.amountToInput(
                42180.0
            )
        ).isEqualTo("42,180")
        assertThat(
            _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.amountToInput(
                42180.5
            )
        ).isEqualTo("42,180.5")
        assertThat(
            _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.amountToInput(
                1284.55
            )
        ).isEqualTo("1,284.55")
        assertThat(
            _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.amountToInput(
                0.0
            )
        ).isEqualTo("")
    }

    @Test
    fun `a stored amount round-trips through the field`() {
        for (amount in listOf(0.0, 0.5, 65.0, 1284.55, 42180.0, 1234567.89)) {
            assertThat(
                _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.parseAmountInput(
                    _root_ide_package_.com.arshadshah.nimaz.presentation.components.molecules.amountToInput(
                        amount
                    )
                )
            ).isEqualTo(amount)
        }
    }
    // #720: Arabic and Urdu keyboards type U+0660-0669 / U+06F0-06F9 on the numeric pad, and
    // the Arabic decimal separator U+066B. isDigit() accepted them, toDoubleOrNull() did not,
    // so the field showed the figure and the calculator counted it as zero.
    @Test
    fun `Arabic-Indic digits are shown as ASCII and parse to their value`() {
        assertThat(formatAmountInput("\u0665\u0660\u0660\u0660\u0660")).isEqualTo("50,000")
        assertThat(parseAmountInput(formatAmountInput("\u0665\u0660\u0660\u0660\u0660"))).isEqualTo(50000.0)
    }

    @Test
    fun `Extended Arabic-Indic digits used by Urdu and Persian keyboards parse too`() {
        assertThat(formatAmountInput("\u06F1\u06F2\u06F5")).isEqualTo("125")
        assertThat(parseAmountInput("\u06F1\u06F2\u06F5")).isEqualTo(125.0)
    }

    @Test
    fun `the Arabic decimal separator is read as the point`() {
        assertThat(formatAmountInput("\u0661\u0662\u066B\u0665")).isEqualTo("12.5")
        assertThat(acceptAmountInput("12", "12\u066B")).isEqualTo("12.")
        assertThat(parseAmountInput("\u0661\u0662\u066B\u0665")).isEqualTo(12.5)
    }
}

/** C5: a comma from a German, French or Turkish decimal key is read as the decimal point. */
class AmountCommaInputTest {

    private fun typed(next: String, previous: String = "") =
        parseAmountInput(acceptAmountInput(previous, next))

    @Test
    fun `12,50 typed or pasted is twelve and a half`() {
        assertThat(typed("12,50")).isEqualTo(12.5)
        assertThat(acceptAmountInput("", "12,50")).isEqualTo("12.50")
    }

    @Test
    fun `a lone comma keystroke after digits starts the decimals`() {
        assertThat(acceptAmountInput("1,250", "1,250,")).isEqualTo("1,250.")
        // The field edits the ungrouped text, so that is what it really sees.
        assertThat(acceptAmountInput("1250", "1250,")).isEqualTo("1,250.")
        assertThat(typed("1250.5", previous = "1250.")).isEqualTo(1250.5)
    }

    @Test
    fun `the field's own grouping commas are never reread`() {
        // Backspacing "1,250" to "1,25" deletes a digit; it does not type a decimal comma.
        assertThat(typed("1,25", previous = "1,250")).isEqualTo(125.0)
        // A digit typed in front of grouped text keeps the grouping meaning.
        assertThat(typed("91,250", previous = "1,250")).isEqualTo(91250.0)
    }

    @Test
    fun `pasted English grouping stays grouping`() {
        assertThat(typed("1,250")).isEqualTo(1250.0)
        assertThat(typed("1,234,567")).isEqualTo(1234567.0)
        assertThat(typed("1,234.56")).isEqualTo(1234.56)
    }

    @Test
    fun `pasted German grouping reads the comma as the decimal`() {
        assertThat(typed("1.234,56")).isEqualTo(1234.56)
    }

    @Test
    fun `a comma never makes a second decimal point`() {
        assertThat(acceptAmountInput("12.5", "12.5,")).isEqualTo("12.5")
    }

    @Test
    fun `text with no comma is formatted exactly as before`() {
        assertThat(acceptAmountInput("", "42180.5")).isEqualTo(formatAmountInput("42180.5"))
        assertThat(acceptAmountInput("4", "")).isEqualTo("")
    }

    @Test
    fun `a pasted comma with more than three digits after it is a decimal`() {
        // Capped at two decimals by the formatter, never read as 12,5000.
        assertThat(typed("12,5000")).isEqualTo(12.5)
    }
}

/** The grouping is drawn, not typed, and the caret maps across it (C5). */
class AmountGroupingTest {

    private fun shown(raw: String) = AmountGrouping.filter(androidx.compose.ui.text.AnnotatedString(raw))

    @Test
    fun `thousands are drawn grouped, decimals never`() {
        assertThat(shown("1234567.89").text.text).isEqualTo("1,234,567.89")
        assertThat(shown("123").text.text).isEqualTo("123")
        assertThat(shown("").text.text).isEqualTo("")
        assertThat(shown("1250.").text.text).isEqualTo("1,250.")
    }

    @Test
    fun `the caret stays after the digit it followed`() {
        val mapping = shown("12345").offsetMapping
        // "12,345": after "12" is 2 both ways; after "123" is after the comma, at 4.
        assertThat(mapping.originalToTransformed(2)).isEqualTo(2)
        assertThat(mapping.originalToTransformed(3)).isEqualTo(4)
        assertThat(mapping.originalToTransformed(5)).isEqualTo(6)
        assertThat(mapping.transformedToOriginal(6)).isEqualTo(5)
        assertThat(mapping.transformedToOriginal(3)).isEqualTo(2)
        assertThat(mapping.transformedToOriginal(0)).isEqualTo(0)
    }

    @Test
    fun `the decimals map straight through after the last comma`() {
        val mapping = shown("1234.5").offsetMapping
        assertThat(mapping.originalToTransformed(6)).isEqualTo(7)
        assertThat(mapping.transformedToOriginal(7)).isEqualTo(6)
    }

    @Test
    fun `text that is not a plain number is drawn as it is`() {
        assertThat(shown("12a45").text.text).isEqualTo("12a45")
    }
}
