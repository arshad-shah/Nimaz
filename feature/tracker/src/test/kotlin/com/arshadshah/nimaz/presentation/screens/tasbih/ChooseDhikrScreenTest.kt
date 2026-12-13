package com.arshadshah.nimaz.presentation.screens.tasbih

import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsActions
import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.core.app.ApplicationProvider
import com.arshadshah.nimaz.core.ui.R
import com.arshadshah.nimaz.domain.model.TasbihCategory
import com.arshadshah.nimaz.domain.model.TasbihPreset
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihCounterUiState
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihEvent
import com.arshadshah.nimaz.presentation.viewmodel.tracker.TasbihPresetsUiState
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
 * Choosing what to count.
 *
 * Two filters compose here — a tab and a search box — and they are `&&`-ed inside the screen
 * rather than derived in the ViewModel, so nothing outside this file has ever run them. The
 * failure they hide is silent: a list that quietly shows the wrong set still looks like a list
 * of adhkar, and the user's own custom dhikr simply appears to have vanished.
 *
 * Deleting is the other thing worth pinning. It is behind a confirmation because it is
 * irreversible, and the dialog's cancel arm — the one that must *not* delete — is exactly the
 * arm no manual pass ever exercises twice.
 *
 * Tall on purpose: the list is a `LazyColumn` and the tab strip a `LazyRow`, so at phone height
 * neither composes in full and an assertion about filtering would be an assertion about
 * viewport size instead.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2200dp")
class ChooseDhikrScreenTest {

    @get:Rule
    val composeRule = createComponentComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun preset(
        id: Long,
        name: String,
        category: TasbihCategory?,
        translation: String? = null,
        target: Int = 33,
        arabic: String? = null,
    ) = TasbihPreset(
        id = id,
        name = name,
        arabicText = arabic,
        transliteration = null,
        translation = translation,
        targetCount = target,
        category = category,
        reference = null,
        isDefault = category != TasbihCategory.CUSTOM,
        displayOrder = 0,
        createdAt = 0L,
        updatedAt = 0L,
    )

    private val subhanAllah =
        preset(1, "SubhanAllah", TasbihCategory.AFTER_PRAYER, "Glory be", arabic = "سُبْحَانَ ٱللَّٰهِ")
    private val morningDua = preset(2, "Morning remembrance", TasbihCategory.MORNING)
    private val eveningDua = preset(3, "Evening remembrance", TasbihCategory.EVENING)
    private val mine = preset(9, "My own dhikr", TasbihCategory.CUSTOM, target = 7)

    private val presetsState = MutableStateFlow(
        TasbihPresetsUiState(
            defaultPresets = listOf(subhanAllah, morningDua, eveningDua),
            customPresets = listOf(mine),
            favorites = setOf(2L),
            isLoading = false,
        )
    )
    private val counterState = MutableStateFlow(TasbihCounterUiState())
    private val events = mutableListOf<TasbihEvent>()
    private var backs = 0
    private var addPresetTaps = 0
    private val edits = mutableListOf<Long>()

    private val viewModel: TasbihViewModel = mockk(relaxed = true) {
        every { this@mockk.presetsState } returns this@ChooseDhikrScreenTest.presetsState
        every { this@mockk.counterState } returns this@ChooseDhikrScreenTest.counterState
        every { onEvent(any()) } answers { events += firstArg<TasbihEvent>() }
    }

    private fun setContent() {
        composeRule.setThemedContent {
            ChooseDhikrScreen(
                onBack = { backs++ },
                onNavigateToAddPreset = { addPresetTaps++ },
                onEditPreset = { edits += it },
                viewModel = viewModel,
            )
        }
    }

    private fun string(@StringRes res: Int, vararg args: Any): String =
        context.getString(res, *args)

    @Test
    fun `the All tab shows every default and every custom dhikr`() {
        setContent()

        composeRule.onNodeWithText(subhanAllah.name).assertExists()
        composeRule.onNodeWithText(morningDua.name).assertExists()
        composeRule.onNodeWithText(eveningDua.name).assertExists()
        composeRule.onNodeWithText(mine.name).assertExists()
    }

