package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.contextmenu.builder.item
import androidx.compose.foundation.text.contextmenu.modifier.appendTextContextMenuComponents
import androidx.compose.foundation.text.contextmenu.modifier.filterTextContextMenuComponents
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.sp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.TafseerHighlight
import com.arshadshah.nimaz.presentation.theme.ArabicTextStyles
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.PlusJakartaSansFontFamily

/** The colours a tafseer highlight may take: the stored hex, and the name shown under its swatch. */
val highlightColors: List<Pair<String, Int>> = listOf(
    "#FDE68A" to R.string.tafseer_colour_yellow,
    "#BBF7D0" to R.string.tafseer_colour_green,
    "#BFDBFE" to R.string.tafseer_colour_blue,
    "#FBCFE8" to R.string.tafseer_colour_pink,
    "#FED7AA" to R.string.tafseer_colour_orange,
)

fun parseColor(hex: String): Color = runCatching {
    Color(android.graphics.Color.parseColor(hex))
}.getOrDefault(NimazColors.Secondary)

/**
 * Compose owns selection gestures, handles, magnification and the platform context menu.
 * A read-only field exposes exact UTF-16 ranges, including repeated phrases and mixed scripts.
 */
@Composable
fun TafseerHighlightableText(
    text: String,
    highlights: List<TafseerHighlight>,
    onSelectionChange: (Int, Int) -> Unit,
    onHighlightTapped: (TafseerHighlight) -> Unit,
    clearSelectionToken: Int,
    modifier: Modifier = Modifier,
    onHighlightSelection: (Int, Int) -> Unit = { _, _ -> },
    textSize: Float = 16f,
) {
    val styled = remember(text, highlights, textSize) { styledTafseerText(text, highlights, textSize) }
    var range by remember(text, clearSelectionToken) { mutableStateOf(TextRange.Zero) }
    val selectionChanged by rememberUpdatedState(onSelectionChange)
    LaunchedEffect(range) {
        if (range.collapsed) selectionChanged(-1, -1)
        else selectionChanged(range.min, range.max)
    }
    DisposableEffect(Unit) {
        onDispose { selectionChanged(-1, -1) }
    }
    val label = stringResource(R.string.tafseer_highlight)
    val highlightSelection = {
        val selected = range
        if (!selected.collapsed) {
            val existing = highlights.firstOrNull {
                it.startOffset < selected.max && it.endOffset > selected.min
            }
            if (existing != null) onHighlightTapped(existing)
            else onHighlightSelection(selected.min, selected.max)
            range = TextRange.Zero
        }
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val focusManager = LocalFocusManager.current
    val currentHighlights by rememberUpdatedState(highlights)
    val highlightTapped by rememberUpdatedState(onHighlightTapped)
    // Back with words selected lets go of the selection, not of the whole tafseer (#800).
    BackHandler(enabled = !range.collapsed) {
        range = TextRange.Zero
        focusManager.clearFocus()
    }
    BasicTextField(
        value = TextFieldValue(styled, selection = range),
        onValueChange = { value ->
            val selection = value.selection
            if (selection.collapsed) {
                // A cursor in a read-only field is one nobody can type at, and its focus is what
                // kept a lone "Select all" bubble alive after a save (#800). Let go of both.
                // (A tap on a highlight is caught below, not here: an unfocused field's first tap
                // only takes focus and never reports a cursor.)
                range = TextRange.Zero
                focusManager.clearFocus()
            } else {
                range = selection
            }
        },
        readOnly = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = MaterialTheme.colorScheme.onSurface,
            fontFamily = PlusJakartaSansFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = textSize.sp,
            lineHeight = (textSize * 1.7f).sp,
            textDirection = TextDirection.Content,
        ),
        onTextLayout = { layout = it },
        modifier = modifier
            .then(HoldStillElement)
            // A tap on a highlight opens it (#799); before, only a long-press and a hunt through
            // the menu got back to one. Watched on the Initial pass and never consumed, so the
            // field's own long-press selection is untouched.
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val up = waitForUpOrCancellation(PointerEventPass.Initial) ?: return@awaitEachGesture
                    val quick = up.uptimeMillis - down.uptimeMillis < viewConfiguration.longPressTimeoutMillis
                    val still = (up.position - down.position).getDistance() < viewConfiguration.touchSlop
                    if (quick && still && range.collapsed) {
                        val offset = layout?.getOffsetForPosition(up.position) ?: return@awaitEachGesture
                        tappedHighlight(currentHighlights, offset)?.let(highlightTapped)
                    }
                }
            }
            // Nothing selected, nothing to offer. A long-press that lands between words leaves a
            // bare cursor, and the field then raised a menu holding only "Select all" — the
            // stray bubble of #800. Filtering every item out while the range is collapsed
            // means there is no menu to show.
            .filterTextContextMenuComponents { !range.collapsed }
            .appendTextContextMenuComponents {
                if (!range.collapsed) {
                    item(key = "tafseer-highlight", label = label) {
                        highlightSelection()
                        close()
                    }
                }
            }
            .semantics {
                if (!range.collapsed) {
                    customActions = listOf(CustomAccessibilityAction(label) {
                        highlightSelection()
                        true
                    })
                }
            },
    )
}

