package com.arshadshah.nimaz.presentation.screens.stats

import android.content.Context
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.createGraph
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.navigation.Route
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The Statistics destination is registered, and takes its area and range as optional arguments —
 * More opens it bare, a summary card and the trackers open it on an area.
 *
 * Built without a `NavHost`, so nothing is composed and the screen needs no Hilt ViewModel.
 */
@RunWith(RobolectricTestRunner::class)
class StatsGraphTest {

    private lateinit var navController: NavHostController

    @Before
    fun setUp() {
        navController = NavHostController(ApplicationProvider.getApplicationContext<Context>())
        navController.navigatorProvider.addNavigator(ComposeNavigator())
    }

    @Test
    fun `the one Statistics destination is registered and can start a graph`() {
        val routes = navController.createGraph(startDestination = Route.Statistics()) {
            statsGraph(navController)
        }.toList().mapNotNull { it.route }

        assertThat(routes).hasSize(1)
        assertThat(routes.single()).contains(Route.Statistics::class.qualifiedName!!)
    }

    @Test
    fun `an area and a range can be handed to it`() {
        navController.graph = navController.createGraph(startDestination = Route.Statistics()) {
            statsGraph(navController)
        }

        navController.navigate(Route.Statistics(area = "prayer", range = "YEAR"))

        assertThat(navController.currentBackStackEntry?.arguments?.getString("area")).isEqualTo("prayer")
        assertThat(navController.currentBackStackEntry?.arguments?.getString("range")).isEqualTo("YEAR")
    }
}
