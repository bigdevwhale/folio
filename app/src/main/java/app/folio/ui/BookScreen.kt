package app.folio.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.folio.data.ChapterRow
import app.folio.data.PageRow
import app.folio.domain.Kind
import app.folio.domain.L
import app.folio.domain.Levels
import app.folio.domain.Part
import app.folio.domain.plural
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

/** A leaf of the book. */
sealed class Leaf {
    data object Title : Leaf()
    data object Toc : Leaf()
    data class Note(val page: PageRow, val chapter: ChapterRow?, val first: Boolean) : Leaf()
    data object Index : Leaf()
}

/** A page of the pager: a leaf, and for a long entry read sideways – which of its pages. */
data class Slot(val leaf: Int, val part: Int, val key: String)

fun leaves(app: App, id: String): List<Leaf> {
    val chapters = app.shelf.chaptersOf(id)
    val pages = app.shelf.pagesOf(id)
    val out = mutableListOf<Leaf>(Leaf.Title, Leaf.Toc)
    chapters.forEach { c -> pages.filter { it.chapter == c.id }.forEachIndexed { i, p -> out += Leaf.Note(p, c, i == 0) } }
    pages.filter { p -> chapters.none { it.id == p.chapter } }.forEach { out += Leaf.Note(it, null, false) }
    out += Leaf.Index
    return out
}

@Composable
fun BookScreen(app: App, id: String, openPage: Long?) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Reader(app, id, openPage, wide = maxWidth >= 840.dp)
    }
}

