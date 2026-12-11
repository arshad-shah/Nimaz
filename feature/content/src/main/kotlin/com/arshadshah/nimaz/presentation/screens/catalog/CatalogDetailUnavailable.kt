package com.arshadshah.nimaz.presentation.screens.catalog

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorAction
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorDefaults
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorKind
import com.arshadshah.nimaz.presentation.components.molecules.NimazErrorState

/**
 * A name or prophet page with nothing to show (C12): the entry is not there — a bad link, or a
 * content update removed it — or reading it failed. Both used to be an endless spinner.
 */
@Composable
internal fun CatalogDetailUnavailable(
    failed: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val back = NimazErrorAction(
        label = stringResource(R.string.catalog_back_to_list),
        onClick = onBack,
        icon = Icons.AutoMirrored.Filled.ArrowBack,
    )
    if (failed) {
        NimazErrorState(
            title = stringResource(R.string.catalog_entry_load_failed),
            kind = NimazErrorKind.GENERIC,
            primaryAction = NimazErrorDefaults.retry(onRetry = onRetry, label = stringResource(R.string.try_again)),
            secondaryAction = back,
            modifier = modifier,
        )
    } else {
        NimazErrorState(
            title = stringResource(R.string.catalog_entry_not_found_title),
            message = stringResource(R.string.catalog_entry_not_found_message),
            kind = NimazErrorKind.NOT_FOUND,
            primaryAction = back,
            modifier = modifier,
        )
    }
}
