package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconContainerShape
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconType
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.theme.NimazTheme

/**
 * Today's fasting status: icon + label + "fasting today" / "no fast today" substatus. Used in the
 * tablet [com.arshadshah.nimaz.presentation.components.organisms.TodayInfoCards] stack.
 */
@Composable
fun FastingStatusCard(
    fastingToday: Boolean,
    modifier: Modifier = Modifier,
) {
    NimazCard(
        tone = NimazTone.NEUTRAL,
        style = NimazCardStyle.ELEVATED,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FastingIconChip()
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = stringResource(R.string.fasting),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(
                        if (fastingToday) R.string.today_fasting else R.string.no_fast_today
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Composable
private fun FastingIconChip() {
    NimazIcon(
        imageVector = Icons.Default.LightMode,
        contentDescription = null,
        type = NimazIconType.CONTAINED,
        containerShape = NimazIconContainerShape.ROUNDED_SQUARE,
        tint = MaterialTheme.colorScheme.secondary,
        containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f),
        containerSize = 44.dp,
        iconSize = 22.dp,
        cornerRadius = 12.dp,
    )
}

@Preview(showBackground = true, widthDp = 400, name = "Fasting")
@Composable
private fun FastingStatusCard_Fasting_Preview() {
    NimazTheme {
        FastingStatusCard(
            fastingToday = true,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Preview(showBackground = true, widthDp = 400, name = "Not fasting")
@Composable
private fun FastingStatusCard_NotFasting_Preview() {
    NimazTheme {
        FastingStatusCard(
            fastingToday = false,
            modifier = Modifier.padding(16.dp)
        )
    }
}
