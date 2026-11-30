package com.arshadshah.nimaz.presentation.components.atoms

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.domain.model.QaidaMarks
import com.arshadshah.nimaz.presentation.theme.AmiriFontFamily
import com.arshadshah.nimaz.presentation.theme.QaidaMarkColors
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode

/**
 * Renders a Qaida cell with **only the mark its lesson teaches** coloured, so a child sees the
 * one thing the lesson is about (owner-approved Qaida rebuild):
 *  - fatha, fathatayn, standing fatha → red ("a")
 *  - kasra, kasratayn, standing kasra → blue ("i")
 *  - damma, dammatayn, inverted damma → green ("u")
 *  - madd / leen letters → orange, sukoon → purple, shadda → amber
 *
 * [highlightGroup] is the cell's `highlight_group` from the content; `QaidaMarks` decides which
 * characters carry the taught mark and [QaidaMarkColors] which colour it is. Everything else —
 * the letter and any mark the lesson is not teaching — keeps [baseColor].
 *
 * This used to tint *every* mark by a substring match on the group: damma shared fatha's colour,
 * lesson 5's `tanween_*` groups matched nothing (no colour at all), and the standing kasra and
 * inverted damma fell outside the tinted range.
 *
 * When [playing], the whole glyph is drawn in [playingColor] (the tile supplies the accent
 * background behind it).
 */
@Composable
fun HarakatArabicText(
    text: String,
    highlightGroup: String?,
    modifier: Modifier = Modifier,
    size: ArabicTextSize = ArabicTextSize.EXTRA_LARGE,
    baseColor: Color = MaterialTheme.colorScheme.onSurface,
    playing: Boolean = false,
    playingColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    val mark = QaidaMarks.forGroup(highlightGroup)
    val markColor = mark?.let { QaidaMarkColors.of(it.family) } ?: baseColor
    val annotated = qaidaAnnotatedText(
        text = text,
        highlighted = QaidaMarks.highlights(text, mark),
        baseColor = if (playing) playingColor else baseColor,
        markColor = if (playing) playingColor else markColor,
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Text(
            text = annotated,
            modifier = modifier,
            style = TextStyle(
                fontFamily = AmiriFontFamily,
                fontSize = size.fontSize,
                lineHeight = size.lineHeight,
                textAlign = TextAlign.Center,
                textDirection = TextDirection.Rtl,
            ),
        )
    }
}


/**
 * [text] with the characters at [highlighted] in [markColor] and the rest in [baseColor].
 * Colour spans do not affect Arabic shaping, so a coloured madd letter still joins its word.
 */
internal fun qaidaAnnotatedText(
    text: String,
    highlighted: Set<Int>,
    baseColor: Color,
    markColor: Color,
): AnnotatedString = buildAnnotatedString {
    text.forEachIndexed { index, ch ->
        withStyle(SpanStyle(color = if (index in highlighted) markColor else baseColor)) { append(ch) }
    }
}

// ==================== PREVIEWS ====================

/**
 * Shows the same letter with each [highlightGroup] so the red/blue/green vowel colours are
 * visible, plus the [playing] state.
 */
@Composable
private fun HarakatArabicTextShowcase() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        HarakatArabicText(text = "بَ", highlightGroup = "fatha")
        HarakatArabicText(text = "بُ", highlightGroup = "damma")
        HarakatArabicText(text = "بِ", highlightGroup = "kasra")
        HarakatArabicText(text = "بَا", highlightGroup = null)
        HarakatArabicText(text = "بَ", highlightGroup = "fatha", playing = true)
    }
}

@Preview(showBackground = true, name = "Harakat Arabic Text — Light")
@Composable
private fun HarakatArabicTextLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) {
        HarakatArabicTextShowcase()
    }
}

@Preview(
    showBackground = true, name = "Harakat Arabic Text — Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
@Composable
private fun HarakatArabicTextDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) {
        HarakatArabicTextShowcase()
    }
}
