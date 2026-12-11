package com.arshadshah.nimaz.presentation.components.molecules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.core.common.formatLongDate
import com.arshadshah.nimaz.domain.model.HijriMonth
import com.arshadshah.nimaz.domain.model.IslamicEvent
import com.arshadshah.nimaz.domain.model.IslamicEventType
import com.arshadshah.nimaz.presentation.components.atoms.ArabicText
import com.arshadshah.nimaz.presentation.components.atoms.ArabicTextSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadge
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeDefaults
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeEmphasis
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconContainerShape
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconType
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import java.time.LocalDate

/** One Islamic event — its names, its Hijri day, its date this year and its description. */
@Composable
fun IslamicEventCard(
    event: IslamicEvent,
    modifier: Modifier = Modifier,
) {
    val (icon, color) = when (event.eventType) {
        IslamicEventType.HOLIDAY -> Icons.Default.Star to MaterialTheme.colorScheme.primary
        IslamicEventType.FAST -> Icons.Default.Restaurant to NimazColors.FastingColors.Fasted
        IslamicEventType.NIGHT -> Icons.Default.Nightlight to MaterialTheme.colorScheme.tertiary
        IslamicEventType.HISTORICAL -> Icons.Default.Event to MaterialTheme.colorScheme.primary
    }
    val locale = LocalConfiguration.current.locales[0]

    NimazCard(
        style = NimazCardStyle.ELEVATED,
        tone = NimazTone.NEUTRAL,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            NimazIcon(
                imageVector = icon,
                contentDescription = null,
                type = NimazIconType.CONTAINED,
                size = NimazIconSize.LARGE,
                containerShape = NimazIconContainerShape.ROUNDED_SQUARE,
                tint = color,
                containerColor = color.copy(alpha = 0.15f)
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.nameEnglish,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                ArabicText(
                    text = event.nameArabic,
                    size = ArabicTextSize.SMALL,
                    color = color
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NimazBadge(
                        text = "${event.hijriDay} ${HijriMonth.fromNumber(event.hijriMonth)?.displayName().orEmpty()}",
                        size = NimazBadgeSize.SMALL,
                        // The event-type colour is Islamic feature art, so it goes through
                        // NimazBadgeDefaults.feature() rather than a tone.
                        colors = NimazBadgeDefaults.feature(
                            color = color,
                            emphasis = NimazBadgeEmphasis.SOFT
                        )
                    )
                    // In the reader's locale: this was English month names in every language.
                    Text(
                        text = event.gregorianDate?.formatLongDate(locale).orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                event.description?.let { description ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Islamic Event Card")
@Composable
private fun IslamicEventCardPreview() {
    NimazTheme {
        Column(modifier = Modifier.padding(16.dp)) {
            IslamicEventCard(
                event = IslamicEvent(
                    id = "eid_al_fitr",
                    nameArabic = "عيد الفطر",
                    nameEnglish = "Eid al-Fitr",
                    description = "Festival of Breaking the Fast, marking the end of Ramadan.",
                    hijriMonth = 10,
                    hijriDay = 1,
                    eventType = IslamicEventType.HOLIDAY,
                    isHoliday = true,
                    isFastingDay = false,
                    isNightOfPower = false,
                    gregorianDate = LocalDate.of(2026, 3, 20),
                    year = 2026,
                    notes = null,
                    priority = 1,
                )
            )
        }
    }
}
