package app.folio

import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.folio.data.Draft
import app.folio.data.FolioDb
import app.folio.data.Library
import app.folio.data.M6_7
import app.folio.data.Shot
import app.folio.domain.Lang
import app.folio.ui.Spot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Several photos and a point on the map: in the draft, on the page, in a backup, and an old library brought up to date. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ManyPhotosTest {
    private val c get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private lateinit var lib: Library

    @Before fun init() { Lang.ru = true; FolioDb.forget(); lib = Library(c) }

    private val five = listOf(Shot("res:0", "раз"), Shot("res:1"), Shot("res:2", "три"), Shot("res:3"), Shot("res:4", "пять"))

    @Test fun keptEverywhere() = runBlocking {
        lib.seedIfEmpty(false)
        val s = lib.shelf.first(); val book = s.books.first().id
        val file = File(lib.media, "one.jpg").apply { writeText("jpg") }
        val shots = five.dropLast(1) + Shot(file.path, "пять")
        val d = Draft(book, s.chaptersOf(book).first().id, title = "Поход", text = "<u>Шли</u> долго", lat = 63.075, lon = -32.5).withShots(shots)
        assertEquals(d, Draft.of(d.json()))
        val id = lib.feed(d).page
        fun check(p: app.folio.data.PageRow) { assertEquals(shots, p.shots); assertEquals(63.075, p.lat!!, 0.0); assertEquals(-32.5, p.lon!!, 0.0) }
        check(lib.shelf.first().page(id)!!)
        val zip = File(c.cacheDir, "copy.zip")
        lib.backup(Uri.fromFile(zip)); file.delete(); lib.delete(lib.shelf.first().page(id)!!)
        lib.restore(Uri.fromFile(zip))
        check(lib.shelf.first().page(id)!!); assertEquals("jpg", file.readText())
        val md = File(c.cacheDir, "texts.zip"); lib.markdown(Uri.fromFile(md))
        val text = java.util.zip.ZipFile(md).use { z -> z.entries().asSequence().filter { it.name.endsWith(".md") }.joinToString { z.getInputStream(it).readBytes().decodeToString() } }
        assert("geo:63.07500,-32.50000" in text && "![пять](media/one.jpg)" in text) { text }
    }

    @Test fun takingAPhotoOffKeepsTheOthersInPlace() {
        val lay = Spot.json(mapOf("photo" to Spot(1f, 1f), "photo2" to Spot(2f, 2f), "photo4" to Spot(4f, 4f), "sticker" to Spot(9f, 9f)))
        val d = Draft("elder", 1, layout = lay).withShots(five).dropShot(1)
        assertEquals(listOf("res:0", "res:2", "res:3", "res:4"), d.shots.map { it.path })
        assertEquals(mapOf("photo" to 1f, "photo3" to 4f, "sticker" to 9f), Spot.parse(d.layout).mapValues { it.value.x })
        val first = Draft("elder", 1).withShots(five).dropShot(0)
        assertEquals("res:1", first.photo); assertEquals("", first.caption); assertNull(first.lat)
    }

    /** The tables of version 6 as Room wrote them, one page in, then the app opens the file. */
    @Test fun anOldLibraryOpens() = runBlocking {
        val schema = org.json.JSONObject(File("schemas/app.folio.data.FolioDb/6.json").readText()).getJSONObject("database")
        val name = "old.db"; c.deleteDatabase(name); c.getDatabasePath(name).parentFile!!.mkdirs()
        android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(c.getDatabasePath(name), null).use { db ->
            val all = schema.getJSONArray("entities")
            for (i in 0 until all.length()) all.getJSONObject(i).let { db.execSQL(it.getString("createSql").replace("\${TABLE_NAME}", it.getString("tableName"))) }
            val setup = schema.getJSONArray("setupQueries"); for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.execSQL("INSERT INTO pages (book, chapter, day, title, text, mood, people, tags, photo, caption, voiceSec, vignette, inbox, created) VALUES ('elder', 1, 5, 'Старая', '==да==', 'joy', '', '', 'res:2', 'подпись', 0, 0, 0, 0)")
            db.version = 6
        }
        val db = Room.databaseBuilder(c, FolioDb::class.java, name).addMigrations(M6_7).build()
        val p = db.dao().allPages().single()
        assertEquals(listOf(Shot("res:2", "подпись")), p.shots); assertNull(p.lat); db.close()
    }
}
