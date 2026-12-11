package com.arshadshah.nimaz.presentation.screens.dua

import androidx.compose.foundation.background
import com.arshadshah.nimaz.presentation.theme.NimazLayout
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.Dua
import com.arshadshah.nimaz.domain.model.DuaOccasion
import com.arshadshah.nimaz.presentation.components.atoms.ArabicText
import com.arshadshah.nimaz.presentation.components.atoms.ArabicTextSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadge
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeEmphasis
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeShape
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorDefaults
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorState
import com.arshadshah.nimaz.presentation.components.molecules.NimazLoadingState
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.viewmodel.content.DuaListEvent
import com.arshadshah.nimaz.presentation.viewmodel.content.DuaListViewModel
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox
import androidx.compose.foundation.lazy.rememberLazyListState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuaCategoryScreen(
    categoryId: String,
    onNavigateBack: () -> Unit,
    onNavigateToDua: (String) -> Unit,
    /** Required: a default of `{}` is how the tablet pane came to drop it (U4). */
    onNavigateToOccasion: (DuaOccasion) -> Unit,
    viewModel: DuaListViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    LaunchedEffect(categoryId) {
        viewModel.onEvent(DuaListEvent.LoadCategory(categoryId))
    }

    NimazScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            NimazBackTopAppBar(
                title = state.category?.nameEnglish ?: stringResource(R.string.duas),
                onBackClick = onNavigateBack,
                scrollBehavior = scrollBehavior,
                subtitle = state.category?.let {
                    pluralStringResource(R.plurals.duas_count_format, it.duaCount, it.duaCount)
                }
            )
        }
    ) { paddingValues ->
        val error = state.error
        if (state.isLoading) {
            NimazLoadingState(modifier = Modifier.padding(paddingValues))
        } else if (error != null) {
            NimazErrorState(
                title = stringResource(error.message),
                message = stringResource(R.string.dua_load_failed_body),
                kind = error.kind,
                details = error.details,
                primaryAction = NimazErrorDefaults.retry(
                    onRetry = { viewModel.onEvent(DuaListEvent.LoadCategory(categoryId)) },
                    label = stringResource(R.string.try_again),
                ),
                modifier = Modifier.padding(paddingValues),
            )
        } else {
            val listState = rememberLazyListState()
            NimazScrollbarBox(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = NimazLayout.ScreenGutter, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Category Header Card
                    state.category?.let { category ->
                        item {
                            CategoryHeaderCard(
                                nameArabic = category.nameArabic,
                                description = category.description
                            )
                        }
                    }

                    // Duas List
                    items(
                        items = state.duas,
                        key = { it.id }
                    ) { dua ->
                        DuaListItem(
                            dua = dua,
                            onClick = { onNavigateToDua(dua.id) },
                            onOccasionClick = onNavigateToOccasion
                        )
                    }

                    // Bottom spacing
                    item {
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

/**
 * The hero's gradient stops and the text colour on them (U2).
 *
 * The title was white on `primary`, which in dark theme is a light teal: about 1.9:1. The text is
 * `onPrimary`, and the second stop moves away from it — darker when the text is light, lighter
 * when it is dark — instead of fading `primary` toward the background, which in either theme
 * moved it toward the text colour.
 */
internal fun categoryHeroColors(scheme: ColorScheme): Pair<List<Color>, Color> {
    val text = scheme.onPrimary
    val away = if (text.luminance() > 0.5f) Color.Black else Color.White
    return listOf(scheme.primary, lerp(scheme.primary, away, 0.15f)) to text
}

@Composable
private fun CategoryHeaderCard(
    nameArabic: String,
    description: String?,
    modifier: Modifier = Modifier
) {
    val (heroStops, heroText) = categoryHeroColors(MaterialTheme.colorScheme)
    NimazCard(
        style = NimazCardStyle.FILLED,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        tone = NimazTone.TRANSPARENT
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.linearGradient(colors = heroStops),
                    shape = RoundedCornerShape(20.dp)
                )
                .padding(24.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Arabic name (rendered with the dedicated Arabic text component
                // for correct font + RTL shaping). The English name and dua count
                // live in the top app bar, not here.
                ArabicText(
                    text = nameArabic,
                    size = ArabicTextSize.LARGE,
                    color = heroText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                // Description
                description?.let {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = heroText,
                        textAlign = TextAlign.Center,
                        lineHeight = 22.sp
                    )
                }
            }
        }
    }
}

/**
 * One dua in a list. Shared with [DuaOccasionScreen], which lists the same rows for a
 * different query rather than owning a near-copy of this.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DuaListItem(
    dua: Dua,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Given, the occasion under the title becomes the way into that occasion's whole list. */
    onOccasionClick: ((DuaOccasion) -> Unit)? = null,
) {
    NimazCard(
        style = NimazCardStyle.FILLED,
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header: Number and Title
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Number badge
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = dua.displayOrder.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Title
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dua.titleEnglish,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    dua.occasion?.let { occasion ->
                        if (onOccasionClick != null) {
                            NimazBadge(
                                text = occasion.label(),
                                tone = NimazTone.ACCENT,
                                emphasis = NimazBadgeEmphasis.SOFT,
                                shape = NimazBadgeShape.ROUNDED,
                                size = NimazBadgeSize.SMALL,
                                onClick = { onOccasionClick(occasion) }
                            )
                        } else {
                            Text(
                                text = occasion.label(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Repeat count badge
                dua.repeatCount?.let { count ->
                    if (count > 0) {
                        NimazBadge(
                            text = stringResource(R.string.dua_repeat_count_format, count),
                            tone = NimazTone.ACCENT,
                            emphasis = NimazBadgeEmphasis.SOFT,
                            shape = NimazBadgeShape.ROUNDED,
                            size = NimazBadgeSize.SMALL
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Arabic text preview
            ArabicText(
                text = dua.textArabic,
                size = ArabicTextSize.SMALL,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Translation preview
            Text(
                text = dua.textEnglish,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 20.sp
            )
        }
    }
}
