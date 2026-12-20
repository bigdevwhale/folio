package app.folio

import androidx.test.core.app.ApplicationProvider
import app.folio.data.Backup
import app.folio.data.Draft
import app.folio.data.FolioDb
import app.folio.data.Library
import app.folio.domain.Lang
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** A caption under the photo and files kept with the page survive the draft, the page and a backup. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class KeepsakeTest {
    private lateinit var lib: Library

    @Before fun init() {
        Lang.ru = true
        FolioDb.forget()
        lib = Library(ApplicationProvider.getApplicationContext())
    }

    @Test fun captionAndFilesAreKept() = runBlocking {
        lib.seedIfEmpty(false)
        val s = lib.shelf.first()
        val book = s.books.first().id
        val ticket = File(lib.media, "abcd1234-Билет в театр.pdf").apply { writeText("%PDF") }
        assertEquals("Билет в театр.pdf", Backup.fileName(ticket.path))

        val d = Draft(book, s.chaptersOf(book).first().id, title = "Театр", photo = "res:0", caption = "Мы у входа", files = listOf(ticket.path))
        assertEquals(d.caption, Draft.of(d.json())!!.caption)
        assertEquals(d.files, Draft.of(d.json())!!.files)

        val fed = lib.feed(d)
        val p = lib.shelf.first().page(fed.page)!!
        assertEquals("Мы у входа", p.caption)
        assertEquals(listOf(ticket.path), p.fileList)

        // a page with only a file on it is not empty
        assertFalse(Draft(book, 0, files = listOf(ticket.path)).empty)
    }
}
