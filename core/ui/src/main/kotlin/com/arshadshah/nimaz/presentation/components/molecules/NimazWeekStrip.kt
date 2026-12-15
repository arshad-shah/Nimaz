package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.runtime.getValue
import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.calendar.HijriDateCalculator
import com.arshadshah.nimaz.presentation.components.atoms.NimazButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazButtonVariant
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButtonSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcons
import com.arshadshah.nimaz.presentation.components.atoms.NimazPager
import com.arshadshah.nimaz.presentation.components.atoms.NimazStatusDotSpec
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.components.atoms.rememberNimazPagerState
import com.arshadshah.nimaz.presentation.foundation.calendar.gregorianSpanLabel
import com.arshadshah.nimaz.presentation.foundation.calendar.weekStripPage
import com.arshadshah.nimaz.presentation.foundation.calendar.weekStripPageOf
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Defaults for [NimazWeekStrip]. */
object NimazWeekStripDefaults {
    /** How far back the strip pages: ten years of weeks, well past any tracker's history. */
    const val PageCount: Int = 520
}

/**
 * The Hijri month or months [days] fall in — "Jumada al-Thani – Rajab 1448" — the strip's default
 * subtitle. A caller with something more specific to say (Ramadan's day number) passes its own.
 */
fun weekStripHijriLabel(days: List<LocalDate>): String {
    val first = HijriDateCalculator.toHijri(days.first())
    val last = HijriDateCalculator.toHijri(days.last())
    return HijriDateCalculator.spanLabel(first.month, first.year, last.month, last.year)
}

/**
 * A tracker's week: seven days that **end on [anchor]** (today), paging back a week at a time.
 *
 * Built from [NimazDayRail] cells inside a [NimazPager], with a header that says which week is on
 * screen — the Gregorian month span as the title, [subtitle] (the Hijri span by default) under it
 * — and carries the way back: a "Today" pill whenever the selection is not the anchor or the strip
 * has paged away, and ‹ › buttons so paging never needs a swipe (TalkBack, switch access).
 *
 * The pager runs in reverse, so earlier weeks sit to the **left** and a swipe to the right goes
 * back in time, as on a calendar; in a right-to-left locale both flip together.
 *
 * Swiping does not change the selection — only a tap does. The strip follows the selection when it
 * moves from outside (the Today pill, a month sheet, a review banner), scrolling to its page.
 *
 * @param item builds each cell; the strip knows nothing about prayers or fasts.
 * @param onBackToAnchor raised by the Today pill, after the strip has scrolled back to page 0.
 * @param onOpenMonth makes the header a button that opens the month (a month sheet). `null` leaves
 *   the header as plain text.
 * @param onVisibleDaysChange the seven days on the settled page, so a ViewModel can load exactly
 *   the records the strip is about to draw.
 * @param subtitle the line under the title, given the page's days.
 */
