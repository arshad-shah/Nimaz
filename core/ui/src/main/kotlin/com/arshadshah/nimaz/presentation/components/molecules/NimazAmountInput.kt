package com.arshadshah.nimaz.presentation.components.molecules

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode

/**
 * The amount field is **ASCII-canonical**: `.` is the decimal point and `,` groups thousands,
 * whatever the device locale is.
 *
 * That is deliberate, and it is not the same choice as `formatCurrency`, which *is* locale-aware.
 * The difference is direction. `formatCurrency` renders a finished `Double` for reading, so it can
 * follow the reader's conventions freely. This field has to parse back what someone is *still
 * typing*, and localised separators make that ambiguous: in German the grouping separator is `.`,
 * so a half-typed `1.234` is either one thousand two hundred and thirty-four or one-point-two-
 * three-four, and nothing in the string says which. Rather than guess at someone's money, the
 * field keeps one grammar and lets the *display* of the total localise.
 *
 * The one exception is the keyboard (C5): a German, French or Turkish decimal key types `,`, so a
 * comma the person *types* is read as the point — see [acceptAmountInput]. The grouping commas are
 * drawn by [AmountGrouping] rather than kept in the edited text, which is what lets a typed comma
 * be told apart from them, and keeps the caret after the digit just typed.
 */
private const val GROUP_SEPARATOR = ','
private const val DECIMAL_POINT = '.'

/** The Arabic decimal separator, which an Arabic numeric keypad types for the point. */
private const val ARABIC_DECIMAL_SEPARATOR = '\u066B'

/**
 * [this] with any Unicode decimal digit folded to its ASCII form, and the Arabic decimal
 * separator to [DECIMAL_POINT] (#720).
 *
 * Arabic and Urdu keyboards type `٠-٩` / `۰-۹` on the numeric pad. `Char.isDigit()` accepts them
 * but `toDoubleOrNull()` does not, so the field used to show the figure and report `0.0` — the
 * Zakat total, nisab verdict and zakat due were silently wrong. Folding here, where every
 * keystroke passes, means the field shows ASCII and the number parses.
 */
private fun Char.toAsciiAmountChar(): Char = when {
    this in '0'..'9' -> this
    this == ARABIC_DECIMAL_SEPARATOR -> DECIMAL_POINT
    else -> Character.digit(this, 10).let { if (it >= 0) '0' + it else this }
}

/** The most decimal places a money field accepts. A third one is refused, not rounded away. */
private const val MAX_DECIMALS = 2

/**
 * Grouping applied to a partially-typed amount.
 *
 * Kept apart from the composable so the rule can be tested without a device — the awkward
 * cases are all mid-typing (`"42180."` with nothing after the point yet, a second point, a
 * third decimal), which a finished-value formatter never sees.
 *
 * The function is **idempotent**: the field feeds it its own previous output on every keystroke,
 * so `f(f(x)) == f(x)` or the separators would multiply as you type. That is what the
 * separator-stripping first pass is for.
 */
internal fun formatAmountInput(raw: String): String {
    val cleaned = buildString {
        var seenPoint = false
        var decimals = 0
        for (typed in raw) {
            val ch = typed.toAsciiAmountChar()
            when {
                // A third decimal is dropped where it was typed, rather than accepted and
                // rounded off later. Rounding someone's money without telling them is the
                // worst available option; refusing the keystroke at least shows.
                ch.isDigit() && seenPoint && decimals >= MAX_DECIMALS -> Unit
                ch.isDigit() -> {
                    append(ch)
                    if (seenPoint) decimals++
                }

                ch == DECIMAL_POINT && !seenPoint -> {
                    seenPoint = true
                    append(ch)
                }
                // Everything else — a second point, the grouping separators from the previous
                // pass, pasted currency symbols, letters — is dropped silently. Rejecting the
                // whole string would lose what the person had already typed.
                else -> Unit
            }
        }
    }
    if (cleaned.isEmpty()) return ""
    val point = cleaned.indexOf(DECIMAL_POINT)
    val whole = if (point >= 0) cleaned.substring(0, point) else cleaned
    val rest = if (point >= 0) cleaned.substring(point) else ""
    val grouped = whole.reversed().chunked(3).joinToString(GROUP_SEPARATOR.toString()).reversed()
    return grouped + rest
}

/**
 * Accepts an edit from [previous] to [next], reading a typed or pasted comma as the decimal point
 * where that is what it must be (C5).
 *
 * The canonical grammar above stays, but the keyboard does not follow it: German, French and
 * Turkish decimal keys type `,`, which the formatter read as a grouping separator and dropped —
 * so "12,50" became 1250. Only the **inserted** text is reinterpreted; the field's own grouping
 * commas in [previous] are never touched, so a backspace through "1,250" still reads 125.
 *
 * Within the inserted text: with both separators, the later one is the decimal point
 * ("1.234,56", "1,234.56"); with commas only, a comma followed by exactly three digits groups
 * ("1,250" pasted from English) and any other — a lone `,` keystroke, "12,5" — is the point.
 * A comma never becomes a second point when the text already has one.
 */
