package com.arshadshah.nimaz.presentation.components.organisms

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.domain.model.Ayah
import com.arshadshah.nimaz.domain.model.Surah
import com.arshadshah.nimaz.presentation.components.molecules.AyahMarkers
import com.arshadshah.nimaz.presentation.components.molecules.AyahTooltip
import com.arshadshah.nimaz.presentation.components.molecules.MushafContinuousText
import com.arshadshah.nimaz.presentation.components.molecules.QuranFrame
import com.arshadshah.nimaz.presentation.components.molecules.QuranFrameVariant
import com.arshadshah.nimaz.presentation.components.molecules.RuledSurahHeading
import com.arshadshah.nimaz.presentation.components.molecules.sampleFatihahAyahs
import com.arshadshah.nimaz.presentation.components.molecules.sampleSurahBaqarah
import com.arshadshah.nimaz.presentation.components.molecules.sampleSurahFatihah
import com.arshadshah.nimaz.presentation.theme.AmiriFontFamily
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.QuranSurfaceColors
import com.arshadshah.nimaz.presentation.theme.ThemeMode

/**
 * Main Mushaf page component.
 *
 * Flow:
 *   Ayah tap → inline highlight + the verse popup ([AyahTooltip]) above the verse, or below it
 *          when there is no room, its beak on the word touched
 *          → Play from here, Tafseer, Bookmark, Share, More
 *          → More → the host's `AyahActionSheet` ([onMoreClick])
 *   The popup closes on a tap outside it, a scroll of the page, or a turn of the page.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MushafPage(
    pageNumber: Int,
    ayahs: List<Ayah>,
    surahMap: Map<Int, Surah>,
    modifier: Modifier = Modifier,
    arabicFontSize: Float = 28f,
    arabicFontFamily: FontFamily = AmiriFontFamily,
    highlightedAyahId: Int? = null,
    /** Scroll the page so [highlightedAyahId] stays in view — the reader's follow-along. */
    followHighlight: Boolean = false,
    showTajweed: Boolean = false,
    tajweedUnderline: Boolean = false,
    onBookmarkClick: (Ayah) -> Unit = {},
    onPlayClick: (Ayah) -> Unit = {},
    onShareClick: (Ayah) -> Unit = {},
    onTafseerClick: (Ayah) -> Unit = {},
    /** The popup's More: open the full verse sheet for this verse. */
    onMoreClick: (Ayah) -> Unit = {},
    /**
     * The reader's marks by ayah id, drawn beside each verse's end marker (#718), and the
     * popup's bookmark state. `null` when the host tracks none: no marks, and the popup falls
     * back to the [Ayah]'s own flag — which is stamped when the page is fetched, so a host that
     * can toggle bookmarks should pass this.
     */
    ayahMarkers: Map<Int, AyahMarkers>? = null,
) {
    // The popup and its actions — shared with MushafLinePage, which draws a different page and
    // means the same thing by a tap.
    val actions = rememberMushafAyahActionsState()
    val page = rememberMushafPopupHost(actions)
    // Rule tapped in the reader → show its legend entry (#294 tap-to-explain).
    var tappedRuleCode by remember { mutableStateOf<String?>(null) }

    // Group ayahs by surah
    val ayahsBySurah = remember(ayahs) {
        ayahs.groupBy { it.surahNumber }
    }

    val scrollState = rememberScrollState()
    // Scrolling the page moves the verse out from under the popup, so it closes.
    DismissOnScroll(scrollState, actions)

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned(page::onPlaced)
            .dismissAyahPopupOnTouch(actions)
    ) {
        // Mushaf frame fills all available space; content scrolls inside
        QuranFrame(
            variant = QuranFrameVariant.READER,
            number = pageNumber,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(vertical = 8.dp)
            ) {
                ayahsBySurah.forEach { (surahNumber, surahAyahs) ->
                    val surah = surahMap[surahNumber]
                    val isNewSurah = surahAyahs.firstOrNull()?.ayahNumber == 1

                    if (isNewSurah && surah != null) {
                        // Ruled, not the cartouche: the page is paper, and the cartouche is a
                        // teal-and-gold plaque that reads as a card dropped into the text
                        // block. See `RuledSurahHeading`.
                        RuledSurahHeading(
                            surah = surah,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            showBismillah = surahNumber != 1 && surahNumber != 9
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Box {
                        MushafContinuousText(
                            ayahs = surahAyahs,
                            onAyahClick = { ayah, tap -> page.show(ayah, tap) },
                            highlightedAyahId = highlightedAyahId,
                            followHighlight = followHighlight,
                            selectedAyahId = actions.tooltipAyah?.id,
                            arabicFontSize = arabicFontSize,
                            arabicFontFamily = arabicFontFamily,
                            showTajweed = showTajweed,
                            tajweedUnderline = tajweedUnderline,
                            onRuleTap = { code -> tappedRuleCode = code },
                            // Ink on paper, not `ayahInk`: the page's ground is the warm cream
                            // `paper` register now, and the app's text colour is mixed for a
                            // card.
                            textColor = QuranSurfaceColors.paperInk,
                            ayahMarkers = ayahMarkers.orEmpty(),
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }

        MushafAyahActions(
            state = actions,
            onPlayClick = onPlayClick,
            onBookmarkClick = onBookmarkClick,
            onShareClick = onShareClick,
            onTafseerClick = onTafseerClick,
            onMoreClick = onMoreClick,
            isBookmarked = { ayah -> ayahMarkers.isBookmarked(ayah) },
        )
    }

    // Tajweed rule explanation (tap a coloured word) — #294.
    tappedRuleCode?.let { code ->
        TajweedRuleSheet(
            ruleCode = code,
            onDismiss = { tappedRuleCode = null }
        )
    }
}

// ==================== PREVIEWS ====================

@Preview(showBackground = true, name = "Mushaf Page - Al-Fatihah (Light)")
@Composable
private fun MushafPageLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) {
        MushafPage(
            pageNumber = 604,
            ayahs = sampleFatihahAyahs,
            surahMap = mapOf(1 to sampleSurahFatihah),
            arabicFontSize = 28f
        )
    }
}

@Preview(
    showBackground = true,
    backgroundColor = 0xFF0A0A08,
    name = "Mushaf Page - Al-Fatihah (Dark)"
)
@Composable
private fun MushafPageDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) {
        MushafPage(
            pageNumber = 604,
            ayahs = sampleFatihahAyahs,
            surahMap = mapOf(1 to sampleSurahFatihah),
            arabicFontSize = 28f
        )
    }
}

