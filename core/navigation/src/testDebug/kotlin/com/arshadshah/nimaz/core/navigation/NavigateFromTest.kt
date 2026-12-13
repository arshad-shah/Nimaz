package com.arshadshah.nimaz.core.navigation

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * #706: a second tap that lands during the first one's transition does nothing.
 *
 * Both taps here come from the same entry, captured before the first runs — which is exactly what
 * a double tap is: the outgoing screen is still composed, and its callbacks still hold its entry.
 */
@RunWith(RobolectricTestRunner::class)
class NavigateFromTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var nav: NavHostController
    private val entries = mutableMapOf<String, NavBackStackEntry>()

    private fun host() {
        composeRule.setContent {
            nav = rememberNavController()
            NavHost(navController = nav, startDestination = Route.Home) {
                taggedComposable<Route.Home>(ScreenTags.Home) { entries["home"] = it; Text("home") }
                taggedComposable<Route.Qibla>(ScreenTags.Qibla) { entries["qibla"] = it; Text("qibla") }
                taggedComposable<Route.Settings>(ScreenTags.Settings) { entries["settings"] = it; Text("settings") }
            }
        }
        composeRule.waitForIdle()
    }

    private fun twice(block: NavHostController.() -> Unit) {
        // Back to back on the main thread, as two taps inside one transition arrive.
        composeRule.runOnIdle { nav.block(); nav.block() }
        composeRule.waitForIdle()
    }

    private fun stack(): List<String?> =
        nav.currentBackStack.value.mapNotNull { it.destination.route?.substringAfterLast('.') }

    @Test
    fun `a double tap on Back leaves the screen once, not the screen below it too`() {
        host()
        composeRule.runOnIdle { nav.navigate(Route.Qibla) }
        composeRule.waitForIdle()
        val qibla = entries.getValue("qibla")

        twice { popBackStackFrom(qibla) }

        assertThat(stack()).containsExactly("Home")
    }

    @Test
    fun `the unguarded pop is the bug - it empties the back stack`() {
        // Pins why the guard exists: two raw pops from Qibla leave no destination at all.
        host()
        composeRule.runOnIdle { nav.navigate(Route.Qibla) }
        composeRule.waitForIdle()

        twice { popBackStack() }

        assertThat(stack()).isEmpty()
    }

    @Test
    fun `a double tap on a row opens the destination once`() {
        host()
        val home = entries.getValue("home")

        twice { navigateFrom(home, Route.Settings) }

        assertThat(stack()).containsExactly("Home", "Settings").inOrder()
    }

    @Test
    fun `a navigation from the arriving destination still runs`() {
        // A screen that redirects while its enter transition is running is already on top.
        host()
        composeRule.runOnIdle {
            nav.navigate(Route.Qibla)
            // No idle in between: Qibla has not settled, and is not RESUMED, but it is on top.
            nav.navigateFrom(nav.currentBackStackEntry!!, Route.Settings)
        }
        composeRule.waitForIdle()

        assertThat(stack()).containsExactly("Home", "Qibla", "Settings").inOrder()
    }

    @Test
    fun `navigateFrom passes its options through`() {
        host()
        val home = entries.getValue("home")
        composeRule.runOnIdle {
            nav.navigateFrom(home, Route.Settings) { popUpTo(Route.Home) { inclusive = true } }
        }
        composeRule.waitForIdle()

        assertThat(stack()).containsExactly("Settings")
    }
}