internal fun acceptAmountInput(previous: String, next: String): String {
    if (DECIMAL_COMMA !in next) return formatAmountInput(next)
    val prefix = next.commonPrefixWith(previous).length
    val suffix = minOf(
        next.commonSuffixWith(previous).length,
        next.length - prefix,
        previous.length - prefix,
    ).coerceAtLeast(0)
    val inserted = next.substring(prefix, next.length - suffix)
    if (inserted.isEmpty()) return formatAmountInput(next)
    val around = next.substring(0, prefix) + next.substring(next.length - suffix)
    val reread = readSeparators(inserted, alreadyHasPoint = DECIMAL_POINT in around)
    return formatAmountInput(next.substring(0, prefix) + reread + next.substring(next.length - suffix))
}

private const val DECIMAL_COMMA = ','

private fun readSeparators(inserted: String, alreadyHasPoint: Boolean): String {
    val lastComma = inserted.lastIndexOf(DECIMAL_COMMA)
    val lastPoint = inserted.lastIndexOf(DECIMAL_POINT)
    if (lastComma < 0 || alreadyHasPoint || lastPoint > lastComma) return inserted
    if (lastPoint >= 0) {
        // "1.234,56": the points group, the comma is the decimal.
        return inserted.replace(DECIMAL_POINT.toString(), "")
            .let { it.substring(0, it.lastIndexOf(DECIMAL_COMMA)) + DECIMAL_POINT + it.substring(it.lastIndexOf(DECIMAL_COMMA) + 1) }
    }
    val digitsAfter = inserted.substring(lastComma + 1).takeWhile { it.isDigit() }.length
    val trailing = inserted.substring(lastComma + 1 + digitsAfter)
    if (digitsAfter == 3 && trailing.none { it.isDigit() }) return inserted
    return inserted.substring(0, lastComma) + DECIMAL_POINT + inserted.substring(lastComma + 1)
}

/**
 * The number behind what is currently in the field.
 *
 * A half-typed `"42,180."` parses to `42180.0` rather than to `0.0`: the calculator recomputes on
 * every keystroke, and a blank total the moment someone reaches for the decimal point reads as
 * the app having lost their figure.
 */
internal fun parseAmountInput(display: String): Double =
    display.map { it.toAsciiAmountChar() }
        .filter { it in '0'..'9' || it == DECIMAL_POINT }
        .joinToString("")
        .trimEnd(DECIMAL_POINT)
        .toDoubleOrNull()
        ?: 0.0

/**
 * A stored [amount] as field text.
 *
 * `0.0` renders as **empty**, not as `"0"`: an untouched asset row should show its muted
 * placeholder, and a literal zero someone did not type invites them to delete it first. Whole
 * amounts lose their `.0` for the same reason — nobody typed those decimals.
 */
internal fun amountToInput(amount: Double): String = when {
    amount == 0.0 -> ""
    amount == amount.toLong().toDouble() -> formatAmountInput(amount.toLong().toString())
    else -> formatAmountInput(amount.toString())
}

/**
 * Draws a canonical amount ("1234.5") with its thousands grouped ("1,234.5"), mapping the caret
 * across the inserted commas so it stays after the digit just typed.
 */
internal object AmountGrouping : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val whole = raw.indexOf(DECIMAL_POINT).let { if (it < 0) raw.length else it }
        val groupable = raw.take(whole).all { it.isDigit() }
        // A comma goes before whole-part digit i when i > 0 and a multiple of three digits follow.
        // Only commas before a digit *already passed* count, so a caret before "3" in "12,345"
        // sits before the comma — where a click just left of it lands too.
        fun commasBefore(offset: Int): Int =
            if (!groupable) 0 else (1..minOf(offset - 1, whole - 1)).count { (whole - it) % 3 == 0 }
        val grouped = buildString {
            raw.forEachIndexed { i, ch ->
                if (groupable && i in 1 until whole && (whole - i) % 3 == 0) append(GROUP_SEPARATOR)
                append(ch)
            }
        }
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = offset + commasBefore(offset)
            override fun transformedToOriginal(offset: Int): Int =
                (raw.length downTo 0).first { originalToTransformed(it) <= offset }
        }
        return TransformedText(AnnotatedString(grouped), mapping)
    }
}

/** The width an in-row amount field occupies beside its label. */
private val AmountFieldWidth = 132.dp

