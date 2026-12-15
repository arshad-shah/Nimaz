package com.arshadshah.nimaz.presentation.components.molecules

import android.content.res.Configuration
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.atoms.NavArrowDirection
import com.arshadshah.nimaz.presentation.components.atoms.NimazButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcons
import com.arshadshah.nimaz.presentation.components.atoms.NimazNavArrowButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazProgressLine
import com.arshadshah.nimaz.presentation.components.atoms.NimazProgressLineThickness
import com.arshadshah.nimaz.presentation.components.atoms.NimazProgressSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazProgressTrack
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode

/** The open row's height: the 36dp page arrows with 4dp above and below. */
val NimazReaderPositionRowHeight: Dp = 44.dp

/** Test tags for the parts of a [NimazReaderPositionRow]. */
object NimazReaderPositionRowTags {
    const val ROW = "nimaz_reader_position_row"
    const val LINE = "nimaz_reader_position_row_line"
}

/**
 * Where the reader is in the book, said once, under the reader's top bar — and the control for
 * changing it.
 *
 * One slim row for every reader mode: a previous-page arrow, the place ("Juz 1 · Page 4") as a
 * button that opens the reader's Go to sheet, a thin track for how far through the surah the
 * reader is, and a next-page arrow. While the reader reads on, the row folds to a bare
 * [NimazProgressLine] along its bottom edge ([collapsed]); the caller lays the row out *above*
 * the content, so the content takes the freed height and nothing is ever drawn over the text.
 * [com.arshadshah.nimaz.presentation.foundation.reader.rememberNimazCollapseOnScroll] supplies
 * the state that folds it.
 *
 * The arrows keep their reading direction in every mode — ‹ is the previous page, › the next —
 * and say so to TalkBack ("Previous page", "Next page"). The label reads as one button,
 * [goToContentDescription] ("Go to, Juz 1, Page 4"), so the place and what tapping it does are
 * heard together.
 *
 * @param label the place, e.g. "Juz 1 · Page 4".
 * @param progress how far through the surah on screen, `0f..1f`.
 * @param goToContentDescription what TalkBack hears for the label button.
 * @param progressContentDescription what the track measures; the folded line reports it as a
 *   progress bar, since it is then the row's only content.
 * @param collapsed whether the row is folded to its 3dp line. Animated with the theme's motion
 *   scheme either way.
 */
@Composable
fun NimazReaderPositionRow(
    label: String,
    progress: Float,
    onLabelClick: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    goToContentDescription: String,
    modifier: Modifier = Modifier,
    previousEnabled: Boolean = true,
    nextEnabled: Boolean = true,
    collapsed: Boolean = false,
    progressContentDescription: String = stringResource(R.string.reader_position_surah_progress),
) {
    val height by animateDpAsState(
        targetValue = if (collapsed) NimazProgressLineThickness else NimazReaderPositionRowHeight,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "positionRowHeight",
    )
    val openness by animateFloatAsState(
        targetValue = if (collapsed) 0f else 1f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "positionRowOpenness",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clipToBounds()
            .background(MaterialTheme.colorScheme.background)
            .testTag(NimazReaderPositionRowTags.ROW),
    ) {
        // The controls are composed only while any of them shows, so a folded row offers
        // TalkBack nothing it cannot see.
        if (!collapsed || openness > 0f) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(NimazReaderPositionRowHeight)
                    .alpha(openness)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NimazNavArrowButton(
                    direction = NavArrowDirection.PREVIOUS,
                    onClick = onPrevious,
                    enabled = previousEnabled && !collapsed,
                    contentDescription = stringResource(R.string.cd_previous_page),
                    size = ArrowSize,
                )
                NimazButton(
                    text = label,
                    onClick = onLabelClick,
                    variant = NimazButtonVariant.TEXT,
                    size = NimazButtonSize.SMALL,
                    trailingIcon = NimazIcons.Expand,
                    enabled = !collapsed,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = goToContentDescription
                        role = Role.Button
                        onClick {
                            onLabelClick()
                            true
                        }
                    },
                )
                NimazProgressTrack(
                    progress = progress,
                    size = NimazProgressSize.THIN,
                    wave = false,
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                    fillColor = MaterialTheme.colorScheme.primary,
                    contentDescription = progressContentDescription,
                    modifier = Modifier.weight(1f),
                )
                NimazNavArrowButton(
                    direction = NavArrowDirection.NEXT,
                    onClick = onNext,
                    enabled = nextEnabled && !collapsed,
                    contentDescription = stringResource(R.string.cd_next_page),
                    size = ArrowSize,
                )
            }
        }
        if (collapsed || openness < 1f) {
            NimazProgressLine(
                progress = progress,
                contentDescription = progressContentDescription.takeIf { collapsed },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .alpha(1f - openness)
                    .testTag(NimazReaderPositionRowTags.LINE),
            )
        }
    }
}

/** The page arrows' drawn size; Material keeps their touch area at 48dp. */
private val ArrowSize = 36.dp

// ==================== PREVIEWS ====================

@Composable
private fun NimazReaderPositionRowShowcase() {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .wrapContentHeight()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NimazReaderPositionRow(
            label = "Juz 1 • Page 4",
            progress = 0.08f,
            onLabelClick = {},
            onPrevious = {},
            onNext = {},
            goToContentDescription = "Go to, Juz 1, Page 4",
        )
        NimazReaderPositionRow(
            label = "Juz 1 • Page 1",
            progress = 0f,
            onLabelClick = {},
            onPrevious = {},
            onNext = {},
            goToContentDescription = "Go to, Juz 1, Page 1",
            previousEnabled = false,
        )
        NimazReaderPositionRow(
            label = "Juz 3 • Page 42",
            progress = 0.6f,
            onLabelClick = {},
            onPrevious = {},
            onNext = {},
            goToContentDescription = "Go to, Juz 3, Page 42",
            collapsed = true,
        )
    }
}

@Preview(showBackground = true, widthDp = 360, name = "Reader position row — Light")
@Composable
private fun NimazReaderPositionRowLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) { NimazReaderPositionRowShowcase() }
}

@Preview(
    showBackground = true, widthDp = 360, name = "Reader position row — Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
@Composable
private fun NimazReaderPositionRowDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) { NimazReaderPositionRowShowcase() }
}
