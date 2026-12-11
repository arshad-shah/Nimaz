package com.arshadshah.nimaz.presentation.screens.dua

import androidx.compose.runtime.getValue
import androidx.compose.material3.IconButtonDefaults
import com.arshadshah.nimaz.presentation.components.atoms.NimazIconButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.core.share.ContentShareManager
import com.arshadshah.nimaz.core.share.Shareables
import com.arshadshah.nimaz.domain.model.Dua
import com.arshadshah.nimaz.presentation.components.atoms.DuaArabicText
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadge
import com.arshadshah.nimaz.presentation.components.atoms.NimazBadgeSize
import com.arshadshah.nimaz.presentation.components.atoms.NimazCard
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardDefaults
import com.arshadshah.nimaz.presentation.components.atoms.NimazCardStyle
import com.arshadshah.nimaz.presentation.components.atoms.NimazPager
import com.arshadshah.nimaz.presentation.components.atoms.NimazPillActionButton
import com.arshadshah.nimaz.presentation.components.atoms.NimazScreenScaffold
import com.arshadshah.nimaz.presentation.components.atoms.NimazTone
import com.arshadshah.nimaz.presentation.components.atoms.rememberNimazPagerState
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorKind
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorState
import com.arshadshah.nimaz.presentation.components.molecules.NimazLoadingState
import com.arshadshah.nimaz.presentation.components.molecules.NimazReaderBottomBar
import com.arshadshah.nimaz.presentation.components.organisms.NimazBackTopAppBar
import com.arshadshah.nimaz.presentation.theme.AdaptiveSpacing
import com.arshadshah.nimaz.presentation.viewmodel.content.DuaEvent
import com.arshadshah.nimaz.presentation.viewmodel.content.DuaReaderUiState
import com.arshadshah.nimaz.presentation.viewmodel.content.DuaViewModel
import kotlinx.coroutines.launch
import com.arshadshah.nimaz.presentation.components.molecules.NimazScrollbarBox

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuaReaderScreen(
    duaId: String,
    onNavigateBack: () -> Unit,
    onNavigateToSettings: () -> Unit = {},
    /** The "Open" on the added-to-Tasbih snackbar: switch to the Tasbih tab. */
    onOpenTasbih: () -> Unit = {},
    viewModel: DuaViewModel = hiltViewModel(),
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val state by viewModel.readerState.collectAsStateWithLifecycle()
    val duas = state.duas
    val scope = rememberCoroutineScope()

    val pagerState = rememberNimazPagerState(
        initialPage = state.initialIndex.coerceAtLeast(0),
        pageCount = { duas.size }
    )

    LaunchedEffect(duaId) {
        viewModel.onEvent(DuaEvent.LoadDua(duaId))
    }

    // Jump to the requested dua once the collection has loaded.
    LaunchedEffect(state.initialIndex, duas.size) {
        if (duas.isNotEmpty()) {
            pagerState.scrollToPage(state.initialIndex.coerceIn(0, duas.lastIndex))
        }
    }

    val currentDua = duas.getOrNull(pagerState.currentPage)

    NimazScreenScaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            NimazBackTopAppBar(
                title = currentDua?.titleEnglish ?: stringResource(R.string.dua_reader_loading),
                onBackClick = onNavigateBack,
                actions = {
                    NimazIconButton(
                        icon = Icons.Default.Settings,
                        onClick = onNavigateToSettings,
                        contentDescription = stringResource(R.string.dua_settings),
                        colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                    )
                }
            )
        },
        // Opts out of the app ornament: long-form Arabic needs a plain backdrop.
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                state.isLoading && duas.isEmpty() -> NimazLoadingState()

                duas.isEmpty() -> {
                    // A load that failed says so; an id that resolved to nothing keeps the
                    // "not found" wording — and the kind now carries which of the two it is,
                    // so the two stop looking identical.
                    val error = state.error
                    NimazErrorState(
                        title = stringResource(error?.message ?: R.string.dua_reader_not_found),
                        kind = error?.kind ?: NimazErrorKind.NOT_FOUND,
                        details = error?.details,
                    )
                }

                else -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        NimazPager(
                            state = pagerState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            key = { duas[it].id }
                        ) { page ->
                            DuaPage(dua = duas[page], state = state)
                        }

                        currentDua?.let { dua ->
                            DuaReaderBottomBar(
                                dua = dua,
                                viewModel = viewModel,
                                snackbarHostState = snackbarHostState,
                                onOpenTasbih = onOpenTasbih,
                                currentPage = pagerState.currentPage,
                                pageCount = duas.size,
                                onPrev = {
                                    scope.launch {
                                        pagerState.animateScrollToPage(
                                            (pagerState.currentPage - 1).coerceAtLeast(0)
                                        )
                                    }
                                },
                                onNext = {
                                    scope.launch {
                                        pagerState.animateScrollToPage(
                                            (pagerState.currentPage + 1).coerceAtMost(duas.lastIndex)
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * A single dua, laid out as a vertically-centred flowing reading column. Short
 * duas sit centred in the viewport (so the screen never looks empty); long ones
 * grow past the viewport and scroll, thanks to [heightIn] + [verticalScroll].
 */
@Composable
private fun DuaPage(
    dua: Dua,
    state: DuaReaderUiState
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val minColumnHeight = maxHeight
        val scrollState = rememberScrollState()
        NimazScrollbarBox(state = scrollState, modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = AdaptiveSpacing.maxReadableWidth())
                    .verticalScroll(scrollState)
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .heightIn(min = minColumnHeight),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                dua.occasion?.let { occasion ->
                    NimazBadge(
                        text = occasion.label(),
                        tone = NimazTone.ACCENT,
                        size = NimazBadgeSize.MEDIUM
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                }

                if (state.showArabic) {
                    DuaArabicText(
                        text = dua.textArabic,
                        customFontSize = state.arabicFontSize,
                        fontFamily = state.arabicFontFamily,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                val textTransliteration = dua.textTransliteration
                if (state.showTransliteration && !textTransliteration.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.height(20.dp))
                    HorizontalDivider(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = textTransliteration,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = state.fontSize.sp,
                            lineHeight = (state.fontSize * 1.6f).sp
                        ),
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                }

                if (state.showTranslation) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = dua.textEnglish,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = state.fontSize.sp,
                            lineHeight = (state.fontSize * 1.6f).sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                val repeatCount = dua.repeatCount ?: 0
                if (!dua.reference.isNullOrEmpty() || repeatCount > 0) {
                    Spacer(modifier = Modifier.height(22.dp))
                    DuaMetaChips(reference = dua.reference, repeatCount = repeatCount)
                }

                val benefits = dua.benefits
                if (!benefits.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.height(22.dp))
                    VirtueCard(text = benefits)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DuaMetaChips(
    reference: String?,
    repeatCount: Int
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!reference.isNullOrEmpty()) {
            NimazBadge(
                text = reference,
                icon = Icons.Default.Book,
                size = NimazBadgeSize.MEDIUM
            )
        }
        if (repeatCount > 0) {
            val label = pluralStringResource(
                R.plurals.dua_reader_recite_count,
                repeatCount,
                repeatCount
            )
            NimazBadge(
                text = label,
                icon = Icons.Default.Refresh,
                size = NimazBadgeSize.MEDIUM
            )
        }
    }
}

@Composable
private fun VirtueCard(
    text: String,
    modifier: Modifier = Modifier
) {
    NimazCard(
        modifier = modifier.fillMaxWidth(),
        style = NimazCardStyle.OUTLINED,
        shape = RoundedCornerShape(16.dp),
        colors = NimazCardDefaults.colors(
            container = MaterialTheme.colorScheme.primaryContainer,
            border = MaterialTheme.colorScheme.primary,
            borderWidth = 1.dp
        )
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = stringResource(R.string.dua_reader_virtue),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 24.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * The consolidated bottom bar: prev/next chevrons flanking the action pill
 * (Favourite · Add-to-Tasbih · Share) in a single row, with "current / total"
 * directly beneath. Reuses the shared [NimazReaderBottomBar], so it matches the Hadith and
 * Tafseer readers exactly. Favourite is a toggle and fills when on.
 */
@Composable
private fun DuaReaderBottomBar(
    dua: Dua,
    viewModel: DuaViewModel,
    snackbarHostState: SnackbarHostState,
    onOpenTasbih: () -> Unit,
    currentPage: Int,
    pageCount: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    val context = LocalContext.current
    val shareScope = rememberCoroutineScope()
    val favoriteFlow = remember(dua.id) { viewModel.isDuaFavorite(dua.id) }
    val isFavorite by favoriteFlow.collectAsStateWithLifecycle(initialValue = false)

    val addedToTasbihMsg = stringResource(R.string.dua_reader_added_tasbih)
    val openTasbihLabel = stringResource(R.string.dua_reader_open_tasbih)
    val shareLabel = stringResource(R.string.dua_reader_share)
    NimazReaderBottomBar(
        currentPage = currentPage,
        pageCount = pageCount,
        onPrev = onPrev,
        onNext = onNext,
        prevContentDescription = stringResource(R.string.dua_reader_prev),
        nextContentDescription = stringResource(R.string.dua_reader_next)
    ) {
        NimazPillActionButton(
            icon = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
            contentDescription = stringResource(R.string.dua_reader_favorite),
            onClick = { viewModel.onEvent(DuaEvent.ToggleFavorite(dua.id, dua.categoryId)) },
            active = isFavorite,
            toggle = true,
        )
        NimazPillActionButton(
            icon = Icons.Default.Add,
            contentDescription = stringResource(R.string.dua_reader_add_tasbih),
            onClick = {
                viewModel.onEvent(DuaEvent.AddToTasbih(dua))
                // The app's snackbar rather than a toast, because it carries the way there: the
                // dhikr was just added to a screen the reader cannot see from here.
                shareScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val result = snackbarHostState.showSnackbar(
                        message = addedToTasbihMsg,
                        actionLabel = openTasbihLabel,
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) onOpenTasbih()
                }
            }
        )
        NimazPillActionButton(
            icon = Icons.Default.Share,
            contentDescription = shareLabel,
            onClick = {
                shareScope.launch {
                    ContentShareManager.shareBranded(context, Shareables.dua(context, dua))
                }
            }
        )
    }
}
