package com.arshadshah.nimaz.presentation.model

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.arshadshah.nimaz.domain.model.PrayerStatus
import com.arshadshah.nimaz.presentation.components.atoms.NimazStatusDotSpec
import com.arshadshah.nimaz.presentation.components.atoms.NimazStatusDotStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.theme.LocalIsDarkTheme
import com.arshadshah.nimaz.presentation.theme.NimazColors

/**
 * What the UI shows for one prayer on one day.
 *
 * [NOT_RECORDED] is the reason this type exists. It is **not** a stored [PrayerStatus] and never
 * becomes one on its own: the app used to rewrite every unlogged past prayer to `missed` at
 * midnight, so a user who simply had not opened the app was told they had missed prayers, and
 * those fabricated rows fed the qada list. A prayer nobody logged is a prayer nobody logged.
 *
 * Lives in `presentation/model` (not `screens/prayer`) so that organisms such as
 * [com.arshadshah.nimaz.presentation.components.organisms.HomePrayerCard] can share the same
 * status pill atom without importing from a screen package.
 */
enum class PrayerDisplayStatus {
    PRAYED,
    LATE,
    QADA,
    MISSED,
    NOT_RECORDED,
    UPCOMING,
}

/** Whether the obligation was fulfilled — on time, late, or made up. */
fun PrayerDisplayStatus.isDone(): Boolean = when (this) {
    PrayerDisplayStatus.PRAYED, PrayerDisplayStatus.LATE, PrayerDisplayStatus.QADA -> true
    PrayerDisplayStatus.MISSED, PrayerDisplayStatus.NOT_RECORDED, PrayerDisplayStatus.UPCOMING -> false
}

/** The semantic colour this status paints in. */
fun PrayerDisplayStatus.tone(): NimazTone = when (this) {
    PrayerDisplayStatus.PRAYED -> NimazTone.SUCCESS
    PrayerDisplayStatus.LATE -> NimazTone.ACCENT
    PrayerDisplayStatus.QADA -> NimazTone.PROMINENT
    PrayerDisplayStatus.MISSED -> NimazTone.ERROR
    PrayerDisplayStatus.NOT_RECORDED -> NimazTone.WARNING
    PrayerDisplayStatus.UPCOMING -> NimazTone.MUTED
}

/**
 * The feature colour a status paints in **instead of** its [tone], or `null` to paint the tone.
 *
 * Only [PrayerDisplayStatus.QADA]: made-up prayers are purple everywhere in the app — the qada
 * row's icon and count badge, the qada list — but both [NimazTone.ACCENT] (late) and
 * [NimazTone.PROMINENT] (made up) resolve to the scheme's primary, so "Late" and "Made up" were
 * the same teal pill side by side. No tone is purple, and none should be: it is domain art, the
 * same reason [com.arshadshah.nimaz.presentation.components.atoms.BadgeType.Qada] exists.
 *
 * Theme-aware because it is drawn as text: [NimazColors.StatusColors.QadaInk] is 5.5:1 on its own
 * tint in light mode, [NimazColors.StatusColors.QadaOnDark] 6:1 on the dark card (Material purple
 * itself is 2.8:1 there).
 */
@Composable
fun PrayerDisplayStatus.featureColor(): Color? = when (this) {
    PrayerDisplayStatus.QADA -> if (LocalIsDarkTheme.current) {
        NimazColors.StatusColors.QadaOnDark
    } else {
        NimazColors.StatusColors.QadaInk
    }

    else -> null
}

/**
 * How this status draws as a dot — its [tone], [dotStyle] and [featureColor] in one value, so a
 * strip, a rail and a legend cannot paint "made up" in three colours.
 */
@Composable
fun PrayerDisplayStatus.dotSpec(): NimazStatusDotSpec =
    NimazStatusDotSpec(tone = tone(), style = dotStyle(), color = featureColor())

/**
 * Disc or ring.
 *
 * [NOT_RECORDED] is the only ring: a hollow marker is how the design system says "this is an
 * absence of information", which a filled dot in any colour cannot distinguish from a fact.
 */
fun PrayerDisplayStatus.dotStyle(): NimazStatusDotStyle = when (this) {
    PrayerDisplayStatus.NOT_RECORDED -> NimazStatusDotStyle.OUTLINED
    else -> NimazStatusDotStyle.FILLED
}

/**
 * Maps a stored [PrayerStatus] + whether the prayer time has passed to the richer UI-only
 * [PrayerDisplayStatus].  The separation exists because [NOT_RECORDED] has no backing store
 * value: a prayer nobody logged is distinct from one the app marked MISSED.
 */
fun PrayerStatus.toDisplayStatus(isPassed: Boolean): PrayerDisplayStatus = when (this) {
    PrayerStatus.PRAYED    -> PrayerDisplayStatus.PRAYED
    PrayerStatus.LATE      -> PrayerDisplayStatus.LATE
    PrayerStatus.QADA      -> PrayerDisplayStatus.QADA
    PrayerStatus.MISSED    -> PrayerDisplayStatus.MISSED
    PrayerStatus.PENDING,
    PrayerStatus.NOT_PRAYED -> if (isPassed) PrayerDisplayStatus.NOT_RECORDED
                               else          PrayerDisplayStatus.UPCOMING
}