@Preview(showBackground = true, name = "Mushaf Page - With Highlight")
@Composable
private fun MushafPageWithHighlightPreview() {
    NimazTheme {
        MushafPage(
            pageNumber = 1,
            ayahs = sampleFatihahAyahs,
            surahMap = mapOf(1 to sampleSurahFatihah),
            arabicFontSize = 28f,
            highlightedAyahId = 3
        )
    }
}

@Preview(showBackground = true, name = "Mushaf Page - Multi-Surah")
@Composable
private fun MushafPageMultiSurahPreview() {
    NimazTheme {
        val multiSurahAyahs = sampleFatihahAyahs + sampleBaqarahFirstAyahs
        MushafPage(
            pageNumber = 2,
            ayahs = multiSurahAyahs,
            surahMap = mapOf(1 to sampleSurahFatihah, 2 to sampleSurahBaqarah),
            arabicFontSize = 28f
        )
    }
}

private val sampleBaqarahFirstAyahs = listOf(
    Ayah(
        id = 8, surahNumber = 2, ayahNumber = 1,
        textArabic = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ الٓمٓ",
        textSimple = "الم",
        juzNumber = 1, hizbNumber = 1, rubNumber = 1, pageNumber = 2,
        sajdaType = null, sajdaNumber = null,
        translation = "Alif, Lam, Meem.",
        isBookmarked = false
    ),
    Ayah(
        id = 9, surahNumber = 2, ayahNumber = 2,
        textArabic = "ذَٰلِكَ ٱلْكِتَٰبُ لَا رَيْبَ فِيهِ هُدًى لِّلْمُتَّقِينَ",
        textSimple = "ذلك الكتاب لا ريب فيه هدى للمتقين",
        juzNumber = 1, hizbNumber = 1, rubNumber = 1, pageNumber = 2,
        sajdaType = null, sajdaNumber = null,
        translation = "This is the Book about which there is no doubt, a guidance for those conscious of Allah.",
        isBookmarked = false
    ),
    Ayah(
        id = 10, surahNumber = 2, ayahNumber = 3,
        textArabic = "ٱلَّذِينَ يُؤْمِنُونَ بِٱلْغَيْبِ وَيُقِيمُونَ ٱلصَّلَوٰةَ وَمِمَّا رَزَقْنَٰهُمْ يُنفِقُونَ",
        textSimple = "الذين يؤمنون بالغيب ويقيمون الصلاة ومما رزقناهم ينفقون",
        juzNumber = 1, hizbNumber = 1, rubNumber = 1, pageNumber = 2,
        sajdaType = null, sajdaNumber = null,
        translation = "Who believe in the unseen, establish prayer, and spend out of what We have provided for them.",
        isBookmarked = false
    )
)