@Composable
private fun Reader(app: App, id: String, openPage: Long?, wide: Boolean) {
    // the song stops when the book is closed
    androidx.compose.runtime.DisposableEffect(id) { onDispose { Player.stop() } }
    val b = app.shelf.book(id) ?: return
    val kind = Kind.of(b.kind)
    val look = bookLook(app.shelf.book(id), kind)
    val ls = leaves(app, id)
    val start = openPage?.let { p -> ls.indexOfFirst { it is Leaf.Note && it.page.id == p } }?.takeIf { it >= 0 } ?: b.last.coerceIn(0, ls.lastIndex)
    // History and bookmarks always use the printed page number. Only the pager skips the side panel.
    var position by remember(id) { mutableIntStateOf(start) }
    var showIndex by remember(id) { mutableStateOf(start == ls.lastIndex) }
    // long entries lie on several pages, unless the book is set to scroll; the pages are cut once an entry has been laid out
    val sideways = id !in app.profile.scroll
    val cuts = remember(id, wide, sideways) { androidx.compose.runtime.mutableStateMapOf<Long, List<Part>>() }
    val pages = buildList {
        ls.forEachIndexed { i, l -> when {
            wide && (l == Leaf.Toc || l == Leaf.Index) -> {}
            l is Leaf.Note -> repeat(cuts[l.page.id]?.size?.takeIf { sideways && !l.page.isSealed() } ?: 1) { add(Slot(i, it, "${l.page.id}:$it")) }
            else -> add(Slot(i, 0, "leaf$i".takeIf { l != Leaf.Index } ?: "index"))
        } }
    }
    val slots by androidx.compose.runtime.rememberUpdatedState(pages)
    fun slot(i: Int) = slots.indexOfFirst { it.leaf == i }.takeIf { it >= 0 } ?: if (i <= 1) 0 else slots.lastIndex
    val pager = key(wide) { rememberPagerState(initialPage = slot(position)) { pages.size } }
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    // «back» turns to the page read before this one; with none left it leaves the book
    val read = remember { androidx.compose.runtime.mutableStateListOf<Int>() }
    var returning by remember { mutableStateOf(false) }
    LaunchedEffect(wide, pager.settledPage) {
        val now = pages.getOrNull(pager.settledPage)?.leaf ?: return@LaunchedEffect
        if (now != position) {
            if (!returning && pages.any { it.leaf == position }) { read.add(position); if (read.size > 50) read.removeAt(0) }
            position = now
        }
        if (now != b.last) app.run { saveBook(b.copy(last = now)) }
        returning = false
        if (!wide && (now == 1 || now == ls.lastIndex)) showIndex = now == ls.lastIndex
    }
    val turn = androidx.compose.animation.core.tween<Float>(650, easing = androidx.compose.animation.core.FastOutSlowInEasing)
    val jump: (Int) -> Unit = { i ->
        if (wide && (i == 1 || i == ls.lastIndex)) showIndex = i == ls.lastIndex
        else scope.launch {
            pager.animateScrollToPage(slot(i), animationSpec = turn)
            // entries leafed through on the way may have grown pages of their own, and the target moved on
            if (pager.currentPage != slot(i)) pager.scrollToPage(slot(i))
        }
    }
    fun leaf(by: Int) { (pager.currentPage + by).takeIf { it in slots.indices }?.let { scope.launch { pager.animateScrollToPage(it, animationSpec = turn) } } }
    val previous = read.indexOfLast { r -> r != position && pages.any { it.leaf == r } }
    androidx.activity.compose.BackHandler(previous >= 0 && !app.covered) {
        val to = read[previous]
        read.removeRange(previous, read.size)
        returning = true
        jump(to)
    }
    val here = pages.getOrNull(pager.currentPage) ?: pages.last()
    val current = here.leaf
    val curNote = ls[current] as? Leaf.Note

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF3B2618), Color(0xFF24170F)))), contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = if (wide) 1160.dp else 700.dp).fillMaxSize()) {
            BookBar(app, b.id, kind, onToc = { jump(1) }, onIndex = { jump(ls.lastIndex) }, onMenu = { menu = true })
            Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp)) {
                if (wide) {
                    Box(Modifier.fillMaxWidth(.40f).padding(end = 4.dp).shadow(8.dp, RoundedCornerShape(4.dp))) {
                        LeafPaper(app, id, kind, look, ls, if (showIndex) ls.lastIndex else 1, jump, current)
                    }
                }
                Pages(app, id, pager, ls, pages, kind, look, cuts.takeIf { sideways }, jump)
            }
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundBtn("‹") { leaf(-1) }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    val tag = when (ls[current]) { Leaf.Title -> L("титул", "title"); Leaf.Toc -> L("оглавление", "contents"); Leaf.Index -> L("указатель", "index"); else -> pages.count { it.leaf == current }.let { of -> if (of > 1) "${current + 1} · ${L("${here.part + 1} из $of", "${here.part + 1} of $of")}" else "— ${current + 1} —" } }
                    BasicText(tag, Modifier.background(Brush.verticalGradient(listOf(Color(0xFFD9B86C), Color(0xFFA07A32))), RoundedCornerShape(4.dp)).padding(horizontal = 18.dp, vertical = 4.dp),
                        style = TextStyle(fontFamily = Plate, fontSize = 14.sp, color = Color(0xFF3A2A20), letterSpacing = 1.sp))
                }
                RoundBtn("›") { leaf(1) }
                Image(painterResource(Art.tool[0]), L("Новая страница", "New page"), Modifier.padding(start = 10.dp).size(46.dp).clickable {
                    app.write(book = id, chapter = curNote?.page?.chapter ?: app.shelf.chaptersOf(id).lastOrNull()?.id)
                })
            }
        }
        if (menu) BookMenu(app, id, curNote?.page) { menu = false }
    }
}

