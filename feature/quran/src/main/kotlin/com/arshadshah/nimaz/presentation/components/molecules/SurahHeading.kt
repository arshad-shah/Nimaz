package com.arshadshah.nimaz.presentation.components.molecules

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.RevelationType
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.presentation.components.atoms.ArabicText
import com.arshadshah.nimaz.presentation.components.atoms.ArabicTextSize
import com.arshadshah.nimaz.presentation.components.atoms.DiamondFloret
import com.arshadshah.nimaz.presentation.components.atoms.toArabicNumber
import com.arshadshah.nimaz.presentation.foundation.text.BISMILLAH_TEXT
import com.arshadshah.nimaz.presentation.theme.AmiriFontFamily
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.QuranSurfaceColors
import com.arshadshah.nimaz.presentation.theme.ThemeMode

/** How the Basmala under a [SurahHeading] is set — each mode keeps the line it always had. */
enum class SurahHeadingBasmalah {
    /** None: the 16-line Mushaf gives the Basmala a line of its own in the layout. */
    NONE,

    /** The verse list's: gold, large, between two diamond florets. */
    LIST,

    /** The continuous Mushaf page's: page ink, held back, one size down. */
    PAGE,
}

/**
 * A surah's opening, the way a printed Mushaf frames it — **one heading for both reading
 * modes**, so the verse list and the Mushaf page can never drift apart.
 *
 * A dark-green framed box with a gold rule and a teal inner hairline; the surah's name in gold
 * between two gold rules; and, inset at the two ends, the details a printed Mushaf prints in
 * the heading: "مكية" or "مدنية" on the right, and "آياتها ٦٠" with "ركوعاتها ٦" under it on
 * the left, in Arabic-Indic digits. The box reads right-to-left whatever the app's language,
 * because it is part of the Arabic page.
 *
 * The frame's height is the old ruled heading's (53.5dp at the default font scale): the name is
 * set at [ArabicTextSize.SMALL] with the same 9dp above and below it, and the panels — their
 * text a size below the prototype's 13px and 10.5px, which in Amiri would stand taller than the
 * name — fill that height rather than setting it. So on the 16-line Mushaf, where every line keeps its rhythm,
 * the heading takes exactly the slot it always did (`SurahHeadingTest` pins it).
 *
 * A screen reader hears it as one heading: "Al-Baqara, Revealed in Madinah, 286 Verses,
 * 40 rukūʿ".
 *
 * [basmalah] picks the line under the frame; it is never drawn for Al-Fātiḥah (the Basmala is
 * its first verse) or At-Tawbah (which has none).
 */
@Composable
fun SurahHeading(
    surah: Surah,
    basmalah: SurahHeadingBasmalah,
    modifier: Modifier = Modifier,
) {
    val gold = QuranSurfaceColors.frameGold
    val revelation = stringResource(
        when (surah.revelationType) {
            RevelationType.MECCAN -> R.string.surah_info_revealed_in_makkah
            RevelationType.MEDINAN -> R.string.surah_info_revealed_in_madinah
        }
    )
    val spoken = listOfNotNull(
        surah.nameEnglish,
        revelation,
        pluralStringResource(R.plurals.quran_home_verses_count, surah.ayahCount, surah.ayahCount),
        surah.rukuCount.takeIf { it > 0 }
            ?.let { pluralStringResource(R.plurals.surah_heading_rukus_count, it, it) },
    ).joinToString(", ")

    Column(modifier = modifier.fillMaxWidth()) {
        SurahHeadingFrame(
            arabicName = surah.nameArabic,
            revelationLabel = revelationLabelArabic(surah.revelationType),
            versesLabel = versesLabelArabic(surah.ayahCount),
            rukusLabel = rukusLabelArabic(surah.rukuCount),
            gold = gold,
            modifier = Modifier.semantics(mergeDescendants = true) {
                heading()
                contentDescription = spoken
            },
        )

        if (surah.number != 1 && surah.number != 9) {
            when (basmalah) {
                SurahHeadingBasmalah.NONE -> Unit
                SurahHeadingBasmalah.LIST -> ListBasmalah(
                    color = gold,
                    modifier = Modifier.padding(top = 16.dp),
                )
                SurahHeadingBasmalah.PAGE -> ArabicText(
                    text = BISMILLAH_TEXT,
                    size = ArabicTextSize.MEDIUM,
                    // Slightly held back from the body ink: the Basmala opens the surah, it is
                    // not one of its verses.
                    color = QuranSurfaceColors.paperInk.copy(alpha = 0.85f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                )
            }
        }
    }
}

/** "مكية" / "مدنية" — the words a printed Mushaf's heading uses. */
internal fun revelationLabelArabic(type: RevelationType): String = when (type) {
    RevelationType.MECCAN -> "مكية"
    RevelationType.MEDINAN -> "مدنية"
}

/** "آياتها ٢٨٦" — its verses, in Arabic-Indic digits. */
internal fun versesLabelArabic(count: Int): String = "آياتها ${toArabicNumber(count)}"

/** "ركوعاتها ٤٠" — its rukūʿ, or null when the content carries no count for the surah. */
internal fun rukusLabelArabic(count: Int): String? =
    count.takeIf { it > 0 }?.let { "ركوعاتها ${toArabicNumber(it)}" }

private val FrameShape = RoundedCornerShape(10.dp)
private val PanelShape = RoundedCornerShape(6.dp)

/** Tags for the two end panels, for tests. */
internal const val SURAH_HEADING_REVELATION_TAG = "surah_heading_revelation"
internal const val SURAH_HEADING_COUNTS_TAG = "surah_heading_counts"

@Composable
private fun SurahHeadingFrame(
    arabicName: String,
    revelationLabel: String,
    versesLabel: String,
    rukusLabel: String?,
    gold: Color,
    modifier: Modifier = Modifier,
) {
    val hairline = NimazColors.Primary400.copy(alpha = 0.55f)
    // A printed heading is part of the Arabic page: it reads right to left in every app
    // language, so "مكية" is always on the right.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                // The panels fill the name's height rather than set it, which is what keeps the
                // frame at the old ruled heading's height (see SurahHeading).
                .height(IntrinsicSize.Min)
                .clip(FrameShape)
                .background(Brush.verticalGradient(listOf(NimazColors.Primary800, NimazColors.Primary950)))
                .border(1.4.dp, gold, FrameShape)
                .drawWithContent {
                    drawContent()
                    // The teal echo stroke, 3dp inside the gold.
                    val inset = 3.dp.toPx()
                    drawRoundRect(
                        color = hairline,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2, size.height - inset * 2),
                        cornerRadius = CornerRadius(7.dp.toPx()),
                        style = Stroke(0.9.dp.toPx()),
                    )
                }
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeadingPanel(gold, Modifier.testTag(SURAH_HEADING_REVELATION_TAG)) {
                PanelText(revelationLabel, gold, 12.sp)
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    // 5 + 4 = the old heading's 9dp above and below the name.
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GoldRule(gold)
                ArabicText(
                    text = arabicName,
                    size = ArabicTextSize.SMALL,
                    color = gold,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                GoldRule(gold)
            }
            HeadingPanel(gold, Modifier.testTag(SURAH_HEADING_COUNTS_TAG)) {
                PanelText(versesLabel, gold, 12.sp)
                rukusLabel?.let { PanelText(it, gold.copy(alpha = gold.alpha * 0.85f), 9.5.sp) }
            }
        }
    }
}

