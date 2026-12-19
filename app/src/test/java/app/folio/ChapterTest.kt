package app.folio

import androidx.activity.ComponentActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import app.folio.data.Draft
import app.folio.data.FolioDb
import app.folio.data.Library
import app.folio.data.Profile
import app.folio.domain.Lang
import app.folio.ui.App
import app.folio.ui.ChapterControls
import app.folio.ui.FolioTheme
import app.folio.ui.Sheet
import app.folio.ui.TocLeaf
import app.folio.ui.bookLook
import app.folio.ui.leaves
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h720dp-xhdpi")
class ChapterTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private lateinit var lib: Library

    @Before fun init() {
        Lang.ru = true
        FolioDb.forget()
        lib = Library(ApplicationProvider.getApplicationContext())
    }

    @Test fun movePagesAndDraftWithoutLosingTheirContents() = runBlocking {
        lib.seedIfEmpty(true)
        val before = lib.shelf.first()
        val (georgia, karelia, someday) = before.chaptersOf("wander")
        val draft = Draft("wander", georgia.id, text = "В пути")
        lib.saveDraft(draft)
        lib.setProfile { it.copy(lastBook = draft.book, lastChapter = draft.chapter) }
        assertFalse(lib.removeChapter(georgia, before.chaptersOf("elder").first().id))
        assertFalse(lib.removeChapter(georgia, georgia.id))
        val own = lib.addChapter("wander", "  Походы  ")
        assertTrue(lib.removeChapter(georgia, own))
        assertTrue(lib.removeChapter(karelia, own))
        assertTrue(lib.removeChapter(someday, own))
        val after = lib.shelf.first()
        val chapter = after.chaptersOf("wander").single()
        assertEquals("Походы", chapter.title)
        assertFalse(lib.removeChapter(chapter, georgia.id))
        assertEquals(before.pages.map { if (it.book == "wander") it.copy(chapter = own) else it }, after.pages)
        assertEquals(before.threads, after.threads)
        assertEquals(own, lib.profile.first().lastChapter)
        assertEquals(draft.copy(chapter = own), lib.draft())
    }

    @Test fun emptyChapterInContentsOpensWriterWithDraft() {
        val shelf = runBlocking {
            lib.seedIfEmpty(false)
            lib.addChapter("wander", "Волга")
            lib.shelf.first()
        }
        val (first, volga) = shelf.chaptersOf("wander")
        val draft = Draft("wander", first.id, text = "На берегу")
        lib.saveDraft(draft)
        var opened: Sheet? = null
        rule.setContent {
            val app = App(lib, shelf, Profile(), rememberCoroutineScope(), {}, { opened = it }, { _, _ -> }, {}, null)
            FolioTheme {
                TocLeaf(app, "wander", leaves(app, "wander"), bookLook(shelf.book("wander"), shelf.kind("wander"))) {}
            }
        }
        rule.onNodeWithText("Волга").performClick()
        assertEquals(Sheet.Write(draft.copy(chapter = volga.id), restored = true), opened)
    }

    @Test fun createSelectRenameAndRemoveFromWriter() {
        val initial = runBlocking { lib.seedIfEmpty(false); lib.shelf.first() }
        val start = initial.chaptersOf("wander").single()
        assertEquals("Первая глава", start.title)
        rule.setContent {
            val shelf by lib.shelf.collectAsState(initial)
            var selected by remember { mutableStateOf(start.id) }
            val app = App(lib, shelf, Profile(), rememberCoroutineScope(), {}, {}, { _, _ -> }, {}, null)
            FolioTheme { ChapterControls(app, "wander", selected) { selected = it } }
        }
        fun click(text: String) = rule.onNodeWithText(text).performClick()
        fun waitFor(text: String, count: Int) = rule.waitUntil(5000) {
            rule.onAllNodesWithText(text).fetchSemanticsNodes().size == count
        }
        click("+ Новая глава")
        val field = rule.onNode(hasSetTextAction())
        field.performTextReplacement("   ")
        rule.onNodeWithText("Добавить").assertIsNotEnabled()
        field.performTextReplacement("  первая глава ")
        rule.onNodeWithText("Добавить").assertIsNotEnabled()
        field.performTextReplacement("Байкал")
        click("Добавить")
        // The text field also matches the new title until the asynchronous insert closes the dialog.
        waitFor("Добавить", 0)
        waitFor("Байкал", 1)
        click("Байкал")
        waitFor("Изменить", 2)
        rule.onAllNodesWithText("Изменить")[1].performClick()
        field.performTextReplacement("Лето")
        click("Сохранить")
        waitFor("Изменить", 2)
        waitFor("Лето", 2)
        rule.onAllNodesWithText("Изменить")[1].performClick()
        click("Удалить главу")
        click("Удалить главу")
        waitFor("Первая глава", 2)
        click("Готово")
        assertEquals(listOf(start), runBlocking { lib.shelf.first().chaptersOf("wander") })
    }
}