@Composable
private fun RoundBtn(t: String, onClick: () -> Unit) {
    Box(Modifier.size(42.dp).shadow(4.dp, CircleShape).background(Brush.radialGradient(listOf(Color(0xFF3F6B52), Color(0xFF1F3A2B))), CircleShape)
        .border(2.dp, Color(0xFFC99A2E), CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        BasicText(t, style = TextStyle(fontFamily = Serif, fontSize = 24.sp, color = C.goldText))
    }
}

@Composable
private fun BookBar(app: App, id: String, kind: Kind, onToc: () -> Unit, onIndex: () -> Unit, onMenu: () -> Unit) {
    val b = app.shelf.book(id)!!
    val n = app.shelf.pagesOf(id).size
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.clickable { app.go(Screen.Shelf) }.padding(end = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText("☚", style = TextStyle(fontSize = 22.sp, color = C.goldText))
            BasicText(L("на полку", "to shelf"), style = TextStyle(fontFamily = Hand, fontSize = 12.sp, color = C.cream))
        }
        Row(Modifier.weight(1f).clickable { app.sheet(Sheet.Profile(id)) }, verticalAlignment = Alignment.CenterVertically) {
            BookArt(kind, 0, b.cover, Modifier.height(48.dp).width(40.dp))
            Column(Modifier.padding(start = 6.dp)) {
                BasicText(app.shelf.name(id), style = TextStyle(fontFamily = Serif, fontSize = 21.sp, color = C.cream), maxLines = 1)
                BasicText("${Levels.title(Levels.of(n))} · $n ${plural(n, L("страница", "page"), L("страницы", "pages"), L("страниц", "pages"))}",
                    style = TextStyle(fontFamily = Hand, fontSize = 13.sp, color = Color(0xFFD9C8A8)), maxLines = 1)
            }
        }
        BarBtn("☰", L("главы", "contents"), onToc)
        BarBtn(L("А–Я", "A–Z"), L("указатель", "index"), onIndex)
        BarBtn("⋯", L("ещё", "more"), onMenu)
    }
}

@Composable
private fun BarBtn(glyph: String, label: String, onClick: () -> Unit) {
    Column(Modifier.padding(horizontal = 3.dp).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(38.dp).background(Brush.radialGradient(listOf(Color(0xFF3F6B52), Color(0xFF1F3A2B))), CircleShape).border(1.5.dp, Color(0xFFC99A2E), CircleShape),
            contentAlignment = Alignment.Center) { BasicText(glyph, style = TextStyle(fontFamily = Plate, fontSize = 14.sp, color = C.goldText)) }
        BasicText(label, style = TextStyle(fontFamily = Hand, fontSize = 12.sp, color = C.goldText))
    }
}

