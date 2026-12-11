package com.arshadshah.nimaz.presentation.screens.adaptive

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.arshadshah.nimaz.core.navigation.Route
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.HadithGrade
import com.arshadshah.nimaz.presentation.screens.hadith.HadithChaptersScreen
import com.arshadshah.nimaz.presentation.screens.hadith.HadithCollectionScreen
import com.arshadshah.nimaz.presentation.screens.hadith.HadithReaderScreen
import com.arshadshah.nimaz.presentation.viewmodel.content.HadithReaderTarget

@Composable
fun AdaptiveHadithScreen(
    onNavigate: (Route) -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToSearch: () -> Unit,
    onNavigateToBookmarks: () -> Unit,
    onNavigateToGrade: (HadithGrade) -> Unit = {},
) = ContentListDetail<HadithDetailArgs>(
    placeholderTitle = stringResource(R.string.detail_placeholder_hadith),
    placeholderIcon = Icons.AutoMirrored.Filled.LibraryBooks,
    list = { open ->
        HadithCollectionScreen(
            onNavigateBack = onNavigateBack,
            onNavigateToBook = { bookId ->
                if (open != null) open(HadithDetailArgs(bookId)) else onNavigate(Route.HadithBook(bookId))
            },
            onNavigateToSearch = onNavigateToSearch,
            onNavigateToBookmarks = onNavigateToBookmarks,
            onNavigateToGrade = onNavigateToGrade,
        )
    },
    detail = { args, open, back ->
        val chapterId = args.chapterId
        if (chapterId != null) {
            HadithReaderScreen(
                target = HadithReaderTarget.Chapter(chapterId),
                onNavigateBack = back,
                onNavigateToSettings = { onNavigate(Route.HadithSettings) },
            )
        } else {
            HadithChaptersScreen(
                bookId = args.bookId,
                onNavigateBack = back,
                onNavigateToChapter = { bookId, chapter -> open(HadithDetailArgs(bookId, chapter)) },
            )
        }
    },
)

@kotlinx.parcelize.Parcelize
data class HadithDetailArgs(
    val bookId: String,
    val chapterId: String? = null,
) : android.os.Parcelable
