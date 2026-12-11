package com.arshadshah.nimaz.presentation.components.molecules

import android.content.res.Configuration
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.components.atoms.NimazIcon
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import com.arshadshah.nimaz.presentation.components.molecules.NimazLoadingState
import com.arshadshah.nimaz.presentation.components.molecules.NimazLoadingVariant

/**
 * A single "voice" option — a reciter (Quran audio) or a muezzin (adhan) — as a
 * [NimazChoiceCard]: a monogram avatar in the leading slot (an equalizer while playing), the
 * name, its style and origin on one line, and a round preview button before the selection mark
 * that morphs across its idle / playing / downloading / needs-download states.
 *
 * It is the reciter list's choice card, so it looks and reads like every other pick-one list:
 * the chosen voice gets the primary edge, tint and filled mark, and the avatar turns primary like
 * a choice card's icon square. The small tick that used to sit on the avatar is gone — the mark
 * at the end says it once.
 *
 * @param name full voice name (also drives the monogram via [voiceInitials])
 * @param primaryTag recitation style ("Murattal") or origin
 * @param secondaryTag optional origin / location, after a " · " (omit for a single tag)
 * @param onClick select this voice
 * @param onPreviewClick play / stop the preview (or trigger download-then-play)
 */
@Composable
fun VoiceOptionCard(
    name: String,
    primaryTag: String,
    isSelected: Boolean,
    secondaryTag: String? = null,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onPreviewClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDownloading: Boolean = false,
    isDownloaded: Boolean = true,
    monogram: String = voiceInitials(name),
    previewContentDescription: String? = null,
) {
    NimazChoiceCard(
        title = name,
        subtitle = listOfNotNull(primaryTag, secondaryTag).joinToString(" · "),
        selected = isSelected,
        onClick = onClick,
        modifier = modifier,
        leading = { VoiceAvatar(monogram = monogram, isSelected = isSelected, isPlaying = isPlaying) },
        trailing = {
            PreviewButton(
                isPlaying = isPlaying,
                isDownloading = isDownloading,
                isDownloaded = isDownloaded,
                onClick = onPreviewClick,
                contentDescription = previewContentDescription,
            )
        },
    )
}

/**
 * Circular monogram avatar filling the card's 40dp leading slot; shows an animated equalizer
 * while [isPlaying]. Quiet on an unchosen card and `primary` on the chosen one, like a choice
 * card's icon square.
 */
@Composable
private fun VoiceAvatar(monogram: String, isSelected: Boolean, isPlaying: Boolean) {
    val content = if (isSelected) MaterialTheme.colorScheme.onPrimary
    else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(CircleShape)
            .background(
                if (isSelected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceContainerHighest
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (isPlaying) {
            EqualizerBars(color = content)
        } else {
            Text(
                text = monogram,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = content,
            )
        }
    }
}

@Composable
private fun EqualizerBars(color: Color) {
    val transition = rememberInfiniteTransition(label = "equalizer")
    val delays = listOf(0, 180, 360, 120)
    Row(
        modifier = Modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        delays.forEach { delay ->
            val fraction by transition.animateFloat(
                initialValue = 0.30f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 520, delayMillis = delay),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "bar",
            )
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(16.dp * fraction)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color),
            )
        }
    }
}

/**
 * Round preview control: play / pause / spinner / download. Quiet (`surfaceContainerHighest`
 * with an `onSurface` glyph) so it does not compete with the chosen card's filled mark beside it.
 */
@Composable
private fun PreviewButton(
    isPlaying: Boolean,
    isDownloading: Boolean,
    isDownloaded: Boolean,
    onClick: () -> Unit,
    contentDescription: String?,
) {
    val glyph = MaterialTheme.colorScheme.onSurface
    FilledIconButton(
        onClick = onClick,
        modifier = Modifier.size(34.dp),
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = glyph,
        ),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            when {
                isDownloading -> NimazLoadingState(
                    variant = NimazLoadingVariant.INLINE,
                    spinnerSize = 18.dp,
                    color = glyph,
                )

                isPlaying -> NimazIcon(
                    imageVector = Icons.Filled.Pause,
                    contentDescription = contentDescription,
                    tint = glyph,
                    iconSize = 18.dp,
                )

                isDownloaded -> NimazIcon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = contentDescription,
                    tint = glyph,
                    iconSize = 18.dp,
                )

                else -> NimazIcon(
                    imageVector = Icons.Filled.Download,
                    contentDescription = contentDescription,
                    tint = glyph,
                    iconSize = 18.dp,
                )
            }
        }
    }
}

/** First letters of up to two leading words, e.g. "Mishary Rashid …" → "MR". */
fun voiceInitials(name: String): String {
    val words = name
        .split(' ', '-', '—', '(', ')', '–')
        .map { it.trim() }
        .filter { it.isNotEmpty() && it.first().isLetter() }
    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words[0].take(2).uppercase()
        else -> "${words[0].first()}${words[1].first()}".uppercase()
    }
}

// ==================== PREVIEWS ====================

@Composable
private fun VoiceOptionCardShowcase() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(NimazChoiceDefaults.Gap),
    ) {
        VoiceOptionCard(
            name = "Mishary Rashid Alafasy",
            primaryTag = "Murattal",
            secondaryTag = "Kuwait",
            isSelected = true,
            isPlaying = false,
            onClick = {}, onPreviewClick = {},
        )
        VoiceOptionCard(
            name = "Abdul Basit Abdul Samad",
            primaryTag = "Mujawwad",
            secondaryTag = "Egypt",
            isSelected = false,
            isPlaying = true,
            onClick = {}, onPreviewClick = {},
        )
        VoiceOptionCard(
            name = "Makkah (Masjid al-Haram)",
            primaryTag = "Makkah",
            isSelected = false,
            isPlaying = false,
            isDownloaded = false,
            onClick = {}, onPreviewClick = {},
        )
        VoiceOptionCard(
            name = "Madinah (Al-Masjid an-Nabawi)",
            primaryTag = "Madinah",
            isSelected = false,
            isPlaying = false,
            isDownloading = true,
            onClick = {}, onPreviewClick = {},
        )
    }
}

@Preview(showBackground = true, name = "Voice Option Card — Light")
@Composable
private fun VoiceOptionCardLightPreview() {
    NimazTheme(themeMode = ThemeMode.LIGHT) { VoiceOptionCardShowcase() }
}

@Preview(
    showBackground = true, name = "Voice Option Card — Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
@Composable
private fun VoiceOptionCardDarkPreview() {
    NimazTheme(themeMode = ThemeMode.DARK) { VoiceOptionCardShowcase() }
}
