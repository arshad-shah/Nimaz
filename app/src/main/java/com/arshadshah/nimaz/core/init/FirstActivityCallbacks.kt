package com.arshadshah.nimaz.core.init

import android.app.Activity
import android.app.Application
import android.os.Bundle

/**
 * Runs [onFirstActivity] once, when the process creates its first Activity.
 *
 * `NimazApp` uses it to hold the screen-only half of startup (`AppInitializer.initialize`) back
 * until there is a screen: a process started by an alarm, a widget update or a push never creates
 * one, and running all of startup for it cost a full alarm re-arm, an FCM sign-up and the
 * migration checks several times a day (D9). It fires from `onActivityCreated`, which runs inside
 * the Activity's `super.onCreate`, so the splash screen's wait on `isReady` still covers it.
 */
class FirstActivityCallbacks(
    private val onFirstActivity: () -> Unit,
) : Application.ActivityLifecycleCallbacks {

    private var fired = false

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
        if (fired) return
        fired = true
        onFirstActivity()
    }

    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}