/**
 * A currency-aware amount field — the input only.
 *
 * The label and hint belong to the screen: Zakat is the one caller today, and baking its row
 * arrangement into the component would fix a layout that only one screen needs. That is also
 * why it is [NimazFieldDensity.COMPACT] — it sits *beside* a label rather than under one, which
 * is the whole reason this looked different from [NimazDropdownField] before the two were put
 * on the same shell.
 *
 * Replaces the per-keystroke `text.toDoubleOrNull() ?: 0.0` the Zakat form used to do, which made
 * a decimal amount literally unenterable — the `.` was parsed away before the next digit arrived.
 *
 * A currency symbol leads and a unit follows, which is not a styling preference: "$ 1,200" and
 * "1,200 g" are how each is read, and the field that replaced this used to decide between them by
 * comparing its suffix against the string `"$"`. Passing both, or neither, is a call-site bug —
 * hence the requirement stated in the parameter docs rather than a silent fallback.
 *
 * Most callers want [NimazAmountField] instead, which owns the `Double` binding as well.
 */
@Composable
fun NimazAmountInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** Leads the number, e.g. `$`. Mutually exclusive with [unitSuffix]; supply exactly one. */
    currencySymbol: String? = null,
    /** Follows the number, e.g. `g` for grams. Mutually exclusive with [currencySymbol]. */
    unitSuffix: String? = null,
    enabled: Boolean = true,
    placeholder: String = "0.00",
) {
    // The field edits the number **without** its grouping commas and draws them through
    // [AmountGrouping]. Putting them in the text moved the caret: "1,234" kept the caret where
    // "1234" had it, so the next digit landed before the 4 and 12345 typed as 12354 (C5).
    val raw = value.filterNot { it == GROUP_SEPARATOR }
    NimazTextField(
        value = raw,
        // [value] stays the formatted text for callers; [formatAmountInput]'s idempotence is
        // what lets them feed it straight back.
        onValueChange = { onValueChange(acceptAmountInput(raw, it)) },
        visualTransformation = AmountGrouping,
        modifier = modifier.width(AmountFieldWidth),
        variant = NimazFieldVariant.NUMERIC,
        density = NimazFieldDensity.COMPACT,
        placeholder = placeholder,
        prefix = currencySymbol,
        suffix = unitSuffix,
        // No clear button: the field is 132dp wide and shares that space with a symbol and a
        // unit, and an amount is quicker to correct than to re-enter.
        clearable = false,
        enabled = enabled,
    )
}

/**
 * The same amount field, bound to a `Double` rather than to text.
 *
 * This is what the Zakat calculator and the Zakat settings screen each used to keep a private
 * copy of — `AmountField` and `PriceField`, byte-for-byte the same nineteen lines, including the
 * same two comments explaining the same guard. One of them was going to be fixed without the
 * other eventually.
 *
 * The text is **local state**, and that is the whole point. A field that parsed every keystroke
 * straight to a `Double` and re-rendered the result turned "10." into "10" before the next digit
 * landed, so a decimal amount was literally unenterable — and a per-gram silver price is nothing
 * but decimals.
 *
 * The sync back the other way is guarded: an incoming [value] only overwrites the text when it
 * disagrees with what the text already parses to. Without that guard, the ViewModel echoing back
 * the user's own keystroke would erase the trailing point as fast as it was typed — while
 * "Clear all" and a restored calculation, which genuinely differ, still win.
 */
@Composable
fun NimazAmountField(
    value: Double,
    onValueChange: (Double) -> Unit,
    modifier: Modifier = Modifier,
    currencySymbol: String? = null,
    unitSuffix: String? = null,
    enabled: Boolean = true,
    placeholder: String = "0.00",
) {
    var text by rememberSaveable { mutableStateOf(amountToInput(value)) }
    LaunchedEffect(value) {
        if (parseAmountInput(text) != value) text = amountToInput(value)
    }
    NimazAmountInput(
        value = text,
        onValueChange = { next ->
            text = next
            onValueChange(parseAmountInput(next))
        },
        modifier = modifier,
        currencySymbol = currencySymbol,
        unitSuffix = unitSuffix,
        enabled = enabled,
        placeholder = placeholder,
    )
}

@Composable
private fun NimazAmountInputShowcase() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Empty, so the muted placeholder is visible rather than assumed.
        NimazAmountInput(value = "", onValueChange = {}, currencySymbol = "€")
        NimazAmountInput(value = "42,180.50", onValueChange = {}, currencySymbol = "€")
        // Mid-typing: the trailing point the old field could not hold.
        NimazAmountInput(value = "1,284.", onValueChange = {}, currencySymbol = "£")
        // A weight, not money: the unit follows the number rather than leading it.
        NimazAmountInput(
            value = "87.48",
            onValueChange = {},
            unitSuffix = "g",
            placeholder = "0",
        )
        NimazAmountInput(
            value = "65.00",
            onValueChange = {},
            currencySymbol = "$",
            enabled = false,
        )
    }
}

@Preview(showBackground = true, widthDp = 360, name = "Amount input — Light")
@Composable
private fun NimazAmountInputLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) {
        NimazAmountInputShowcase()
    }
}

@Preview(
    showBackground = true, widthDp = 360, name = "Amount input — Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
@Composable
private fun NimazAmountInputDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) {
        NimazAmountInputShowcase()
    }
}