    @Test
    fun `the dhikr counted most recently lead the All tab under Recent`() {
        presetsState.value = presetsState.value.copy(recentPresetIds = listOf(3L, 1L))
        setContent()

        composeRule.onNodeWithText(string(R.string.tasbih_recent)).assertExists()
        // Each recent dhikr appears twice: once under Recent, once in its place in the list.
        composeRule.onAllNodesWithText(eveningDua.name).assertCountEquals(2)
        composeRule.onAllNodesWithText(subhanAllah.name).assertCountEquals(2)
        composeRule.onAllNodesWithText(morningDua.name).assertCountEquals(1)
        // Recent comes first.
        val recentTop = composeRule.onNodeWithText(string(R.string.tasbih_recent))
            .fetchSemanticsNode().boundsInRoot.top
        val listTop = composeRule.onAllNodesWithText(morningDua.name)[0]
            .fetchSemanticsNode().boundsInRoot.top
        assertThat(recentTop).isLessThan(listTop)
    }

    @Test
    fun `Recent stays out of a filtered tab`() {
        presetsState.value = presetsState.value.copy(recentPresetIds = listOf(3L))
        setContent()

        composeRule.onNodeWithText(string(R.string.tasbih_category_morning)).performClick()

        composeRule.onNodeWithText(string(R.string.tasbih_recent)).assertDoesNotExist()
    }

    @Test
    fun `a category tab keeps only that category`() {
        setContent()

        composeRule.onNodeWithText(string(R.string.tasbih_category_morning)).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(morningDua.name).assertExists()
        composeRule.onNodeWithText(subhanAllah.name).assertDoesNotExist()
        composeRule.onNodeWithText(eveningDua.name).assertDoesNotExist()
    }

    @Test
    fun `the Mine tab keeps only what the user created`() {
        setContent()

        composeRule.onNodeWithText(string(R.string.tasbih_category_mine)).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(mine.name).assertExists()
        composeRule.onNodeWithText(subhanAllah.name).assertDoesNotExist()
    }

