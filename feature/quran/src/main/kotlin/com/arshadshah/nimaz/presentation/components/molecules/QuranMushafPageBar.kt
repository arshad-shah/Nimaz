package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.presentation.components.atoms.NavArrowDirection
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazNavArrowButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazProgressLine
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.NimazTheme

@Composable
internal fun MushafPageBar(
    pageNumber: Int,
    secondPageNumber: Int? = null,
    totalPages: Int,
    ayahs: List<Ayah>,
    isKhatamActive: Boolean,
    khatamReadAyahIds: Set<Int>,
    onKhatamTogglePage: (List<Ayah>) -> Unit,
    onNavigatePrevious: () -> Unit,
    onNavigateNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val firstAyah = ayahs.firstOrNull()
    val juzNumber = firstAyah?.juz ?: 0
    // Derived from the quarter counter, never read off `Ayah.hizbNumber`: that column holds the
    // 1..240 *quarter* index in the shipped data, so page 82 reported "hizb 33" for what is
    // hizb 9. `hizbOfQuarter` divides the quarter counter down to the 1..60 hizb, and the badge
    // is simply absent on a device whose `hizb_quarters` table has not landed rather than
    // falling back to the column that lies.
    val hizbNumber = firstAyah?.takeIf { it.rubNumber > 0 }?.hizbOfQuarter ?: 0

    // The last page on screen, so a two-page spread 14–15 reads as page 15 of the book.
    val shownPage = secondPageNumber ?: pageNumber

    Surface(
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    // 2dp, not 4dp: the label no longer carries a track under it, so the row is
                    // only as tall as the 48dp arrows and the progress has its own line below.
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Next page (higher Quran page number — leftward in mushaf, so a left-pointing arrow)
                NimazNavArrowButton(
                    direction = NavArrowDirection.PREVIOUS,
                    enabled = shownPage < totalPages,
                    onClick = onNavigateNext,
                    contentDescription = stringResource(R.string.cd_next_page),
                )

                // One line, not three chips: "Page 293 · juz 15 · hizb 30". The page number leads
                // in full weight and the coordinates follow it in the muted colour, because they
                // are context for the page rather than three equal facts — which is what a row of
                // identically-weighted badges made them look like.
                PageLabel(
                    pageLabel = if (secondPageNumber != null)
                        stringResource(R.string.page_range_format, pageNumber, secondPageNumber)
                    else
                        stringResource(R.string.page_single_format, pageNumber),
                    coordinates = listOfNotNull(
                        juzNumber.takeIf { it > 0 }
                            ?.let { stringResource(R.string.khatam_juz_position, it) },
                        hizbNumber.takeIf { it > 0 }
                            ?.let { stringResource(R.string.hizb_format, it) },
                    ).joinToString(" · "),
                    modifier = Modifier.weight(1f),
                )

                // Khatam toggle for the page
                if (isKhatamActive && ayahs.isNotEmpty()) {
                    val pageAyahIds = ayahs.map { it.id }.toSet()
                    val allPageRead = pageAyahIds.all { it in khatamReadAyahIds }
                    val pageReadState = stringResource(R.string.cd_page_read)
                    val pageUnreadState = stringResource(R.string.cd_page_unread)

                    // Always a button: a page ticked by mistake can be unticked (the reader then
                    // offers Undo). It used to disable itself once the page was read.
                    NimazIconButton(
                        icon = if (allPageRead) Icons.Filled.CheckCircle
                        else Icons.Outlined.RadioButtonUnchecked,
                        onClick = { onKhatamTogglePage(ayahs) },
                        contentDescription = if (allPageRead) {
                            stringResource(R.string.cd_mark_page_unread)
                        } else {
                            stringResource(R.string.cd_mark_page_as_read)
                        },
                        colors = IconButtonDefaults.iconButtonColors(
                            contentColor = if (allPageRead) NimazColors.Success
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                        modifier = Modifier.semantics {
                            stateDescription = if (allPageRead) pageReadState else pageUnreadState
                        },
                    )
                }

                // Previous page (lower Quran page number — rightward in mushaf, so a right-pointing arrow)
                NimazNavArrowButton(
                    direction = NavArrowDirection.NEXT,
                    enabled = pageNumber > 1,
                    onClick = onNavigatePrevious,
                    contentDescription = stringResource(R.string.cd_previous_page),
                )
            }
            // Where this page sits in the whole mushaf, drawn the way the recitation player draws
            // how far through the recitation it is: one thin line along the bar's whole bottom
            // edge. The page number alone answers "which page"; it does not answer "how far in",
            // and a reader turning pages in a 604-page book wants both. Across the *active*
            // edition's count, so a 548-page IndoPak reads as full at 548, not at 604.
            NimazProgressLine(
                progress = if (totalPages > 0) shownPage.toFloat() / totalPages else 0f,
                contentDescription = stringResource(
                    R.string.mushaf_page_progress_description, shownPage, totalPages
                ),
            )
        }
    }
}

/**
 * "Page 255 · Juz 13 · Hizb 26" on one line when it fits; when it does not — a 360dp phone at
 * a large font, with the mark-read button taking its 48dp — the juz and hizb drop under the page
 * number instead of being cut to "Juz 1…". Two lines still fit inside the 48dp arrows.
 */
@Composable
private fun PageLabel(
    pageLabel: String,
    coordinates: String,
    modifier: Modifier = Modifier,
) {
    val pageStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
    val coordinateStyle = MaterialTheme.typography.labelMedium
    val separated = if (coordinates.isEmpty()) "" else " · $coordinates"
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val oneLineWidth = remember(pageLabel, separated, pageStyle, coordinateStyle, measurer) {
            measurer.measure(pageLabel, pageStyle, maxLines = 1).size.width +
                if (separated.isEmpty()) 0 else
                    measurer.measure(separated, coordinateStyle, maxLines = 1).size.width
        }
        val fitsOnOneLine = oneLineWidth <= constraints.maxWidth
        val page: @Composable () -> Unit = {
            Text(
                text = pageLabel,
                style = pageStyle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
        if (fitsOnOneLine) {
            Row(verticalAlignment = Alignment.Bottom) {
                page()
                if (separated.isNotEmpty()) {
                    Text(
                        text = separated,
                        style = coordinateStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                page()
                if (coordinates.isNotEmpty()) {
                    Text(
                        text = coordinates,
                        style = coordinateStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MushafPageBarPreview() {
    NimazTheme {
        MushafPageBar(
            pageNumber = 15,
            totalPages = 604,
            ayahs = listOf(
                Ayah(
                    id = 100,
                    surahNumber = 2,
                    ayahNumber = 94,
                    textArabic = "",
                    textSimple = "",
                    juzNumber = 1,
                    hizbNumber = 33,
                    rubNumber = 33,
                    pageNumber = 15,
                    sajdaType = null,
                    sajdaNumber = null
                )
            ),
            isKhatamActive = false,
            khatamReadAyahIds = emptySet(),
            onKhatamTogglePage = {},
            onNavigatePrevious = {},
            onNavigateNext = {}
        )
    }
}
