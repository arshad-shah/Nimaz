package com.arshadshah.nimaz.presentation.screens.tasbih

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.click
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.performTouchInput
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihPresetsUiState
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.navigation.ScreenTags
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.TasbihCategory
import com.arshadshah.nimaz.domain.model.TasbihPreset
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihCounterStyle
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihCounterUiState
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihEvent
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihStatsUiState
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihViewModel
import com.arshadshah.nimaz.testing.compose.createComponentComposeRule
import com.arshadshah.nimaz.testing.compose.setThemedContent
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The counter itself — 463 lines and, until now, not one of them ever run on the JVM.
 *
 * `TasbihCounterTest` in `:app/src/androidTest` taps the circle on a device; nothing asserted
 * what the *screen* does with the state it is handed. The failures that leaves open are ones a
 * user notices immediately and cannot work around: a tap that raises no `Increment` (the count
 * is written to Room, so a lost tap is a permanently wrong total), a mode toggle that reports
 * the wrong style, and a reset control wired to the wrong event. Every one of them looks
 * identical on screen.
 *
 * The two counter modes are both pinned because they are different code paths behind one
 * `Crossfade`: classic renders a semantics-addressable circle, beads render a `Canvas` with no
 * text in it at all, and only the classic one has ever been exercised anywhere.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class TasbihScreenTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val counterState: MutableStateFlow<TasbihCounterUiState> = MutableStateFlow(TasbihCounterUiState(isActive = true))
    private val statsState = MutableStateFlow(TasbihStatsUiState(isLoading = false))
    private val presetsState = MutableStateFlow(TasbihPresetsUiState(isLoading = false))
    private val events = mutableListOf<TasbihEvent>()
    private val navigations = mutableListOf<String>()

    private val viewModel: TasbihViewModel = mockk(relaxed = true) {
        every { this@mockk.counterState } returns this@TasbihScreenTest.counterState
        every { this@mockk.statsState } returns this@TasbihScreenTest.statsState
        every { this@mockk.presetsState } returns this@TasbihScreenTest.presetsState
        every { onEvent(any()) } answers {
            val event = firstArg<TasbihEvent>()
            events += event
            // Enough of the ViewModel to see the header follow a choice made in the sheet.
            if (event is TasbihEvent.SelectPreset) {
                this@TasbihScreenTest.counterState.value =
                    this@TasbihScreenTest.counterState.value.copy(selectedPreset = event.preset)
            }
            // ...and the frame follow the Beads/Classic switch.
            if (event is TasbihEvent.SetCounterStyle) {
                this@TasbihScreenTest.counterState.value =
                    this@TasbihScreenTest.counterState.value.copy(counterStyle = event.style)
            }
        }
    }

    private val preset = TasbihPreset(
        id = 7L,
        name = "SubhanAllah",
        arabicText = "سُبْحَانَ ٱللَّٰهِ",
        transliteration = "SubhanAllah",
        translation = "Glory be to Allah",
        targetCount = 33,
        category = TasbihCategory.AFTER_PRAYER,
        reference = "Sahih Muslim",
        isDefault = true,
        displayOrder = 0,
        createdAt = 0L,
        updatedAt = 0L,
    )

    private fun setContent() {
        composeRule.setThemedContent {
            TasbihScreen(
                onNavigateToHistory = { navigations += "history" },
                onNavigateToAddPreset = { navigations += "add" },
                onEditPreset = { navigations += "edit:$it" },
                onNavigateToSettings = { navigations += "settings" },
                viewModel = viewModel,
            )
        }
    }

    private fun string(@StringRes res: Int, vararg args: Any): String =
        context.getString(res, *args)

    @Test
    fun `the classic circle shows the running count and a tap on it increments`() {
        counterState.value = counterState.value.copy(count = 12, targetCount = 33)
        setContent()

        composeRule.onNodeWithTag(ScreenTags.TasbihCount, useUnmergedTree = true)
            .assertTextEquals("12")
        composeRule.onNodeWithTag(ScreenTags.TasbihCounter).performClick()

        // The single most consequential assertion in this file: the count is persisted, so a
        // tap that reaches no event is a permanently wrong total with no way for the user to
        // notice it happened.
        assertThat(events).containsExactly(TasbihEvent.Increment)
    }

    @Test
    fun `the circle invites a tap until a lap is done, then reports the laps`() {
        setContent()
        composeRule.onNodeWithText(string(R.string.tap_to_count)).assertExists()

        counterState.value = counterState.value.copy(count = 4, laps = 2)
        composeRule.waitForIdle()

        composeRule.onNodeWithText(string(R.string.tap_to_count)).assertDoesNotExist()
        composeRule.onAllNodesWithText(
            context.resources.getQuantityString(R.plurals.laps_format, 2, 2)
        ).onFirst().assertExists()
    }

    @Test
    fun `the capsule reads count over target`() {
        counterState.value = counterState.value.copy(count = 9, targetCount = 100)
        setContent()

        composeRule.onNodeWithText("9 / 100").assertIsDisplayed()
    }

    /** Opens the counter-style dropdown in the top bar and picks the style labelled [label]. */
    private fun chooseStyle(label: Int) {
        composeRule.onNodeWithTag(TasbihTags.ModeMenu).performClick()
        composeRule.onNodeWithText(string(label)).performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `choosing beads reports BEADS and choosing classic reports CLASSIC`() {
        setContent()

        chooseStyle(R.string.tasbih_mode_beads)
        assertThat(events).containsExactly(
            TasbihEvent.SetCounterStyle(TasbihCounterStyle.BEADS)
        )

        events.clear()
        chooseStyle(R.string.tasbih_mode_classic)
        assertThat(events).containsExactly(
            TasbihEvent.SetCounterStyle(TasbihCounterStyle.CLASSIC)
        )
    }

    /**
     * The header is the glass-pill bar every tab uses, titled "Tasbih" (#783), and the counter
     * style is a dropdown in it, like the Quran reader's reading mode — not a switch in the
     * content. The dropdown is closed until asked for, and the dhikr comes first in the frame.
     * A pick still switches: Beads turns the frame into beads (its palette action appears), and
     * Classic turns it back.
     */
    @Test
    fun `the counter style is a dropdown in the Tasbih title bar and still switches`() {
        setContent()

        composeRule.onNode(hasText(string(R.string.nav_tab_tasbih)) and isHeading())
            .assertIsDisplayed()
        composeRule.onNodeWithContentDescription(string(R.string.tasbih_counter_style))
            .assertIsDisplayed()
        // No switch in the content: the style names appear only once the menu opens.
        composeRule.onNodeWithText(string(R.string.tasbih_mode_beads)).assertDoesNotExist()

        composeRule.onNodeWithContentDescription(string(R.string.tasbih_bead_design))
            .assertDoesNotExist()
        chooseStyle(R.string.tasbih_mode_beads)
        assertThat(counterState.value.counterStyle).isEqualTo(TasbihCounterStyle.BEADS)
        composeRule.onNodeWithContentDescription(string(R.string.tasbih_bead_design))
            .assertIsDisplayed()
        // The menu closes on a pick.
        composeRule.onNodeWithText(string(R.string.tasbih_mode_classic)).assertDoesNotExist()

        chooseStyle(R.string.tasbih_mode_classic)
        assertThat(counterState.value.counterStyle).isEqualTo(TasbihCounterStyle.CLASSIC)
        composeRule.onNodeWithContentDescription(string(R.string.tasbih_bead_design))
            .assertDoesNotExist()
    }

    @Test
    fun `the design button belongs to beads mode alone`() {
        setContent()
        // Classic: the palette button would open a picker for a strand that is not on screen.
        composeRule.onNodeWithContentDescription(string(R.string.tasbih_bead_design))
            .assertDoesNotExist()

        counterState.value = counterState.value.copy(counterStyle = TasbihCounterStyle.BEADS)
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription(string(R.string.tasbih_bead_design))
            .assertExists()
    }

    @Test
    fun `the design button opens the picker and a choice is reported`() {
        counterState.value = counterState.value.copy(counterStyle = TasbihCounterStyle.BEADS)
        setContent()

        composeRule.onNodeWithContentDescription(string(R.string.tasbih_bead_design))
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(string(R.string.tasbih_bead_jade)).performClick()

        assertThat(events).contains(TasbihEvent.SetBeadDesign("jade"))
    }

    @Test
    fun `handedness is set from the design sheet`() {
        counterState.value = counterState.value.copy(counterStyle = TasbihCounterStyle.BEADS)
        setContent()

        composeRule.onNodeWithContentDescription(string(R.string.tasbih_bead_design))
            .performClick()
        composeRule.waitForIdle()
        // The row's label is not the control — the switch beside it is, and it is the only
        // toggleable node in the sheet (Sound and Vibration in the pill are toggles too).
        composeRule.onNode(
            isToggleable() and !hasAnyAncestor(hasTestTag(TasbihTags.Controls))
        ).performClick()

        // The strand advances the other way for a left-handed user; nothing else on the screen
        // says which way it currently goes.
        assertThat(events).contains(TasbihEvent.SetLeftHanded(true))
    }

    @Test
    fun `with sound on and vibration off the toggles flip the other way`() {
        // The controls are NimazIconButtons now (U15): their state still reaches the event.
        counterState.value = counterState.value.copy(soundEnabled = true, vibrationEnabled = false)
        setContent()

        composeRule.onNodeWithContentDescription(string(R.string.tasbih_sound)).performClick()
        composeRule.onNodeWithContentDescription(string(R.string.tasbih_vibration)).performClick()

        assertThat(events).containsExactly(
            TasbihEvent.ToggleSound(false),
            TasbihEvent.ToggleVibration(true),
        ).inOrder()
    }

    @Test
    fun `the three controls raise reset, sound and vibration`() {
        setContent()

        composeRule.onNodeWithContentDescription(string(R.string.reset_action)).performClick()
        composeRule.onNodeWithContentDescription(string(R.string.tasbih_sound)).performClick()
        composeRule.onNodeWithContentDescription(string(R.string.tasbih_vibration)).performClick()

        // Each toggle sends the *opposite* of what is currently set — a control that echoed the
        // current value back would look live and do nothing.
        assertThat(events).containsExactly(
            TasbihEvent.Reset,
            TasbihEvent.ToggleSound(true),
            TasbihEvent.ToggleVibration(false),
        ).inOrder()
    }

    // ── The header: the dhikr being counted, and the way to change it ────────────

    private val alhamdulillah = preset.copy(
        id = 8L,
        name = "Alhamdulillah",
        arabicText = "ٱلْحَمْدُ لِلَّٰهِ",
        translation = "All praise is for Allah",
    )

    @Test
    fun `the header names the selected dhikr in Arabic and by name`() {
        counterState.value = counterState.value.copy(selectedPreset = preset)
        setContent()

        composeRule.onNodeWithText(preset.name, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText(preset.arabicText!!, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `with no dhikr chosen the header reads as a free count`() {
        counterState.value = counterState.value.copy(selectedPreset = null)
        setContent()

        composeRule.onNodeWithText(string(R.string.free_count_label), useUnmergedTree = true)
            .assertIsDisplayed()
    }

    @Test
    fun `a dhikr saved without Arabic still names itself in the header`() {
        val bare = preset.copy(arabicText = null, translation = null, transliteration = null)
        counterState.value = counterState.value.copy(selectedPreset = bare)
        setContent()

        composeRule.onNodeWithText(bare.name, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `the header is one 48dp Change dhikr control`() {
        counterState.value = counterState.value.copy(selectedPreset = preset)
        setContent()

        val header = composeRule.onNodeWithTag(TasbihTags.DhikrHeader)
        header.assertHasClickAction()
        header.assert(hasContentDescription(string(R.string.tasbih_change_dhikr)))
        val b = header.getUnclippedBoundsInRoot()
        assertThat((b.bottom - b.top).value).isAtLeast(48f)
    }

    @Test
    fun `the header opens the dhikr list as a sheet over the counter`() {
        presetsState.value = presetsState.value.copy(
            defaultPresets = listOf(preset, alhamdulillah),
            recentPresetIds = listOf(8L),
        )
        counterState.value = counterState.value.copy(selectedPreset = preset)
        setContent()

        composeRule.onNodeWithTag(TasbihTags.DhikrHeader).performClick()
        composeRule.waitForIdle()

        // The list's own parts: search, the category chips, Recent first, and New tasbih.
        composeRule.onNodeWithText(string(R.string.tasbih_search_dhikr)).assertExists()
        composeRule.onNodeWithText(string(R.string.tasbih_category_after_prayer)).assertExists()
        composeRule.onNodeWithText(string(R.string.tasbih_recent)).assertExists()
        composeRule.onNodeWithText(string(R.string.new_tasbih)).assertExists()
        // And the counter is still behind it: nothing navigated away.
        assertThat(navigations).isEmpty()
    }

    @Test
    fun `choosing a dhikr in the sheet selects it, closes the sheet and updates the header`() {
        presetsState.value = presetsState.value.copy(defaultPresets = listOf(preset, alhamdulillah))
        counterState.value = counterState.value.copy(selectedPreset = preset)
        setContent()

        composeRule.onNodeWithTag(TasbihTags.DhikrHeader).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(alhamdulillah.name).performClick()
        composeRule.waitForIdle()

        assertThat(events).contains(TasbihEvent.SelectPreset(alhamdulillah))
        assertThat(navigations).isEmpty()
        composeRule.onNodeWithText(string(R.string.tasbih_search_dhikr)).assertDoesNotExist()
        composeRule.onNodeWithText(alhamdulillah.name, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `free count in the sheet clears the dhikr and closes the sheet`() {
        counterState.value = counterState.value.copy(selectedPreset = preset)
        setContent()

        composeRule.onNodeWithTag(TasbihTags.DhikrHeader).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(string(R.string.free_count_label)).performClick()
        composeRule.waitForIdle()

        assertThat(events).contains(TasbihEvent.ClearPreset)
        composeRule.onNodeWithText(string(R.string.tasbih_search_dhikr)).assertDoesNotExist()
    }

    @Test
    fun `New tasbih in the sheet closes it and opens the form`() {
        setContent()

        composeRule.onNodeWithTag(TasbihTags.DhikrHeader).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(string(R.string.new_tasbih)).performClick()
        composeRule.waitForIdle()

        assertThat(navigations).containsExactly("add")
        composeRule.onNodeWithText(string(R.string.tasbih_search_dhikr)).assertDoesNotExist()
    }

    // ── The count chip and its sheet ────────────────────────────────────────────

    @Test
    fun `the count chip opens the target sheet with Target, Today and Laps`() {
        counterState.value = counterState.value.copy(selectedPreset = preset, count = 26, targetCount = 33)
        setContent()

        composeRule.onNodeWithTag(TasbihTags.CountChip)
            .assert(hasContentDescription(string(R.string.tasbih_target_and_today)))
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(string(R.string.tasbih_stat_target)).assertExists()
        composeRule.onNodeWithText(string(R.string.tasbih_stat_today)).assertExists()
        composeRule.onNodeWithText(string(R.string.tasbih_stat_laps)).assertExists()
    }

    @Test
    fun `the sheet's today tile counts the session in progress, not only what is saved`() {
        // 40 already banked, plus a session standing at 2 laps of 33 and 5 more. Reading
        // `baseTotalToday` alone would under-report by the whole live session — the number
        // someone opens this sheet to see.
        statsState.value = statsState.value.copy(baseTotalToday = 40)
        counterState.value = counterState.value.copy(
            selectedPreset = preset,
            count = 5,
            laps = 2,
            targetCount = 33,
        )
        setContent()

        composeRule.onNodeWithTag(TasbihTags.CountChip).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("111").assertExists()
    }

    @Test
    fun `the target stepper and its quick picks change the target`() {
        counterState.value = counterState.value.copy(selectedPreset = preset, targetCount = 33)
        setContent()

        composeRule.onNodeWithTag(TasbihTags.CountChip).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription(
            string(R.string.cd_increase_named, string(R.string.tasbih_stat_target))
        ).performClick()
        composeRule.onNodeWithText("1000").performClick()

        assertThat(events).containsAtLeast(
            TasbihEvent.SetTargetCount(34),
            TasbihEvent.SetTargetCount(1000),
        ).inOrder()
    }

    // ── No peek sheet ───────────────────────────────────────────────────────────

    @Test
    fun `there is no bottom peek sheet any more`() {
        counterState.value = counterState.value.copy(selectedPreset = preset, targetCount = 33)
        setContent()

        // The peek read "<name>\n<translation> · Target: 33" with an up-chevron and opened a
        // sheet holding a Change Dhikr button. None of it is on the counter now.
        composeRule.onAllNodesWithText(string(R.string.target_format, 33), substring = true)
            .assertCountEquals(0)
        composeRule.onAllNodesWithText(preset.translation!!, substring = true).assertCountEquals(0)
        composeRule.onAllNodesWithText(string(R.string.tasbih_change_dhikr)).assertCountEquals(0)
    }

    @Test
    fun `the history icon navigates`() {
        setContent()

        composeRule.onNodeWithContentDescription(string(R.string.history)).performClick()

        assertThat(navigations).containsExactly("history")
    }

    @Test
    @Config(qualifiers = "w840dp-h1200dp")
    fun `on a tablet the frame is one centred column, not a stretched one`() {
        counterState.value = counterState.value.copy(
            selectedPreset = preset,
            count = 3,
            counterStyle = TasbihCounterStyle.BEADS,
        )
        setContent()

        val stage = composeRule.onNodeWithTag(TasbihTags.Stage).getUnclippedBoundsInRoot()
        val width = (stage.right - stage.left).value
        assertThat(width).isAtMost(640f)
        // Centred: the same margin either side of an 840dp window.
        assertThat(stage.left.value).isWithin(1f).of(840f - stage.right.value)
        composeRule.onNodeWithTag(TasbihTags.DhikrHeader).assertIsDisplayed()
        composeRule.onNodeWithTag(TasbihTags.CountChip).assertIsDisplayed()
    }

    // ── The pill ────────────────────────────────────────────────────────────────

    @Test
    fun `the pill holds exactly Reset, Sound and Vibration, the last two as toggles`() {
        counterState.value = counterState.value.copy(soundEnabled = true, vibrationEnabled = false)
        setContent()

        val inPill = hasAnyAncestor(hasTestTag(TasbihTags.Controls))
        composeRule.onAllNodes(inPill and hasClickAction()).assertCountEquals(3)
        composeRule.onAllNodes(inPill and isToggleable()).assertCountEquals(2)
        composeRule.onNode(inPill and hasContentDescription(string(R.string.tasbih_sound))).assertIsOn()
        composeRule.onNode(inPill and hasContentDescription(string(R.string.tasbih_vibration))).assertIsOff()
        composeRule.onNode(inPill and hasContentDescription(string(R.string.reset_action)))
            .assert(androidx.compose.ui.test.SemanticsMatcher.keyNotDefined(
                androidx.compose.ui.semantics.SemanticsProperties.ToggleableState
            ))
    }

    // ── The stage ───────────────────────────────────────────────────────────────

    @Test
    fun `in beads mode a tap near a corner of the stage counts exactly one`() {
        counterState.value = counterState.value.copy(counterStyle = TasbihCounterStyle.BEADS)
        setContent()

        composeRule.onNodeWithTag(TasbihTags.Stage).performTouchInput {
            click(androidx.compose.ui.geometry.Offset(left + 6f, bottom - 6f))
        }
        composeRule.waitForIdle()

        assertThat(events).containsExactly(TasbihEvent.Increment)
    }

    @Test
    fun `in beads mode one long drag along the string counts exactly one`() {
        counterState.value = counterState.value.copy(counterStyle = TasbihCounterStyle.BEADS)
        setContent()

        composeRule.onNodeWithTag(TasbihTags.Stage).performTouchInput {
            swipe(
                start = androidx.compose.ui.geometry.Offset(left + width * 0.1f, bottom - height * 0.15f),
                end = androidx.compose.ui.geometry.Offset(right - width * 0.1f, top + height * 0.15f),
                durationMillis = 400,
            )
        }
        composeRule.waitForIdle()

        assertThat(events).containsExactly(TasbihEvent.Increment)
    }

    @Test
    fun `in beads mode the count chip carries the live region`() {
        counterState.value = counterState.value.copy(counterStyle = TasbihCounterStyle.BEADS, count = 4)
        setContent()

        // The ring is not on screen in beads mode, so the chip is what TalkBack announces.
        composeRule.onNodeWithText("4 / 33", useUnmergedTree = true).assert(
            androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(
                androidx.compose.ui.semantics.SemanticsProperties.LiveRegion
            )
        )
    }

    // ── P14 / U27 ───────────────────────────────────────────────────────────────

    /** P14: on and off differed only by a faded icon; TalkBack should say "Sound, on". */
    @Test
    fun `the sound and vibration buttons say whether they are on, and are 48dp`() {
        counterState.value = TasbihCounterUiState(isActive = true, soundEnabled = true, vibrationEnabled = false)
        setContent()

        val state = androidx.compose.ui.semantics.SemanticsProperties.StateDescription
        composeRule.onNodeWithContentDescription(string(R.string.tasbih_sound))
            .assert(androidx.compose.ui.test.SemanticsMatcher.expectValue(state, string(R.string.state_on)))
        composeRule.onNodeWithContentDescription(string(R.string.tasbih_vibration))
            .assert(androidx.compose.ui.test.SemanticsMatcher.expectValue(state, string(R.string.state_off)))

        for (label in listOf(R.string.reset_action, R.string.tasbih_sound, R.string.tasbih_vibration)) {
            val b = composeRule.onNodeWithContentDescription(string(label)).getUnclippedBoundsInRoot()
            assertThat((b.right - b.left).value).isAtLeast(48f)
            assertThat((b.bottom - b.top).value).isAtLeast(48f)
        }
    }

    /** P14: Reset used to lose the count at once. It now offers Undo. */
    @Test
    fun `reset offers an undo, and the undo is reported`() {
        counterState.value = TasbihCounterUiState(isActive = true, count = 12)
        setContent()

        composeRule.onNodeWithContentDescription(string(R.string.reset_action)).performClick()
        composeRule.onNodeWithText(string(R.string.tasbih_count_reset)).assertIsDisplayed()
        composeRule.onNodeWithText(string(R.string.undo)).performClick()
        composeRule.waitForIdle()

        assertThat(events).containsAtLeast(TasbihEvent.Reset, TasbihEvent.UndoReset).inOrder()
    }

    /** U27: a blind reader had no feedback per tap; the count is now announced as it changes. */
    @Test
    fun `the count is a live region`() {
        counterState.value = TasbihCounterUiState(isActive = true, count = 5)
        setContent()

        composeRule.onNodeWithTag(ScreenTags.TasbihCount, useUnmergedTree = true)
            .assert(
                androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(
                    androidx.compose.ui.semantics.SemanticsProperties.LiveRegion
                )
            )
    }
}
