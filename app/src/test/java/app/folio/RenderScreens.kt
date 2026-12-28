package app.folio

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import app.folio.data.Draft
import app.folio.data.Fed
import app.folio.data.Library
import app.folio.data.Profile
import app.folio.data.Shelf
import app.folio.domain.Lang
import app.folio.ui.App
import app.folio.ui.BindSheet
import app.folio.ui.BookScreen
import app.folio.ui.C
import app.folio.ui.Dock
import app.folio.ui.FeedScene
import app.folio.ui.FolioTheme
import app.folio.ui.LedgerScreen
import app.folio.ui.PlatesScreen
import app.folio.ui.ProfileSheet
import app.folio.ui.Screen
import app.folio.ui.SheetHost
import app.folio.ui.ShelfScreen
import app.folio.ui.SpellsScreen
import app.folio.ui.WriteSheet
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The screens drawn to PNGs from the demo shelf (`-Prender`). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class RenderScreens {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val out by lazy { File(System.getProperty("render.out") ?: "build/art", "screens").apply { mkdirs() } }

    private fun data(): Pair<Library, Pair<Shelf, Profile>> {
        Lang.ru = System.getProperty("render.lang") != "en"
        app.folio.data.FolioDb.forget()
        val lib = Library(ApplicationProvider.getApplicationContext())
        return runBlocking { lib.seedIfEmpty(true); lib to (lib.shelf.first() to lib.profile.first()) }
    }

    private fun shot(name: String, content: @Composable (App) -> Unit) {
        val (lib, sp) = data()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val scope = rememberCoroutineScope()
            val app = App(lib, sp.first, sp.second.copy(chat = "off", coached = true, seen = setOf("shelf", "book", "write", "ledger", "spells", "plates")), scope, {}, {}, { _, _ -> }, {}, null)
            FolioTheme { Box(Modifier.fillMaxSize().background(C.wood)) { content(app) } }
        }
        rule.mainClock.advanceTimeBy(1_200)
        rule.waitForIdle()
        rule.runOnUiThread {
            val view = rule.activity.window.decorView
            val image = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
            view.draw(android.graphics.Canvas(image))
            File(out, "$name.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun shelf() = shot("1-shelf") { ShelfScreen(it); Box(Modifier.fillMaxSize()) { Dock(Screen.Shelf, it, Modifier.align(androidx.compose.ui.Alignment.BottomCenter)) } }

    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    @Test fun tabletShelf() = shot("tablet-shelf") {
        ShelfScreen(it)
        Box(Modifier.fillMaxSize()) { Dock(Screen.Shelf, it, Modifier.align(androidx.compose.ui.Alignment.BottomCenter)) }
    }
    @Config(qualifiers = "w800dp-h1280dp-port-mdpi")
    @Test fun tabletPortrait() = shot("tablet-portrait") {
        ShelfScreen(it)
        Box(Modifier.fillMaxSize()) { Dock(Screen.Shelf, it, Modifier.align(androidx.compose.ui.Alignment.BottomCenter)) }
    }
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    @Test fun tabletBook() = shot("tablet-book") { a ->
        BookScreen(a, "elder", a.shelf.pagesOf("elder").first { p -> p.music != null && p.place != null }.id)
    }
    @Config(qualifiers = "w960dp-h600dp-land-mdpi")
    @Test fun tabletSmall() = shot("tablet-small") { BookScreen(it, "wander", null) }
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    @Test fun tabletWriter() = shot("tablet-writer") { app ->
        SheetHost(true, {}, writing = true) { WriteSheet(app, Draft("wander", app.shelf.chaptersOf("wander").first().id)) }
    }
    @Config(qualifiers = "w960dp-h600dp-land-mdpi")
    @Test fun tabletDraw() = shot("tablet-draw") { app.folio.ui.DrawPad(File("build"), {}) {} }
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    @Test fun tabletPlates() = shot("tablet-plates") { PlatesScreen(it) }
    @Config(qualifiers = "w800dp-h1280dp-port-mdpi")
    @Test fun tabletNote() = shot("tablet-note") { a -> BookScreen(a, "wander", a.shelf.pagesOf("wander").first().id) }
    @Config(qualifiers = "w1024dp-h640dp-land-mdpi")
    @Test fun tabletLedger() = shot("tablet-ledger") { LedgerScreen(it) }
    @Config(qualifiers = "w1024dp-h640dp-land-mdpi")
    @Test fun tabletSpells() = shot("tablet-spells") { SpellsScreen(it) }
    @Config(qualifiers = "w840dp-h560dp-land-mdpi")
    @Test fun tabletNarrowWriter() = shot("tablet-narrow-writer") { app ->
        SheetHost(true, {}, writing = true) { WriteSheet(app, Draft("wander", app.shelf.chaptersOf("wander").first().id)) }
    }
    @Test fun title() = shot("2-title") { BookScreen(it, "elder", null) }
    @Test fun page() = shot("3-page") { a -> BookScreen(a, "elder", a.shelf.pagesOf("elder").first { p -> p.music != null && p.place != null }.id) }
    @Config(qualifiers = "w393dp-h1500dp-xxhdpi") @Test fun pageTall() = shot("3b-page-tall") { a -> BookScreen(a, "elder", a.shelf.pagesOf("elder").first { p -> p.music != null && p.place != null }.id) }
    @Config(qualifiers = "w393dp-h1500dp-xxhdpi") @Test fun pageTall2() = shot("3c-page-tall") { a -> BookScreen(a, "elder", a.shelf.pagesOf("elder").first { p -> p.peopleList.size > 1 }.id) }
    @Test fun page2() = shot("4-page-wander") { a -> BookScreen(a, "wander", a.shelf.pagesOf("wander").first().id) }
    @Test fun ledgerPage() = shot("5-ledger-page") { a -> BookScreen(a, "ledger", a.shelf.pagesOf("ledger").first().id) }
    @Test fun write2() = shot("6b-write-full") { a -> SheetHost(true, {}) { WriteSheet(a, Draft("elder", a.shelf.chaptersOf("elder").first().id, app.folio.domain.L("Первый снег", "First snow"), app.folio.domain.L("Проснулись, а за окном всё белое. Пили какао у окна и молчали.", "We woke up and everything outside was white. We drank cocoa by the window and said nothing."), sticker = 57)) } }
    @Test fun write3() = shot("6c-write-thread") { a -> SheetHost(true, {}) { WriteSheet(a, Draft("elder", a.shelf.chaptersOf("elder").first().id, "Снова дождь", "Опять как тогда, см. [[ча", links = listOf(a.shelf.pages.first { it.title.startsWith("Тбилиси") }.id))) } }
    @Test fun writeKeepsakes() = shot("6d-write-keepsakes") { a -> SheetHost(true, {}) { WriteSheet(a, Draft("wander", a.shelf.chaptersOf("wander").first().id, "Театр", "Вечером были на премьере.",
        photo = "res:1", caption = "Мы у входа", files = listOf("/x/abcd1234-Билет в театр.pdf"))) } }
    @Test fun pageKeepsakes() = shot("3d-page-keepsakes") { a ->
        val p = a.shelf.pagesOf("elder").first { it.photo != null && a.shelf.linksOf(it.id).isNotEmpty() }.copy(caption = "Мы у входа", files = "/x/abcd1234-Билет в театр.pdf\n/x/0000ffff-Посадочный.pdf")
        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
            androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(app.folio.ui.Art.paper.getValue("elder")), null, androidx.compose.ui.Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            app.folio.ui.NoteLeaf(a, app.folio.ui.Leaf.Note(p, null, false), app.folio.ui.BookLook.of(app.folio.domain.Kind.ELDER), 3, open = {})
        }
    }
    @Test fun write() = shot("6-write") { a -> SheetHost(true, {}) { WriteSheet(a, Draft("elder", a.shelf.chaptersOf("elder").first().id)) } }
    @Test fun ledger() = shot("7-ledger") { LedgerScreen(it) }
    @Test fun spells() = shot("8-spells") { SpellsScreen(it) }
    @Test fun plates() = shot("9-plates") { PlatesScreen(it) }
    @Test fun bind() = shot("10-bind") { a -> SheetHost(true, {}) { BindSheet(a, "wander") } }
    @Test fun profile() = shot("11-profile") { a -> SheetHost(true, {}) { ProfileSheet(a, "elder") } }
    @Test fun card() = shot("13-card") { a -> SheetHost(true, {}) { app.folio.ui.CardSheet(a, "wander", a.shelf.pagesOf("wander").first { p -> p.photo != null }.id) } }
    @Test fun draw() = shot("14-draw") { a -> app.folio.ui.DrawPad(java.io.File("build"), {}) {} }
    @Test fun cards() {
        val (_, sp) = data(); val c = ApplicationProvider.getApplicationContext<android.content.Context>()
        val s = sp.first; val pg = s.pagesOf("wander").first { it.photo != null }; val q = s.pagesOf("elder").first { it.text.contains("==") }
        listOf(Triple("q", q, app.folio.ui.Card.Tpl.QUOTE), Triple("p", pg, app.folio.ui.Card.Tpl.PAGE), Triple("b", pg, app.folio.ui.Card.Tpl.BOOK)).forEach { (n, p, t) ->
            listOf(false, true).forEach { st -> File(out, "card-$n-${if (st) "story" else "post"}.png").outputStream().use { app.folio.ui.Card.render(c, s, p.book, p, t, st).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
        }
    }
    @Test fun style() = shot("16-style") { a -> SheetHost(true, {}) { app.folio.ui.StyleSheet(a, "elder") } }
    @Test fun styleLedger() = shot("24-style-ledger") { a -> SheetHost(true, {}) { app.folio.ui.StyleSheet(a, "ledger") } }
    @Test fun moods() = shot("25-moods") { a -> androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(app.folio.ui.Art.paper.getValue("elder")), null, androidx.compose.ui.Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        app.folio.domain.Mood.use(listOf(app.folio.domain.MoodSpec("own_1", "вдохновение", 0xFF2F6A7A), app.folio.domain.MoodSpec("worry", "", 0xFF6B4A6E, hidden = true)))
        app.folio.ui.MoodEditor(a) {}
    } }
    @Test fun ledgerClean() = shot("26-ledger-clean") { a ->
        app.folio.ui.Margins.clean = setOf("ledger")
        app.folio.ui.BookScreen(a, "ledger", null)
    }
    @Test fun seal() = shot("17-seal") { a -> SheetHost(true, {}) { app.folio.ui.SealSheet(a, a.shelf.pagesOf("elder").first().id) } }
    @Test fun lock() = shot("18-lock") { a -> app.folio.ui.LockScreen(a.profile.copy(pin = "x")) {} }
    @Test fun settings2() = shot("19-settings") { a -> SheetHost(true, {}) { app.folio.ui.SettingsSheet(a) } }
    @Test fun inks() = shot("20-ink") { a -> SheetHost(true, {}) { app.folio.ui.InkSheet(a) } }
    @Test fun sealed() = shot("21-sealed") { a -> androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) { app.folio.ui.SealedLeaf(a.shelf.pagesOf("elder").first().copy(sealed = app.folio.data.today() + 40), app.folio.ui.BookLook.of(app.folio.domain.Kind.ELDER)) } }
    @Test fun arrange() = shot("22-arrange") { a ->
        val p = a.shelf.pagesOf("elder").first { it.photo != null }.copy(sticker = 57, layout = "{\"photo\":[150,40,0.7,12],\"sticker\":[10,260,1.3,-15]}")
        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
            androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(app.folio.ui.Art.paper.getValue("elder")), null, androidx.compose.ui.Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            app.folio.ui.NoteLeaf(a, app.folio.ui.Leaf.Note(p, null, false), app.folio.ui.BookLook.of(app.folio.domain.Kind.ELDER), 3) {}
        }
    }
    @Test fun track() = shot("23-track") { a ->
        val p = a.shelf.pagesOf("elder").first { it.music != null }.copy(track = "/x/song.mp3", photo = null)
        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
            androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(app.folio.ui.Art.paper.getValue("elder")), null, androidx.compose.ui.Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            app.folio.ui.NoteLeaf(a, app.folio.ui.Leaf.Note(p, null, false), app.folio.ui.BookLook.of(app.folio.domain.Kind.ELDER), 3)
        }
    }
    @Test fun fields() = shot("15-fields") { a -> SheetHost(true, {}) { app.folio.ui.FieldsSheet(a, "elder") } }
    @Test fun feed() = shot("12-feed") { a -> FeedScene(a, Fed(a.shelf.pagesOf("dream").first().id, 6, listOf(app.folio.domain.L("вклейка", "a keepsake"), app.folio.domain.L("любимое – настроение", "favourite: a mood")), false, app.folio.domain.Levels.title(1), listOf(app.folio.domain.L("снег", "snow")), 0)) {} }
    private fun long(a: App) = a.shelf.pages.first { it.shots.size == 3 }
    @Composable private fun Sheeted(a: App, p: app.folio.data.PageRow, part: Int, tall: Boolean = false) {
        val cuts = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<List<app.folio.domain.Part>?>(null) }
        Box(Modifier.fillMaxSize()) {
            androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(app.folio.ui.Art.paper.getValue("wander")), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.FillBounds)
            app.folio.ui.NoteLeaf(a, app.folio.ui.Leaf.Note(p, a.shelf.chaptersOf(p.book)[1], true), app.folio.ui.BookLook.of(app.folio.domain.Kind.WANDER), 5, {}, part = part, cuts = cuts.value, onCuts = { cuts.value = it })
        }
    }
    @Test fun long1() = shot("30-long-1") { a -> Sheeted(a, long(a), 0) }
    @Test fun long2() = shot("30-long-2") { a -> Sheeted(a, long(a), 1) }
    @Test fun long3() = shot("30-long-3") { a -> Sheeted(a, long(a), 2) }
    @Test fun longBook() = shot("31-long-book") { a -> BookScreen(a, "wander", long(a).id) }
    @Test fun toc() = shot("32-toc") { a -> val b = a.shelf.book("wander")!!; androidx.compose.runtime.LaunchedEffect(Unit) { a.lib.saveBook(b.copy(last = 1)) }; Box(Modifier.fillMaxSize().background(C.paper)) { app.folio.ui.TocLeaf(a, "wander", app.folio.ui.leaves(a, "wander"), app.folio.ui.BookLook.of(app.folio.domain.Kind.WANDER)) {} } }
    @Test fun pens() = shot("33-pens") { a -> val p = long(a); SheetHost(true, {}, writing = true) { WriteSheet(a, Draft("wander", p.chapter, p.title, "Наверху камни стоят на трёх камушках. ==Тишина там другая – плотная.== <m3>Вода чёрная</m3>, <u>как чай</u>, и <s>холодная</s> <m1>тёплая</m1>.", lat = 1.0, lon = 1.0).withShots(p.shots)) } }
    @Test fun map() = shot("34-map") { a -> app.folio.ui.MapScreen(a, null, null) }
    @Test fun spellsMap() = shot("35-index") { a -> Box(Modifier.fillMaxSize().background(C.paper)) { app.folio.ui.IndexLeaf(a, app.folio.ui.leaves(a, "wander"), app.folio.ui.BookLook.of(app.folio.domain.Kind.WANDER)) {} } }
}