/** The pages turn around the spine: the leaving page swings away on the left edge like paper. */
@Composable
private fun Pages(app: App, id: String, pager: PagerState, ls: List<Leaf>, pages: List<Slot>, kind: Kind, look: BookLook, cuts: MutableMap<Long, List<Part>>?, jump: (Int) -> Unit) {
    val fling = androidx.compose.foundation.pager.PagerDefaults.flingBehavior(pager, snapAnimationSpec = androidx.compose.animation.core.tween(620, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1, flingBehavior = fling, key = { pages.getOrNull(it)?.key ?: it }) { i ->
        val off = (pager.currentPage - i) + pager.currentPageOffsetFraction
        Box(Modifier.fillMaxSize().zIndex(off.coerceIn(-1f, 1f)).graphicsLayer {
            // every page stays where it lies; the top one curls away. A page turned all the way goes back to its own slot,
            // off screen, so an invisible sheet never sits over the open one and steals its touches.
            translationX = if (off.absoluteValue >= .999f) 0f else size.width * off.coerceIn(-1f, 1f)
        }.then(if (off.absoluteValue < .001f) Modifier.shadow(8.dp, RoundedCornerShape(3.dp)) else Modifier)
            .drawWithContent {
                val o = off.coerceIn(-1f, 1f)
                when {
                    o > .001f -> curl(o) { drawContent() }
                    o < -.001f -> { drawContent(); curlShadow(1f + o) }
                    else -> drawContent()
                }
            }
            .clip(RoundedCornerShape(topStart = 2.dp, bottomStart = 2.dp, topEnd = 6.dp, bottomEnd = 6.dp))) {
            pages.getOrNull(i)?.let { LeafPaper(app, id, kind, look, ls, it.leaf, jump, part = it.part, cuts = cuts) }
        }
    }
}

@Composable
private fun LeafPaper(app: App, id: String, kind: Kind, look: BookLook, ls: List<Leaf>, i: Int, jump: (Int) -> Unit, selected: Int? = null, part: Int = 0, cuts: MutableMap<Long, List<Part>>? = null) {
    Box(Modifier.fillMaxSize()) {
        Image(painterResource(paperOf(app.shelf.book(id), kind)), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        Veil()
        val shade = Color(0x33000000)
        val spine = if (selected == null) Brush.horizontalGradient(0f to shade, .06f to Color.Transparent)
            else Brush.horizontalGradient(.94f to Color.Transparent, 1f to shade)
        Box(Modifier.fillMaxSize().background(spine))
        when (val l = ls[i]) {
            Leaf.Title -> TitleLeaf(app, id, kind, look)
            Leaf.Toc -> TocLeaf(app, id, ls, look, selected, jump)
            // a thread leads to its page: turned to in this book, or the other book opened at it
            is Leaf.Note -> NoteLeaf(app, l, look, i + 1, open = { t ->
                val at = ls.indexOfFirst { it is Leaf.Note && it.page.id == t.id }
                if (at >= 0) jump(at) else app.go(Screen.Book(t.book, t.id))
            }, part = part, cuts = cuts?.get(l.page.id), onCuts = cuts?.let { all -> { c -> if (all[l.page.id] != c) all[l.page.id] = c } })
            Leaf.Index -> IndexLeaf(app, ls, look, jump)
        }
    }
}

/* ---- the page curl: the sheet rolls over a cylinder whose axis runs down the page ---- */

private fun DrawScope.curlR() = size.width * .11f
/** Where the roll's axis lies when the page is [o] turned: from the right edge to just past the spine. */
private fun DrawScope.foldX(o: Float) = size.width - o * (size.width + curlR())

private val BACK = Color(0xFFEDE1C4)

/** Draws the turning page: flat up to the fold, a rolled tube, and the page's back lying over it. */
private fun ContentDrawScope.curl(o: Float, content: () -> Unit) {
    val w = size.width; val h = size.height; val r = curlR(); val f = foldX(o)
    val half = (Math.PI * r).toFloat()
    // 1. the flat part, still lying on the book
    if (f > 0f) clipRect(0f, 0f, f.coerceAtMost(w), h) { content() }
    // 2. the back of the page, laid over: mirrored about the roll, the print showing through
    val flapL = (2 * f + half - w).coerceAtLeast(0f)
    if (f > flapL) {
        // its shadow on the page beneath it
        drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .28f)), startX = flapL - 26.dp.toPx(), endX = flapL),
            topLeft = Offset((flapL - 26.dp.toPx()).coerceAtLeast(0f), 0f), size = Size(26.dp.toPx(), h))
        clipRect(flapL, 0f, f, h) {
            drawRect(BACK)
            drawRect(Brush.horizontalGradient(0f to Color.Black.copy(alpha = .10f), .7f to Color.Transparent, 1f to Color.White.copy(alpha = .25f), startX = flapL, endX = f))
        }
    }
    // 3. the roll itself: light on its crown, dark where it turns under
    val tube = (f + r).coerceAtMost(w + r)
    if (tube > 0f && f < w) {
        val a = f.coerceAtLeast(0f)
        drawRect(BACK, Offset(a, 0f), Size((tube - a).coerceAtLeast(0f), h))
        drawRect(Brush.horizontalGradient(0f to Color.Black.copy(alpha = .05f), .35f to Color.White.copy(alpha = .45f), .75f to Color.Black.copy(alpha = .10f), 1f to Color.Black.copy(alpha = .38f), startX = f, endX = tube),
            Offset(a, 0f), Size((tube - a).coerceAtLeast(0f), h))
    }
}

/** On the page underneath: dusk under the lifted sheet and a soft shadow beside the roll. */
private fun DrawScope.curlShadow(t: Float) {
    val w = size.width; val h = size.height
    val edge = foldX(t) + curlR()
    if (edge >= w) { drawRect(Color.Black.copy(alpha = .3f)); return }
    drawRect(Color.Black.copy(alpha = .22f * (1f - t)))
    val sw = 46.dp.toPx()
    drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = .42f), Color.Transparent), startX = edge, endX = edge + sw), Offset(edge.coerceAtLeast(0f), 0f), Size(sw, h))
}
