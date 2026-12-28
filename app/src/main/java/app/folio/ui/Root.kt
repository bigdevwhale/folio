package app.folio.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.folio.BuildConfig
import app.folio.data.Draft
import app.folio.data.Fed
import app.folio.data.Library
import app.folio.data.PageRow
import app.folio.data.Profile
import app.folio.data.Shelf
import app.folio.domain.L
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

sealed class Screen {
    data object Shelf : Screen()
    data class Book(val id: String, val page: Long? = null) : Screen()
    data object Ledger : Screen()
    data object Spells : Screen()
    data object Plates : Screen()
    /** The map of every point put on pages: of one book or of all of them; opened at a page if given. */
    data class Map(val book: String? = null, val page: Long? = null) : Screen()
}

/** One open sheet at a time. */
sealed class Sheet {
    data class Write(val draft: Draft, val restored: Boolean = false) : Sheet()
    data class Bind(val kind: String? = null) : Sheet()
    data class Profile(val book: String) : Sheet()
    data object Settings : Sheet()
    data object Ink : Sheet()
    data class Fields(val book: String) : Sheet()
    data class Style(val book: String) : Sheet()
    data class Seal(val page: Long) : Sheet()
    data class Card(val book: String, val page: Long? = null) : Sheet()
}

/** Everything a screen may need: the shelf, the profile and ways to change them. */
class App(val lib: Library, val shelf: Shelf, val profile: Profile, private val scope: kotlinx.coroutines.CoroutineScope,
          val go: (Screen) -> Unit, val sheet: (Sheet?) -> Unit, val toast: (String, Int?) -> Unit, val fed: (Fed) -> Unit, val fedNow: String?,
          /** a sheet or the feeding scene is over the screen: «back» belongs to it */
          val covered: Boolean = false) {
    fun run(block: suspend Library.() -> Unit) { scope.launch { lib.block() } }
    fun write(book: String? = null, chapter: Long? = null, edit: PageRow? = null, text: String = "", useChapterForDraft: Boolean = false) {
        // an unfinished page comes back first, wherever the pen was picked up
        if (edit == null && text.isEmpty()) lib.draft()?.takeIf { shelf.book(it.book) != null && (book == null || it.book == book) }?.let { draft ->
            val chapters = shelf.chaptersOf(draft.book)
            val requested = if (useChapterForDraft) chapter else draft.chapter
            val target = chapters.find { it.id == requested } ?: chapters.firstOrNull() ?: return@let
            sheet(Sheet.Write(draft.copy(chapter = target.id), restored = true))
            return
        }
        // otherwise the book written in last time, or the pocket notebook
        val b = edit?.book ?: book ?: profile.lastBook?.takeIf { shelf.book(it) != null } ?: shelf.books.firstOrNull { it.kind == "pocket" }?.id ?: shelf.books.first().id
        val ch = edit?.chapter ?: chapter ?: profile.lastChapter.takeIf { c -> b == profile.lastBook && shelf.chaptersOf(b).any { it.id == c } } ?: shelf.chaptersOf(b).firstOrNull()?.id ?: 0
        sheet(Sheet.Write(edit?.let {
            Draft(it.book, it.chapter, it.title, it.text, app.folio.domain.Mood.of(it.mood), it.music.orEmpty(), it.place.orEmpty(), it.peopleList, it.tagList,
                it.photo, it.gif, it.audio, it.voiceSec, it.drawing, it.sticker, it.linkUrl, it.linkTitle, edit = it.id, extra = it.extra.orEmpty(), layout = it.layout.orEmpty(), track = it.track,
                caption = it.caption.orEmpty(), files = it.fileList, more = app.folio.data.Shot.parse(it.more), lat = it.lat, lon = it.lon)
        } ?: Draft(b, ch, text = text)))
    }
}