@Composable
fun NimazWeekStrip(
    anchor: LocalDate,
    selectedDate: LocalDate,
    onSelect: (LocalDate) -> Unit,
    item: @Composable (LocalDate) -> NimazDayRailItem,
    modifier: Modifier = Modifier,
    onBackToAnchor: () -> Unit = { onSelect(anchor) },
    onOpenMonth: (() -> Unit)? = null,
    onVisibleDaysChange: (List<LocalDate>) -> Unit = {},
    subtitle: (List<LocalDate>) -> String? = ::weekStripHijriLabel,
    pageCount: Int = NimazWeekStripDefaults.PageCount,
) {
    val selectedPage = weekStripPageOf(anchor, selectedDate).coerceAtMost(pageCount - 1)
    val pagerState = rememberNimazPagerState(initialPage = selectedPage) { pageCount }
    val scope = rememberCoroutineScope()

    // Follow a selection made outside the strip. Keyed on the page, not the date: a tap on a cell
    // of the page already showing changes the date but not the page, and must not scroll.
    LaunchedEffect(anchor, selectedPage) {
        if (pagerState.currentPage != selectedPage) pagerState.animateScrollToPage(selectedPage)
    }

    val visiblePage = pagerState.settledPage
    val visibleDays = remember(anchor, visiblePage) { weekStripPage(anchor, visiblePage) }
    val latestOnVisible by rememberUpdatedState(onVisibleDaysChange)
    LaunchedEffect(visibleDays) { latestOnVisible(visibleDays) }

    val locale = LocalLocale.current.platformLocale
    val title = remember(visibleDays, locale) {
        gregorianSpanLabel(visibleDays.first(), visibleDays.last(), locale)
    }
    val awayFromAnchor = selectedDate != anchor || pagerState.currentPage != 0

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .then(
                        if (onOpenMonth != null) {
                            Modifier.clickable(
                                onClickLabel = stringResource(R.string.tracker_open_month),
                                role = Role.Button,
                                onClick = onOpenMonth,
                            )
                        } else {
                            Modifier
                        }
                    )
                    .padding(end = 6.dp, top = 4.dp, bottom = 4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (onOpenMonth != null) {
                        Spacer(modifier = Modifier.width(2.dp))
                        NimazIcon(
                            imageVector = NimazIcons.Expand,
                            contentDescription = null,
                            size = NimazIconSize.SMALL,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                subtitle(visibleDays)?.let { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            AnimatedVisibility(visible = awayFromAnchor, enter = fadeIn(), exit = fadeOut()) {
                NimazButton(
                    text = stringResource(R.string.today),
                    onClick = {
                        scope.launch { pagerState.animateScrollToPage(0) }
                        onBackToAnchor()
                    },
                    variant = NimazButtonVariant.TONAL,
                    size = NimazButtonSize.SMALL,
                    modifier = Modifier.padding(end = 2.dp),
                )
            }
            NimazIconButton(
                icon = NimazIcons.Previous,
                contentDescription = stringResource(R.string.tracker_earlier_week),
                onClick = {
                    scope.launch {
                        pagerState.animateScrollToPage(
                            (pagerState.currentPage + 1).coerceAtMost(pageCount - 1)
                        )
                    }
                },
                enabled = pagerState.currentPage < pageCount - 1,
                size = NimazIconButtonSize.MEDIUM,
            )
            NimazIconButton(
                icon = NimazIcons.Next,
                contentDescription = stringResource(R.string.tracker_later_week),
                onClick = {
                    scope.launch {
                        pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                    }
                },
                enabled = pagerState.currentPage > 0,
                size = NimazIconButtonSize.MEDIUM,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        NimazPager(
            state = pagerState,
            reverseLayout = true,
            beyondViewportPageCount = 1,
            verticalAlignment = Alignment.Top,
        ) { page ->
            val days = remember(anchor, page) { weekStripPage(anchor, page) }
            NimazDayRail(
                days = days.map { item(it) },
                selectedIndex = days.indexOf(selectedDate).takeIf { it >= 0 },
                onSelect = { onSelect(days[it]) },
            )
        }
    }
}

// ==================== PREVIEWS ====================

@Composable
private fun NimazWeekStripShowcase() {
    val today = LocalDate.of(2026, 12, 15)
    Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        listOf(today, today.minusDays(3)).forEach { selected ->
            NimazWeekStrip(
                anchor = today,
                selectedDate = selected,
                onSelect = {},
                onOpenMonth = {},
                item = { date ->
                    NimazDayRailItem(
                        weekdayLabel = date.dayOfWeek.name.take(1),
                        dayLabel = date.dayOfMonth.toString(),
                        marker = if (date.dayOfMonth % 3 == 0) null else NimazStatusDotSpec(NimazTone.SUCCESS),
                        isToday = date == today,
                        contentDescription = date.toString(),
                    )
                },
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 400, name = "NimazWeekStrip — Light")
@Composable
private fun NimazWeekStripLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) { NimazWeekStripShowcase() }
}

@Preview(
    showBackground = true, widthDp = 400, name = "NimazWeekStrip — Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
@Composable
private fun NimazWeekStripDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) { NimazWeekStripShowcase() }
}
