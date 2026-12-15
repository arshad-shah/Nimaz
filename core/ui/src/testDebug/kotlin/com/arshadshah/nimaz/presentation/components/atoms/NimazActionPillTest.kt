package com.arshadshah.nimaz.presentation.components.atoms

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.arshadshah.nimaz.presentation.theme.NimazColors
import com.arshadshah.nimaz.presentation.theme.NimazTheme
import com.arshadshah.nimaz.presentation.theme.ThemeMode
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NimazActionPillTest {
    @get:Rule
    val composeRule = createComponentComposeRule()

    @Test
    fun `pill renders its row content`() {
        composeRule.setThemedContent {
            NimazActionPill { Text("Inside") }
        }
        composeRule.onNodeWithText("Inside").assertExists()
    }

    @Test
    fun `action button renders with content description`() {
        composeRule.setThemedContent {
            NimazActionPill {
                NimazPillActionButton(
                    icon = Icons.Default.Bookmark,
                    contentDescription = "Bookmark",
                    onClick = {},
                    active = true,
                )
            }
        }
        composeRule.onNodeWithContentDescription("Bookmark").assertExists()
    }

    @Test
    fun `action button fires onClick`() {
        var fired = false
        composeRule.setThemedContent {
            NimazPillActionButton(
                icon = Icons.Default.Bookmark,
                contentDescription = "Bookmark",
                onClick = { fired = true },
            )
        }
        composeRule.onNodeWithContentDescription("Bookmark").performClick()
        assertThat(fired).isTrue()
    }

    @Test
    fun `the padding is even on all four sides - a regular pill is 48 plus 6 plus 6 tall`() {
        // The padding used to be horizontal only, so the pill was exactly as tall as its
        // buttons (48dp) and the outer buttons sat 6dp from the ends but touching top and bottom.
        composeRule.setThemedContent {
            NimazActionPill(modifier = Modifier.testTag("pill")) {
                NimazPillActionButton(Icons.Default.Bookmark, "Bookmark", {})
                NimazPillActionButton(Icons.Default.Share, "Share", {})
            }
        }
        composeRule.onNodeWithTag("pill").assertHeightIsEqualTo(60.dp)
        // Two 48dp buttons, 4dp apart, 6dp either end.
        composeRule.onNodeWithTag("pill").assertWidthIsEqualTo((6 + 48 + 4 + 48 + 6).dp)
        composeRule.onNodeWithContentDescription("Bookmark").assertHeightIsEqualTo(48.dp)
    }

    @Test
    fun `a compact pill is 44 plus 4 plus 4 tall`() {
        composeRule.setThemedContent {
            NimazActionPill(modifier = Modifier.testTag("pill"), size = NimazPillSize.COMPACT) {
                NimazPillActionButton(Icons.Default.Bookmark, "Bookmark", {})
            }
        }
        composeRule.onNodeWithTag("pill").assertHeightIsEqualTo(52.dp)
        composeRule.onNodeWithContentDescription("Bookmark").assertWidthIsEqualTo(44.dp)
    }

    @Test
    fun `a toggle is a switch that TalkBack reads as on or off`() {
        composeRule.setThemedContent {
            NimazActionPill {
                NimazPillActionButton(
                    icon = Icons.Default.Bookmark,
                    contentDescription = "Bookmark",
                    onClick = {},
                    active = true,
                    toggle = true,
                )
                NimazPillActionButton(
                    icon = Icons.Default.Share,
                    contentDescription = "Sound",
                    onClick = {},
                    active = false,
                    toggle = true,
                )
            }
        }
        composeRule.onNodeWithContentDescription("Bookmark")
            .assertIsOn()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "On"))
        composeRule.onNodeWithContentDescription("Sound")
            .assertIsOff()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Off"))
    }

    @Test
    fun `a plain action is a button with no on or off state`() {
        composeRule.setThemedContent {
            NimazPillActionButton(Icons.Default.Share, "Share", {})
        }
        composeRule.onNodeWithContentDescription("Share")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ToggleableState))
    }

    @Test
    fun `tapping a toggle reports the click once`() {
        var clicks = 0
        composeRule.setThemedContent {
            NimazPillActionButton(
                icon = Icons.Default.Bookmark,
                contentDescription = "Bookmark",
                onClick = { clicks++ },
                toggle = true,
            )
        }
        composeRule.onNodeWithContentDescription("Bookmark").performClick()
        assertThat(clicks).isEqualTo(1)
    }

    @Test
    fun `the icon on a filled button reaches 4_5 to 1 on every fill the app uses, in both themes`() {
        val schemes = mutableMapOf<ThemeMode, ColorScheme>()
        composeRule.setContent {
            NimazTheme(themeMode = ThemeMode.DARK) { schemes[ThemeMode.DARK] = MaterialTheme.colorScheme }
            NimazTheme(themeMode = ThemeMode.LIGHT) { schemes[ThemeMode.LIGHT] = MaterialTheme.colorScheme }
        }
        composeRule.waitForIdle()

        schemes.forEach { (mode, scheme) ->
            // The primary (bookmark, favourite in Dua), the reader gold and the favourite red.
            listOf(scheme.primary, NimazColors.Gold500, NimazColors.PrayerColors.Maghrib)
                .forEach { fill ->
                    val icon = NimazPillDefaults.activeContentColor(fill, scheme)
                    assertWithMessage("$mode fill $fill")
                        .that(NimazPillDefaults.contrastRatio(icon, fill))
                        .isAtLeast(4.5f)
                }
        }
    }

    private fun assertWithMessage(message: String) = com.google.common.truth.Truth.assertWithMessage(message)

    @Test
    fun `a disabled action cannot be tapped`() {
        var taps = 0
        composeRule.setThemedContent {
            NimazActionPill {
                NimazPillActionButton(Icons.Default.Share, "Share", { taps++ }, enabled = false)
            }
        }
        composeRule.onNodeWithContentDescription("Share")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled))
            .performClick()
        assertThat(taps).isEqualTo(0)
    }

    @Test
    fun `a disabled toggle cannot be switched`() {
        var taps = 0
        composeRule.setThemedContent {
            NimazActionPill {
                NimazPillActionButton(
                    Icons.Default.Bookmark, "Saved", { taps++ },
                    toggle = true, active = false, enabled = false,
                )
            }
        }
        composeRule.onNodeWithContentDescription("Saved").performClick()
        assertThat(taps).isEqualTo(0)
    }

    @Test
    fun `the primary action is a plain button that reaches the caller`() {
        var taps = 0
        composeRule.setThemedContent {
            NimazActionPill {
                NimazPillActionButton(
                    Icons.Default.Share, "Next", { taps++ },
                    style = NimazPillActionStyle.PRIMARY,
                )
            }
        }
        composeRule.onNodeWithContentDescription("Next")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performClick()
        assertThat(taps).isEqualTo(1)
    }
}