@Composable
fun Root(lib: Library, open: String?, shared: MutableStateFlow<String?>, reopen: MutableStateFlow<String?> = MutableStateFlow(null)) {
    val shelf by lib.shelf.collectAsState(initial = null)
    val profile by lib.profile.collectAsState(initial = null)
    var screen by remember { mutableStateOf<Screen>(Screen.Shelf) }
    // where «back» leads: the screens visited before this one (the shelf clears it)
    val trail = remember { androidx.compose.runtime.mutableStateListOf<Screen>() }
    fun goTo(to: Screen) {
        if (to == screen) return
        if (to == Screen.Shelf) trail.clear() else { trail.remove(to); trail.add(screen); if (trail.size > 20) trail.removeAt(0) }
        screen = to
    }
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    var fed by remember { mutableStateOf<Fed?>(null) }
    var fedNow by remember { mutableStateOf<String?>(null) }
    var toast by remember { mutableStateOf<Pair<String, Int?>?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { lib.seedIfEmpty(BuildConfig.DEMO) }
    val s = shelf ?: return
    val p = profile ?: return
    app.folio.domain.Mood.use(p.moods)
    if (Margins.clean != p.clean) Margins.clean = p.clean
    if (s.books.isEmpty()) return

    val app = App(lib, s, p, scope, { goTo(it) }, { sheet = it }, { t, i -> toast = t to i }, { f ->
        // the short way: no scene, only a note at the top
        if (p.quick) toast = L("${s.name(s.page(f.page)?.book ?: "")} съел страницу · +${f.drops} капель", "Eaten · +${f.drops} drops") + (f.levelUp?.let { L(" · теперь это $it!", " · now a $it!") } ?: "") to Art.tool[7]
        else fed = f
        fedNow = s.page(f.page)?.book ?: fedNow
    }, fedNow, covered = sheet != null || fed != null)
    // the lock: on start and after two minutes away
    var unlocked by remember { mutableStateOf(false) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycle) {
        var away = 0L
        val o = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_STOP) away = System.currentTimeMillis()
            if (e == androidx.lifecycle.Lifecycle.Event.ON_START && away > 0 && System.currentTimeMillis() - away > 120_000) unlocked = false
        }
        lifecycle.lifecycle.addObserver(o); onDispose { lifecycle.lifecycle.removeObserver(o) }
    }
    if (p.pin != null && !unlocked) { LockScreen(p) { unlocked = true }; return }
    val again by reopen.collectAsState()
    LaunchedEffect(again) { if (again == "write") { app.write(); reopen.value = null } }
    val incoming by shared.collectAsState()
    LaunchedEffect(incoming) { incoming?.let { app.write(text = it); shared.value = null } }
    LaunchedEffect(Unit) {
        when {
            open == null -> {}
            open.startsWith("book:") -> goTo(Screen.Book(open.removePrefix("book:")))
            open == "ledger" -> goTo(Screen.Ledger)
            open == "spells" -> goTo(Screen.Spells)
            open == "plates" -> goTo(Screen.Plates)
            open == "map" -> goTo(Screen.Map())
            open == "write" -> app.write()
            open == "bind" -> sheet = Sheet.Bind()
            open == "settings" -> sheet = Sheet.Settings
        }
    }
    LaunchedEffect(toast) { if (toast != null) { delay(2800); toast = null } }
    LaunchedEffect(fedNow) { if (fedNow != null) { delay(6000); fedNow = null } }

    BackHandler(sheet != null || fed != null || screen != Screen.Shelf) {
        when { fed != null -> fed = null; sheet != null -> sheet = null; else -> screen = trail.removeLastOrNull() ?: Screen.Shelf }
    }

    Box(Modifier.fillMaxSize().background(C.wood).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        AnimatedContent(screen, transitionSpec = {
            (fadeIn(tween(280)) + scaleIn(tween(320), initialScale = .96f)) togetherWith (fadeOut(tween(200)) + scaleOut(tween(260), targetScale = 1.03f))
        }, label = "screen") { sc ->
            when (sc) {
                Screen.Shelf -> ShelfScreen(app)
                is Screen.Book -> BookScreen(app, sc.id, sc.page)
                Screen.Ledger -> LedgerScreen(app)
                Screen.Spells -> SpellsScreen(app)
                Screen.Plates -> PlatesScreen(app)
                is Screen.Map -> MapScreen(app, sc.book, sc.page)
            }
        }
        if (screen !is Screen.Book && screen !is Screen.Map) Dock(screen, app, Modifier.align(Alignment.BottomCenter))
        if (sheet == null && fed == null) {
            val key = when (screen) { Screen.Shelf -> "shelf"; is Screen.Book -> "book"; Screen.Ledger -> "ledger"; Screen.Spells -> "spells"; Screen.Plates -> "plates"; is Screen.Map -> "map" }
            FirstHint(app, key, Modifier.align(Alignment.BottomCenter).widthIn(max = 560.dp).navigationBarsPadding().padding(bottom = if (screen is Screen.Book) 78.dp else 96.dp))
        }

        SheetHost(sheet != null, { sheet = null }, writing = sheet is Sheet.Write) {
            when (val sh = sheet) {
                is Sheet.Write -> WriteSheet(app, sh.draft, restored = sh.restored)
                is Sheet.Style -> StyleSheet(app, sh.book)
                is Sheet.Seal -> SealSheet(app, sh.page)
                is Sheet.Bind -> BindSheet(app, sh.kind)
                is Sheet.Profile -> ProfileSheet(app, sh.book)
                Sheet.Settings -> SettingsSheet(app)
                Sheet.Ink -> InkSheet(app)
                is Sheet.Fields -> FieldsSheet(app, sh.book)
                is Sheet.Card -> CardSheet(app, sh.book, sh.page)
                null -> {}
            }
        }
        if (sheet is Sheet.Write) FirstHint(app, "write", Modifier.align(Alignment.TopCenter).widthIn(max = 560.dp).statusBarsPadding().padding(top = 4.dp))
        fed?.let { f -> FeedScene(app, f) { fed = null } }

        AnimatedVisibility(toast != null, Modifier.align(Alignment.TopCenter).widthIn(max = 560.dp).statusBarsPadding().padding(12.dp),
            enter = slideInVertically { -it } + fadeIn(), exit = slideOutVertically { -it } + fadeOut()) {
            val t = toast
            Row(Modifier.shadow(8.dp, RoundedCornerShape(4.dp)).background(C.paper, RoundedCornerShape(4.dp)).padding(horizontal = 14.dp, vertical = 10.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically) {
                t?.second?.let { Image(painterResource(it), null, Modifier.size(34.dp).padding(end = 8.dp)) }
                BasicText(t?.first.orEmpty(), style = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = C.ink, lineHeight = 19.sp))
            }
        }
    }
}