/** A rule fading in and out of gold, either side of the name. */
@Composable
private fun RowScope.GoldRule(gold: Color) {
    Box(
        Modifier
            .weight(1f)
            .height(1.dp)
            .background(Brush.horizontalGradient(listOf(Color.Transparent, gold, Color.Transparent)))
    )
}

/** A small inset panel at one end of the frame. */
@Composable
private fun HeadingPanel(
    gold: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .widthIn(min = 58.dp)
            .clip(PanelShape)
            .background(NimazColors.Primary950.copy(alpha = 0.75f))
            .border(1.dp, gold.copy(alpha = 0.7f), PanelShape)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) { content() }
}

@Composable
private fun PanelText(text: String, color: Color, size: TextUnit) {
    ArabicText(
        text = text,
        color = color,
        maxLines = 1,
        // The heading speaks for itself as one sentence (see SurahHeading); the Arabic panels
        // would only repeat it.
        modifier = Modifier.semantics { hideFromAccessibility() },
        style = TextStyle(
            fontFamily = AmiriFontFamily,
            // The face's own leading (about 1.8em in Amiri), not a set line height: the two
            // lines must fit the frame's 43.5dp inside, at 12sp and 9.5sp they take about 42.
            fontSize = size,
            textAlign = TextAlign.Center,
            color = color,
        ),
    )
}

/**
 * The verse list's Basmala, unchanged from the illuminated header it used to sit under: a plain
 * centred line flanked by two small diamond florets.
 */
@Composable
private fun ListBasmalah(color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DiamondFloret(color = color)
        ArabicText(
            text = BISMILLAH_TEXT,
            size = ArabicTextSize.LARGE,
            color = color,
        )
        DiamondFloret(color = color)
    }
}

// Sample data shared by header/page previews.
internal val sampleSurahFatihah = Surah(
    number = 1,
    nameArabic = "الفاتحة",
    nameEnglish = "Al-Fatihah",
    nameTransliteration = "The Opening",
    revelationType = RevelationType.MECCAN,
    ayahCount = 7,
    orderInMushaf = 1,
    rukuCount = 1,
)

internal val sampleSurahBaqarah = Surah(
    number = 2,
    nameArabic = "البقرة",
    nameEnglish = "Al-Baqarah",
    nameTransliteration = "The Cow",
    revelationType = RevelationType.MEDINAN,
    ayahCount = 286,
    orderInMushaf = 2,
    rukuCount = 40,
)

@Preview(showBackground = true, widthDp = 380, name = "SurahHeading — Light")
@Composable
private fun SurahHeadingLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) {
        Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
            SurahHeading(sampleSurahFatihah, SurahHeadingBasmalah.LIST)
            SurahHeading(sampleSurahBaqarah, SurahHeadingBasmalah.LIST)
            SurahHeading(sampleSurahBaqarah, SurahHeadingBasmalah.PAGE)
        }
    }
}

@Preview(
    showBackground = true, widthDp = 380, name = "SurahHeading — Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
@Composable
private fun SurahHeadingDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) {
        Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
            SurahHeading(sampleSurahFatihah, SurahHeadingBasmalah.LIST)
            SurahHeading(sampleSurahBaqarah, SurahHeadingBasmalah.PAGE)
        }
    }
}
