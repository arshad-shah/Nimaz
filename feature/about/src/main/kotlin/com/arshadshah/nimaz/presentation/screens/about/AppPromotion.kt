package com.arshadshah.nimaz.presentation.screens.about

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import com.arshadshah.nimaz.core.share.ContentShareManager
import com.arshadshah.nimaz.core.share.QrCodes
import com.arshadshah.nimaz.core.share.Shareables
import com.arshadshah.nimaz.presentation.components.molecules.ShareAppSheet
import com.google.android.play.core.review.ReviewManagerFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Rate and Share — the two "tell someone about Nimaz" actions both About and More offer.
 *
 * Each screen owns them through this rather than taking them as lambdas: they were built three
 * times over (`aboutGraph`, and twice in `AdaptiveMoreScreen`), always identically, because
 * neither needs anything from the host but a `Context`.
 *
 * The screen must call [ShareSheet] once. The share runs on the screen's scope, not the sheet's,
 * because the sheet leaves composition the moment it is dismissed and would cancel the share.
 */
@Stable
internal class AppPromotion(private val context: Context, private val scope: CoroutineScope) {

    private var sharing by mutableStateOf(false)

    fun share() {
        sharing = true
    }

    /** Play's in-app review, or the store listing when Play cannot show one. */
    fun rate() {
        val activity = context as? Activity ?: return
        val manager = ReviewManagerFactory.create(context)
        manager.requestReviewFlow().addOnCompleteListener { task ->
            if (task.isSuccessful) {
                manager.launchReviewFlow(activity, task.result)
            } else {
                context.startActivity(Intent(Intent.ACTION_VIEW, QrCodes.APP_URL.toUri()))
            }
        }
    }

    @Composable
    fun ShareSheet() {
        if (!sharing) return
        ShareAppSheet(
            onDismiss = { sharing = false },
            onShareLink = {
                sharing = false
                // The branded invite card image plus the tappable store link.
                scope.launch {
                    ContentShareManager.shareBranded(
                        context,
                        Shareables.appInvite(context),
                        includeText = true,
                    )
                }
            },
        )
    }
}

@Composable
internal fun rememberAppPromotion(): AppPromotion {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return remember(context, scope) { AppPromotion(context, scope) }
}
