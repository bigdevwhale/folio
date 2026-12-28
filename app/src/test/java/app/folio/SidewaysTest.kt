package app.folio

import androidx.activity.ComponentActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.test.core.app.ApplicationProvider
import app.folio.data.FolioDb
import app.folio.data.Library
import app.folio.data.Profile
import app.folio.data.Shelf
import app.folio.domain.Lang
import app.folio.ui.App
import app.folio.ui.BookScreen
import app.folio.ui.FolioTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A long entry read sideways: its pages follow one another and the book remembers the entry, not the sheet. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class SidewaysTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private lateinit var lib: Library

    private fun open(profile: Profile = Profile()): Long {
        Lang.ru = true; FolioDb.forget()
        lib = Library(ApplicationProvider.getApplicationContext())
        val shelf = runBlocking { lib.seedIfEmpty(true); lib.shelf.first() }
        val long = shelf.pages.first { it.shots.size == 3 }.id
        rule.setContent {
            val now: Shelf by lib.shelf.collectAsState(shelf)
            FolioTheme { BookScreen(App(lib, now, profile, rememberCoroutineScope(), {}, {}, { _, _ -> }, {}, null), "wander", shelf.pagesOf("wander").first { it.title.startsWith("Закат") }.id) }
        }
        return long
    }

    @Test fun theArrowsTurnEveryPageOfALongEntry() {
        open()
        val tag = hasText("5 · 1 из", substring = true)
        rule.onNodeWithText("›").performClick(); rule.waitForIdle()
        // the entry before the long one may be long itself
        repeat(3) { if (rule.onAllNodes(tag).fetchSemanticsNodes().isEmpty()) { rule.onNodeWithText("›").performClick(); rule.waitForIdle() } }
        rule.onNode(tag).assertIsDisplayed()
        rule.onNodeWithText("›").performClick(); rule.waitForIdle()
        rule.onNode(hasText("5 · 2 из", substring = true)).assertIsDisplayed()
        rule.onNodeWithText("‹").performClick(); rule.waitForIdle()
        rule.onNode(tag).assertIsDisplayed()
        assertEquals(4, runBlocking { lib.shelf.first() }.book("wander")!!.last)
    }

    @Test fun theContentsLeadToTheFirstPageOfAnEntry() {
        open()
        rule.onNodeWithText("☰").performClick(); rule.waitForIdle()
        rule.onNode(hasText("Себе через год") and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick); rule.waitForIdle()
        rule.onNodeWithText("— 6 —").assertIsDisplayed()
        rule.onNodeWithText("☰").performClick(); rule.waitForIdle()
        rule.onNode(hasText("Тропа на Воттоваару") and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick); rule.waitForIdle()
        rule.onNode(hasText("5 · 1 из", substring = true)).assertIsDisplayed()
    }

    @Test fun aScrollingBookKeepsOnePagePerEntry() {
        open(Profile(scroll = setOf("wander")))
        rule.onNodeWithText("›").performClick(); rule.waitForIdle()
        rule.onNodeWithText("— 5 —").assertIsDisplayed()
    }
}
