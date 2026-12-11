package com.arshadshah.nimaz.presentation.screens.fasting

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.ExemptionReason
import com.arshadshah.nimaz.domain.model.MakeupFastReason

/** The localized label for an exemption reason — `displayName()` is English in every locale. */
@StringRes
internal fun ExemptionReason.labelRes(): Int = when (this) {
    ExemptionReason.TRAVEL -> R.string.fasting_exemption_travel
    ExemptionReason.ILLNESS -> R.string.fasting_exemption_illness
    ExemptionReason.MENSTRUATION -> R.string.fasting_exemption_menstruation
    ExemptionReason.PREGNANCY -> R.string.fasting_exemption_pregnancy
    ExemptionReason.BREASTFEEDING -> R.string.fasting_exemption_breastfeeding
    ExemptionReason.ELDERLY -> R.string.fasting_exemption_elderly
    ExemptionReason.OTHER -> R.string.fasting_exemption_other
}

/** The string resource for a stored make-up reason, or null when it is the user's own text. */
@StringRes
internal fun makeupFastReasonRes(stored: String): Int? =
    when (val reason = MakeupFastReason.parse(stored)) {
        MakeupFastReason.MissedRamadan -> R.string.fasting_reason_missed_ramadan
        is MakeupFastReason.Exempt -> reason.reason.labelRes()
        null -> null
    }

/**
 * What to show for [MakeupFast.reason][com.arshadshah.nimaz.domain.model.MakeupFast.reason]: a
 * key (or a legacy English label) resolves to the reader's language; anything else is text the
 * user typed, and is shown exactly as written.
 */
@Composable
internal fun makeupFastReasonLabel(stored: String): String =
    makeupFastReasonRes(stored)?.let { stringResource(it) } ?: stored