/**
 * Keeps the page still when a long-press starts a selection (#800): the field's bring-into-view
 * requests stop here and never reach the scrolling column.
 *
 * A long-press focuses the field, and focus makes two requests: one for the **whole field**
 * (taller than the screen, so the column scrolled its top edge up as far as the content allowed),
 * and one for the cursor at offset 0, because the selection is still empty when focus lands.
 * Either one moved the page out from under the finger — 366px on a Pixel 9. Nothing legitimate
 * is lost: dragging a selection handle makes no requests at all, and the field is touch-only.
 */
private data object HoldStillElement : ModifierNodeElement<HoldStillNode>() {
    override fun create() = HoldStillNode()
    override fun update(node: HoldStillNode) = Unit
}

private class HoldStillNode : Modifier.Node(), BringIntoViewModifierNode {
    override suspend fun bringIntoView(childCoordinates: LayoutCoordinates, boundsProvider: () -> Rect?) = Unit
}

/**
 * The highlight a tap at [offset] lands on. Both ends count: a tap on the right half of a
 * highlight's last letter puts the cursor *after* it, at `endOffset`.
 */
internal fun tappedHighlight(highlights: List<TafseerHighlight>, offset: Int): TafseerHighlight? =
    highlights.firstOrNull { offset >= it.startOffset && offset <= it.endOffset && it.startOffset < it.endOffset }

/**
 * One stretch of Arabic text, words and the gaps between them included.
 *
 * `\p{IsArabic}` alone is the Arabic *script*, and the harakat are not in it: fatha, kasra,
 * shadda, sukun and the dagger alif are script *Inherited*, and the tatweel is *Common*. Matching
 * on the script alone cut a run at every vowel mark, so a vowelled word came out as several
 * spans in two different fonts, and the letters either side of each mark stopped joining. A run
 * therefore starts on an Arabic letter and continues through marks, tatweel and the joiners, and
 * across spaces, Arabic punctuation and the ornate Qur'anic brackets to the next Arabic word.
 */
internal val ArabicRun = Regex(
    "\\p{IsArabic}[\\p{IsArabic}\\p{M}\\u0640\\u200C\\u200D]*" +
        "(?:[ \\t\\u00A0،؛؟.:!()\\uFD3E\\uFD3F\\u06DD]+\\p{IsArabic}[\\p{IsArabic}\\p{M}\\u0640\\u200C\\u200D]*)*"
)

/**
 * Whether a line of tafseer is a heading. The text arrives as plain text — the upstream HTML was
 * stripped before import, so which lines were headings is no longer recorded and has to be read
 * from the line itself: short, Latin, and not ending as a sentence does.
 *
 * That alone bolded 2,963 lines of body text across both tafseers (#776): a sentence the import
 * broke at an inline Arabic quotation (`said, "The meaning of`), so the heading above appeared
 * to run into the body; ayah glosses in parentheses; and lines ending in ";". A heading never
 * opens a quotation it does not close, never starts with "(", and never ends in ";".
 */
internal fun isTafseerHeading(line: String): Boolean {
    val text = line.trimEnd()
    return text.isNotBlank() && text.length <= 100 &&
        text.none { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.ARABIC } &&
        !text.endsWith('.') && !text.endsWith(',') && !text.endsWith(';') &&
        !text.startsWith('-') && !text.startsWith('(') &&
        text.count { it == '"' } % 2 == 0
}

/** Styles only: preserve every character so stored ranges remain valid. */
internal fun styledTafseerText(
    text: String, highlights: List<TafseerHighlight>, size: Float,
): AnnotatedString = buildAnnotatedString {
    append(text)
    // Amiri at the run's size, no letter spacing (Arabic is cursive: any spacing pulls the joined
    // letters apart, and the body style carries 0.5sp of it). The line height scales with the
    // size so a paragraph holding Arabic has room for stacked harakat — the body's 1.7x of the
    // *Latin* size left vowelled lines crowding into each other.
    val arabicStyle = ArabicTextStyles.quranMedium.let { base ->
        base.copy(
            fontSize = (size + 8f).sp,
            lineHeight = base.lineHeight * ((size + 8f) / base.fontSize.value),
            textDirection = TextDirection.Content,
        )
    }
    for (match in ArabicRun.findAll(text)) {
        // The run must be one span from end to end — a font change mid-word breaks the join.
        addStyle(arabicStyle.toSpanStyle(), match.range.first, match.range.last + 1)
    }
    var offset = 0
    text.split('\n').forEach { line ->
        if (ArabicRun.containsMatchIn(line)) {
            // Wrapped Arabic lines need room for stacked marks at the actual Arabic size.
            addStyle(arabicStyle.toParagraphStyle(), offset, offset + line.length)
        }
        if (isTafseerHeading(line)) {
            addStyle(SpanStyle(fontWeight = FontWeight.Bold), offset, offset + line.length)
        }
        offset += line.length + 1
    }
    highlights.forEach { highlight ->
        val start = highlight.startOffset.coerceIn(0, length)
        val end = highlight.endOffset.coerceIn(start, length)
        if (start < end) addStyle(SpanStyle(
            background = parseColor(highlight.color), color = NimazColors.OnSurfaceLight,
        ), start, end)
    }
}
