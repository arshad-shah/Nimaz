package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Flag
import com.arshadshah.nimaz.presentation.components.atoms.NimazDivider
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import com.arshadshah.nimaz.domain.model.JuzStart
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButtonSize
import com.arshadshah.nimaz.presentation.components.organisms.getJuzName
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.RevelationType
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.presentation.components.atoms.ArabicText
import com.arshadshah.nimaz.presentation.components.atoms.ArabicTextSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadge
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeEmphasis
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazProgressSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazProgressTrack
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.components.atoms.ShamsaMedallion
import com.arshadshah.nimaz.presentation.theme.NimazTheme

private val SurahNumberSlotWidth = 40.dp
private val SurahNumberSlotSpacing = 10.dp

/** Between the parts of the meta line — punctuation, not prose, so it is not translated. */
private const val MetaSeparator = " · "

/**
 * One surah in Browse (approved layout, Nimaz-browse-list): a medallion; the name and the Arabic
 * name on the top line; then a full line of its own for where it was revealed, its length and
 * the pages it is printed on; then, inside the same card, one slim line for each juz that opens
 * partway through it.
 *
 * The details used to share the name's line and ended "p. 2 · Ju…" on a phone. A juz that opens
 * mid-surah (juz 2 at 2:142) had nowhere to go in a list headed only where a surah starts, so it
 * did not appear at all; now it is a line in the card of the surah it opens in, with the verse
 * and its opening words, and tapping it opens the juz.
 *
 * @param pages the pages the surah is printed on in the *active* edition, first to last — a
 *   single page reads "page 1", more read "pages 2–49". Null omits it.
 * @param juzInside the juz that open partway through this surah, in order.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SurahListItem(
    surah: Surah,
    onClick: () -> Unit,
    onInfoClick: () -> Unit = {},
    showInfo: Boolean = true,
    khatamReadCount: Int = 0,
    khatamTotalAyahs: Int = 0,
    isKhatamActive: Boolean = false,
    isSelected: Boolean = false,
    pages: IntRange? = null,
    juzInside: List<JuzStart> = emptyList(),
    onJuzClick: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isComplete = isKhatamActive && khatamTotalAyahs > 0 && khatamReadCount == khatamTotalAyahs
    val isMeccan = surah.revelationType == RevelationType.MECCAN

    NimazCard(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isSelected) Modifier.border(
                    width = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(14.dp)
                ) else Modifier
            ),
        style = NimazCardStyle.OUTLINED,
        selected = isSelected,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 64.dp)
                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(SurahNumberSlotWidth),
                    contentAlignment = Alignment.Center
                ) {
                    if (isComplete) {
                        NimazIcon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = stringResource(R.string.quran_home_completed),
                            variant = NimazIconVariant.PRIMARY,
                            iconSize = 30.dp
                        )
                    } else {
                        ShamsaMedallion(
                            number = surah.number,
                            size = SurahNumberSlotWidth
                        )
                    }
                }

                Spacer(modifier = Modifier.width(SurahNumberSlotSpacing))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // The name and the Arabic name share the top line; the name gives way
                    // ("…") before the Arabic does.
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = surah.nameEnglish,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        ArabicText(
                            text = surah.nameArabic,
                            size = ArabicTextSize.SMALL,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    // The details get a full line of their own, so nothing is cut off.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Revelation stays a chip — it is a category, not a measurement, and
                        // the pair is deliberate: gold for the sanctuary at Makkah, green for
                        // Madinah.
                        NimazBadge(
                            text = if (isMeccan) stringResource(R.string.quran_home_makkah)
                            else stringResource(R.string.quran_home_madinah),
                            size = NimazBadgeSize.SMALL,
                            tone = if (isMeccan) NimazTone.WARNING else NimazTone.SUCCESS,
                            emphasis = NimazBadgeEmphasis.SOFT
                        )
                        val verses = pluralStringResource(
                            R.plurals.quran_home_verses_count,
                            surah.ayahCount,
                            surah.ayahCount
                        )
                        val pageText = when {
                            pages == null || pages.first <= 0 -> null
                            pages.first == pages.last ->
                                stringResource(R.string.quran_browse_page_one, pages.first)

                            else -> stringResource(
                                R.string.quran_browse_pages_span, pages.first, pages.last
                            )
                        }
                        Text(
                            text = listOfNotNull(verses, pageText).joinToString(MetaSeparator),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (showInfo) {
                    NimazIconButton(
                        icon = Icons.Default.Info,
                        onClick = onInfoClick,
                        contentDescription = stringResource(
                            R.string.quran_browse_about_surah, surah.nameEnglish
                        ),
                        size = NimazIconButtonSize.LARGE,
                        colors = IconButtonDefaults.iconButtonColors(
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                }
            }

            if (isKhatamActive && khatamTotalAyahs > 0 && khatamReadCount > 0) {
                NimazProgressTrack(
                    progress = khatamReadCount.toFloat() / khatamTotalAyahs,
                    tone = if (isComplete) NimazTone.ACCENT else NimazTone.SUCCESS,
                    size = NimazProgressSize.THIN,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
                )
            }

            juzInside.forEach { start ->
                NimazDivider(modifier = Modifier.padding(horizontal = 12.dp))
                JuzInsideSurahLine(start = start, onClick = { onJuzClick(start.juz) })
            }
        }
    }
}

/**
 * A juz that opens partway through the surah above it: "Juz 2  starts at 2:142" and the juz's
 * opening words. Tapping it opens the juz.
 */
@Composable
private fun JuzInsideSurahLine(start: JuzStart, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable(
                onClickLabel = stringResource(R.string.quran_browse_open_juz, start.juz),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NimazIcon(
            imageVector = Icons.Default.Flag,
            contentDescription = null,
            variant = NimazIconVariant.PRIMARY,
            iconSize = 16.dp,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.quran_home_juz_indicator, start.juz),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(
                R.string.quran_browse_juz_starts_at, start.surahNumber, start.ayahNumber
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        ArabicText(
            text = getJuzName(start.juz),
            size = ArabicTextSize.SMALL,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SurahListItemPreview() {
    NimazTheme {
        SurahListItem(
            surah = Surah(
                number = 1,
                nameArabic = "الفاتحة",
                nameEnglish = "Al-Fatihah",
                nameTransliteration = "The Opening",
                revelationType = RevelationType.MECCAN,
                ayahCount = 7,
                orderInMushaf = 5,
                startPage = 1
            ),
            onClick = {},
            onInfoClick = {},
            pages = 1..1,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SurahListItemLongNamePreview() {
    NimazTheme {
        SurahListItem(
            surah = Surah(
                number = 58,
                nameArabic = "المجادلة",
                nameEnglish = "Al-Mujadilah",
                nameTransliteration = "The Pleading Woman",
                revelationType = RevelationType.MEDINAN,
                ayahCount = 22,
                orderInMushaf = 105,
                startPage = 542
            ),
            onClick = {},
            onInfoClick = {},
            pages = 542..545,
        )
    }
}