    @Test
    fun `the favourites tab keeps only the favourites`() {
        setContent()

        // U13: the tab is labelled with a word (TalkBack read the old "★" as "black star").
        composeRule.onNodeWithText("★").assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.favorites)).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(morningDua.name).assertExists()
        composeRule.onNodeWithText(subhanAllah.name).assertDoesNotExist()
        composeRule.onNodeWithText(mine.name).assertDoesNotExist()
    }

    @Test
    fun `search matches a translation, not only a name`() {
        setContent()

        // `NimazSearchBar` carries its placeholder as a content description rather than as text.
        composeRule.onNodeWithContentDescription(string(R.string.tasbih_search_dhikr))
            .performTextInput("glory")
        composeRule.waitForIdle()

        // Case-insensitive, and against the English gloss — someone searching for what a dhikr
        // *means* has no other way to find it.
        composeRule.onNodeWithText(subhanAllah.name).assertExists()
        composeRule.onNodeWithText(morningDua.name).assertDoesNotExist()
    }

    @Test
    fun `search and tab narrow together rather than one replacing the other`() {
        setContent()

        composeRule.onNodeWithText(string(R.string.tasbih_category_morning)).performClick()
        composeRule.onNodeWithContentDescription(string(R.string.tasbih_search_dhikr))
            .performTextInput("evening")
        composeRule.waitForIdle()

        // "Evening remembrance" matches the query but not the tab, so nothing survives. A screen
        // that let the query win would show a dhikr from a category the user filtered out.
        composeRule.onNodeWithText(eveningDua.name).assertDoesNotExist()
        composeRule.onNodeWithText(morningDua.name).assertDoesNotExist()
    }

    @Test
    fun `picking a dhikr selects it and goes back`() {
        setContent()

        composeRule.onNodeWithText(subhanAllah.name).performClick()

        assertThat(events).containsExactly(TasbihEvent.SelectPreset(subhanAllah))
        assertThat(backs).isEqualTo(1)
    }

    @Test
    fun `free count clears the selection and goes back`() {
        setContent()

        composeRule.onNodeWithText(string(R.string.tasbih_free_count_subtitle)).performClick()

        assertThat(events).containsExactly(TasbihEvent.ClearPreset)
        assertThat(backs).isEqualTo(1)
    }

    @Test
    fun `the star on a row toggles that row's dhikr`() {
        setContent()

        // Every row publishes an identically-described star, so the list is narrowed to one row
        // first — an unqualified match would assert against whichever row came first and pass
        // whatever the tap actually reached.
        composeRule.onNodeWithText(string(R.string.tasbih_category_mine)).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription(string(R.string.add_to_favorites)).performClick()

        assertThat(events).containsExactly(TasbihEvent.ToggleFavorite(mine.id))
    }

    @Test
    fun `only a custom dhikr offers an edit control`() {
        setContent()

        // Four rows are listed and exactly one of them is the user's own. The default adhkar are
        // not theirs to change, and an edit control on one would let a typo be saved over
        // shipped content. Edit lives in the row's swipe tray, which is also a TalkBack action.
        val edit = string(R.string.tasbih_edit_preset)
        composeRule.onAllNodes(hasCustomAction(edit)).assertCountEquals(1)

        runCustomAction(edit)

        assertThat(edits).containsExactly(mine.id)
    }

    @Test
    fun `a row shows the dhikr's Arabic where it has some, and nothing where it has none`() {
        setContent()

        // The Arabic line is the dhikr as it is actually said; a row that dropped it would leave
        // the user matching adhkar by their English names alone.
        composeRule.onNodeWithText(subhanAllah.arabicText!!).assertExists()
        // And a custom dhikr saved without Arabic gets no empty line where one would be.
        composeRule.onNodeWithText(mine.name).assertExists()
        composeRule.onAllNodesWithText(subhanAllah.arabicText!!).assertCountEquals(1)
    }

    @Test
    fun `a row reports its target count`() {
        setContent()

        composeRule.onNodeWithText("${mine.targetCount}×").assertExists()
    }

    @Test
    fun `swiping a custom dhikr reveals Delete, which asks first, and cancelling keeps it`() {
        setContent()

        swipeAwayRowNamed(mine.name)
        // A long swipe only opens the tray here: Delete has no Undo, so it is never one gesture.
        composeRule.onNodeWithText(string(R.string.tasbih_delete_preset_title)).assertDoesNotExist()
        // A dhikr row (~70dp) is shorter than a labelled tray button, so the tray is compact:
        // "Delete" is the circle's spoken name, not a visible label.
        composeRule.onNodeWithContentDescription(string(R.string.delete)).performClick()

        composeRule.onNodeWithText(string(R.string.tasbih_delete_preset_title)).assertExists()
        composeRule.onNodeWithText(string(R.string.cancel)).performClick()
        composeRule.waitForIdle()

        // The cancel arm is the one a manual pass never runs twice, and the one whose failure is
        // unrecoverable: the row is gone and the dhikr with it.
        assertThat(events).isEmpty()
        composeRule.onNodeWithText(mine.name).assertExists()
    }

    @Test
    fun `confirming the dialog deletes the dhikr that was swiped`() {
        setContent()

        swipeAwayRowNamed(mine.name)
        composeRule.onNodeWithContentDescription(string(R.string.delete)).performClick()
        composeRule.onNode(hasText(string(R.string.delete)) and hasAnyAncestor(isDialog())).performClick()

        assertThat(events).containsExactly(TasbihEvent.DeleteCustomPreset(mine.id))
    }

    @Test
    fun `the add row leads to the form`() {
        setContent()

        composeRule.onNodeWithText(string(R.string.new_tasbih)).performClick()

        assertThat(addPresetTaps).isEqualTo(1)
    }

    /**
     * Swipes the row named [rowText] end-to-start, far enough to pass the dismiss threshold.
     *
     * Explicit coordinates rather than a bare `swipeLeft()`: the gesture travels across the node
     * it is addressed to, and a threshold measured against the row's width is not reached by a
     * default swipe that starts at its centre.
     */
    private fun swipeAwayRowNamed(rowText: String) {
        composeRule.onNodeWithText(rowText).performTouchInput {
            swipeLeft(startX = right - 1f, endX = left + 1f, durationMillis = 200)
        }
        composeRule.waitForIdle()
    }


    @Test
    fun `the tabs are selectable 48dp chips that say which is selected`() {
        // U14: 26dp badges with no selected state.
        setContent()

        val all = composeRule.onNodeWithText(string(R.string.all))
        all.assertIsSelected().assertTouchHeightIsEqualTo(48.dp)
        composeRule.onNodeWithText(string(R.string.tasbih_category_mine)).assertIsNotSelected()
            .performClick()
        composeRule.onNodeWithText(string(R.string.tasbih_category_mine)).assertIsSelected()
    }

    // ── U17 ─────────────────────────────────────────────────────────────────────

    /** U17: an empty Favourites tab was a blank screen with nothing to say why. */
    @Test
    fun `an empty favourites tab says how to add one`() {
        presetsState.value = presetsState.value.copy(favorites = emptySet())
        setContent()

        composeRule.onNodeWithText(string(R.string.favorites)).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(string(R.string.no_favorites_yet)).assertExists()
        composeRule.onNodeWithText(string(R.string.tasbih_favourites_empty_hint)).assertExists()
    }

    @Test
    fun `an empty Mine tab says how to make one`() {
        presetsState.value = presetsState.value.copy(customPresets = emptyList())
        setContent()

        composeRule.onNodeWithText(string(R.string.tasbih_category_mine)).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(string(R.string.tasbih_mine_empty_title)).assertExists()
    }

    /** U17: the star said "Add to favorites" whether or not the dhikr already was one. */
    @Test
    fun `the star on a favourite offers to remove it`() {
        setContent()

        // Morning remembrance (id 2) is the favourite; the other three offer to add.
        composeRule.onAllNodesWithContentDescription(string(R.string.remove_from_favorites))
            .assertCountEquals(1)
        composeRule.onAllNodesWithContentDescription(string(R.string.add_to_favorites))
            .assertCountEquals(3)
    }

    /** U17: deleting a custom dhikr was swipe-only, which TalkBack cannot do. */
    @Test
    fun `a custom dhikr offers Delete as an accessibility action`() {
        setContent()

        runCustomAction(string(R.string.delete))

        composeRule.onNodeWithText(string(R.string.tasbih_delete_preset_title)).assertExists()
    }

    private fun hasCustomAction(label: String) = SemanticsMatcher("has custom action $label") { node ->
        node.config.getOrElse(SemanticsActions.CustomActions) { emptyList() }.any { it.label == label }
    }

    private fun runCustomAction(label: String) {
        val actions = composeRule.onNode(hasCustomAction(label)).fetchSemanticsNode()
            .config[SemanticsActions.CustomActions]
        composeRule.runOnIdle { actions.single { it.label == label }.action() }
        composeRule.waitForIdle()
    }

    @Test
    fun `the dhikr being counted is the chosen card, and free count is not`() {
        counterState.value = TasbihCounterUiState(selectedPreset = subhanAllah)
        setContent()

        composeRule.onNode(radio(subhanAllah.name)).assertIsSelected()
        composeRule.onNode(radio(morningDua.name)).assertIsNotSelected()
        composeRule.onNode(radio(string(R.string.free_count_label))).assertIsNotSelected()
    }

    @Test
    fun `with no dhikr chosen, free count is the chosen card`() {
        setContent()

        composeRule.onNode(radio(string(R.string.free_count_label))).assertIsSelected()
        composeRule.onNode(radio(subhanAllah.name)).assertIsNotSelected()
    }

    private fun radio(text: String) =
        androidx.compose.ui.test.hasText(text) and androidx.compose.ui.test.SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.Role,
            androidx.compose.ui.semantics.Role.RadioButton,
        )
}
