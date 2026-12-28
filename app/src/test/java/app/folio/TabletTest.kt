package app.folio

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import app.folio.data.Draft
import app.folio.data.FolioDb
import app.folio.data.Library
import app.folio.data.Profile
import app.folio.domain.Lang
import app.folio.ui.App
import app.folio.ui.BookScreen
import app.folio.ui.FolioTheme
import app.folio.ui.SheetHost
import app.folio.ui.WriteSheet
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1024dp-h640dp-land-mdpi")
class TabletTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private var width by mutableStateOf(1024.dp)

    private fun window(content: @Composable (App) -> Unit) {
        Lang.ru = true
        FolioDb.forget()
        val lib = Library(ApplicationProvider.getApplicationContext())
        val shelf = runBlocking { lib.seedIfEmpty(false); lib.shelf.first() }
        rule.setContent {
            val app = App(lib, shelf, Profile(), rememberCoroutineScope(), {}, {}, { _, _ -> }, {}, null)
            FolioTheme {
                Box(Modifier.fillMaxSize()) { Box(Modifier.width(width)) { content(app) } }
            }
        }
    }

    @Test fun contentsAndIndexShareTheWindowWithTheSamePage() {
        window { BookScreen(it, "elder", null) }
        rule.onNodeWithText("Оглавление").assertIsDisplayed()
        // the letter may take one page or several, by the window
        val third = hasText("— 3 —") or hasText("3 · 1 из", substring = true)
        val letter = hasText("Письмо от Старины")
        rule.onNode(letter and hasClickAction()).performClick()
        rule.onNode(third).assertIsDisplayed()
        rule.onNodeWithText("А–Я").performClick()
        rule.onNodeWithText("Именной").assertIsDisplayed()
        rule.onNode(third).assertIsDisplayed()
        rule.runOnIdle { width = 600.dp }
        rule.onNode(third).assertIsDisplayed()
        rule.onNode(letter and !hasClickAction()).assertIsDisplayed()
        rule.runOnIdle { width = 1024.dp }
        rule.onNode(third).assertIsDisplayed()
        rule.onNodeWithText("Именной").assertIsDisplayed()
    }

    @Test fun draftSurvivesSingleAndDoubleColumnLayouts() {
        window { app ->
            SheetHost(true, {}, writing = true) {
                WriteSheet(app, Draft("wander", app.shelf.chaptersOf("wander").first().id))
            }
        }
        rule.onNodeWithText("Вклейки и поля").assertIsDisplayed()
        rule.onAllNodes(hasSetTextAction())[0].performTextReplacement("Горный перевал")
        rule.runOnIdle { width = 390.dp }
        rule.onNodeWithText("Вклейки и поля").assertDoesNotExist()
        rule.onNodeWithText("Горный перевал").assertIsDisplayed()
        rule.runOnIdle { width = 1024.dp }
        rule.onNodeWithText("Вклейки и поля").assertIsDisplayed()
        rule.onNodeWithText("Горный перевал").assertIsDisplayed()
    }
}
