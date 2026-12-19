package app.folio.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.drawText
import app.folio.domain.plural
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.folio.data.BookRow
import app.folio.data.Library
import app.folio.data.isNight
import app.folio.data.today
import app.folio.domain.Kind
import app.folio.domain.L
import app.folio.domain.ROMAN
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Which bay of the bookcase is in view; kept across screens so a closed book returns to its shelf. */
object CaseState { var bay = 0 }

private const val PER_BAY = 6

@Composable
fun ShelfScreen(app: App) {
    val books = app.shelf.books
    val withSlot = books.size < Library.MAX_BOOKS
    val bays = maxOf(1, (books.size + (if (withSlot) 1 else 0) + PER_BAY - 1) / PER_BAY)
    val pager = rememberPagerState(initialPage = CaseState.bay.coerceIn(0, bays - 1)) { bays }
    LaunchedEffect(pager.currentPage) { CaseState.bay = pager.currentPage }
    val night = isNight()
    var speech by remember { mutableStateOf<Pair<String, String>?>(null) }

    // books talk now and then
    LaunchedEffect(app.profile.chat, pager.currentPage) {
        if (app.profile.chat == "off") return@LaunchedEffect
        while (true) {
            delay(if (app.profile.chat == "often") 9000 else 22000)
            val here = books.drop(pager.currentPage * PER_BAY).take(PER_BAY).filter { app.shelf.mien(it, app.fedNow, app.profile.memDone).frame != 3 }
            val b = here.randomOrNull() ?: continue
            speech = b.id to Kind.of(b.kind).chatter.random()
            delay(4200); speech = null
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF1B140F))) {
        val w = maxWidth; val h = maxHeight
        val density = LocalDensity.current
        val bottom = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
        val top = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
        val sceneHeight = maxOf(h, 480.dp + top + bottom)
        HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1) { bay ->
            Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Bay(app, books.drop(bay * PER_BAY).take(PER_BAY), slot = withSlot && bay == books.size / PER_BAY,
                    w = w, h = sceneHeight, first = bay == 0, speech = speech, top = top, bottom = bottom)
            }
        }
        if (night) Box(Modifier.fillMaxSize().background(C.night))
        Header(app, night, Modifier.align(Alignment.TopCenter).widthIn(max = 1100.dp))
        if (bays > 1) BayDots(pager.currentPage, bays, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 84.dp)) { i -> }
        val scope = rememberCoroutineScope()
        if (pager.currentPage > 0) Arrow("‹", Modifier.align(Alignment.CenterStart)) { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }
        if (pager.currentPage < bays - 1) Arrow("›", Modifier.align(Alignment.CenterEnd)) { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }
    }
}

@Composable
private fun Arrow(t: String, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.padding(bottom = 60.dp).size(26.dp, 70.dp).background(Color(0x80140E0A), RoundedCornerShape(if (t == "‹") 0.dp else 14.dp, if (t == "‹") 14.dp else 0.dp, if (t == "‹") 14.dp else 0.dp, if (t == "‹") 0.dp else 14.dp))
        .clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        BasicText(t, style = TextStyle(fontFamily = Serif, fontSize = 28.sp, color = C.goldText))
    }
}

@Composable
private fun BayDots(cur: Int, n: Int, modifier: Modifier, onPick: (Int) -> Unit) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        BasicText(L("ПОЛКА ", "SHELF ") + ROMAN[cur.coerceAtMost(ROMAN.lastIndex)], style = TextStyle(fontFamily = Plate, fontSize = 12.sp, letterSpacing = 2.sp, color = C.goldText))
        repeat(n) { i -> Box(Modifier.size(if (i == cur) 9.dp else 7.dp).background(if (i == cur) Color(0xFFFFD98A) else Color(0x52E6C983), CircleShape)) }
    }
}

/** Widen the plain middle of the painting, keeping the lamp, window and inkwell in proportion. */
@Composable
private fun ShelfPainting(height: Dp, offset: Dp) {
    val image = ImageBitmap.imageResource(Art.shelf)
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val h = height.roundToPx()
        val edge = (image.width * .36f).toInt()
        val side = edge * h / image.height
        fun strip(x: Int, width: Int, left: Int, span: Int) {
            drawImage(image, IntOffset(x, 0), IntSize(width, image.height),
                IntOffset(left, offset.roundToPx()), IntSize(span, h))
        }
        val width = size.width.toInt()
        val originalWidth = image.width * h / image.height
        if (width <= originalWidth) {
            strip(0, image.width, (width - originalWidth) / 2, originalWidth)
        } else {
            strip(0, edge, 0, side)
            strip(edge, image.width - edge * 2, side, width - side * 2)
            strip(image.width - edge, edge, width - side, side)
        }
    }
}

/** Both boards and the thread endpoints share the coordinates of the painted shelves. */
@Composable
private fun Bay(app: App, books: List<BookRow>, slot: Boolean, w: Dp, h: Dp, first: Boolean, speech: Pair<String, String>?, top: Dp, bottom: Dp) {
    val available = h - bottom - top
    val board2 = minOf(h * .795f, h - bottom - 114.dp)
    val board1 = board2 - minOf(h * .303f, available * .32f)
    val imageH = (board2 - board1) / .303f
    val offset = board1 - imageH * .535f
    val width = minOf(w, 1080.dp)
    val scale = minOf((board2 - board1 - 52.dp) / 172.dp, (width / 390.dp).coerceIn(1f, 1.65f))
    Box(Modifier.fillMaxWidth().height(h), contentAlignment = Alignment.TopCenter) {
        ShelfPainting(imageH, offset)
        Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color.Transparent, Color(0x8C0A080E)),
            radius = with(LocalDensity.current) { maxOf(w, h).toPx() * .64f })))
        if (!first) Box(Modifier.align(Alignment.TopStart).fillMaxHeight().width(14.dp).background(Brush.horizontalGradient(listOf(Color(0xE6160E09), Color.Transparent))))
        Box(Modifier.width(width).fillMaxHeight()) {
            if (app.profile.threads) Threads(app, books, board1, board2, width, scale)
            Row1(app, books.take(3), board1, width, slot && books.size < 3, speech, scale)
            Row1(app, books.drop(3), board2, width, slot && books.size >= 3, speech, scale)
        }
    }
}

@Composable
private fun Row1(app: App, row: List<BookRow>, board: Dp, w: Dp, slot: Boolean, speech: Pair<String, String>?, scale: Float) {
    val cells = 3
    val cw = w / cells
    Box(Modifier.fillMaxWidth()) {
        row.forEachIndexed { i, b ->
            val height = 190.dp * scale
            Box(Modifier.offset(x = cw * i, y = board - height).width(cw).height(height + 50.dp)) {
                LivingBook(app, b, i, speech?.takeIf { it.first == b.id }?.second, scale)
            }
        }
        if (slot) {
            val width = minOf(cw - 20.dp, 120.dp * scale.coerceAtLeast(.9f))
            Box(Modifier.offset(x = cw * row.size + (cw - width) / 2, y = board - 120.dp * scale - 20.dp).width(width).height(120.dp * scale)
                .border(1.5.dp, Color(0x99E6C983), RoundedCornerShape(6.dp)).clickable { app.sheet(Sheet.Bind()) }, contentAlignment = Alignment.Center) {
                BasicText(L("+\nпереплести\nновую книгу", "+\nbind a\nnew book"), style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.goldText, textAlign = TextAlign.Center, lineHeight = 17.sp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LivingBook(app: App, b: BookRow, i: Int, says: String?, scale: Float) {
    val kind = Kind.of(b.kind)
    val mien = app.shelf.mien(b, app.fedNow, app.profile.memDone)
    val lvl = app.shelf.level(b.id)
    val calm = app.profile.anim != "full"
    val off = app.profile.anim == "off"
    val inf = rememberInfiniteTransition(label = "breathe")
    val t by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(if (mien.frame == 3) 6000 else 4200, easing = LinearEasing), RepeatMode.Restart), label = "t")
    val phase = (b.id.hashCode() % 100) / 100f
    val breathe = if (off) 0f else sin(((t + phase) * 2 * PI)).toFloat()
    val bookH = (124 + lvl * 6 + (if (kind == Kind.POCKET) -22 else 0) + (if (kind == Kind.ELDER) 14 else 0)).dp
    var hop by remember { mutableStateOf(0f) }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            BookArt(kind, mien.frame, b.cover, Modifier.height(bookH * scale).graphicsLayer {
                transformOrigin = TransformOrigin(.5f, 1f)
                scaleY = 1f + breathe * (if (calm) .008f else .018f)
                scaleX = 1f - breathe * .006f
                translationY = -hop
            }.combinedClickable(onClick = { app.go(Screen.Book(b.id)) }, onLongClick = { app.sheet(Sheet.Profile(b.id)) }))
            if (mien.frame == 3) BasicText("z", Modifier.align(Alignment.TopEnd).padding(end = 18.dp, top = 30.dp).alpha(.6f + .4f * breathe),
                style = TextStyle(fontFamily = Hand, fontSize = 18.sp, color = C.goldText))
            if (says != null) Box(Modifier.align(Alignment.TopCenter).offset(y = (-6).dp).width(150.dp)
                .shadow(4.dp, RoundedCornerShape(10.dp)).background(C.paper, RoundedCornerShape(10.dp)).padding(horizontal = 9.dp, vertical = 6.dp)) {
                BasicText(says, style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = C.ink, lineHeight = 15.sp, textAlign = TextAlign.Center))
            }
        }
        Spacer(Modifier.height(8.dp))
        // the name tag hangs on the shelf's edge
        Column(Modifier.rotate(if (i % 2 == 0) -1.5f else 1.2f).shadow(2.dp, RoundedCornerShape(2.dp)).background(Color(0xFFF1E4C6), RoundedCornerShape(2.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText(app.shelf.name(b.id), style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.inkFix, lineHeight = 15.sp), maxLines = 1)
            BasicText(mien.word, style = TextStyle(fontFamily = Hand, fontSize = 11.sp, color = C.ink2Fix, lineHeight = 11.sp))
        }
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun Header(app: App, night: Boolean, modifier: Modifier) {
    val d = LocalDate.now()
    val hour = LocalTime.now().hour
    val greet = when { night -> L("Книги спят", "The books are asleep"); hour < 12 -> L("Доброе утро", "Good morning"); hour < 18 -> L("Добрый день", "Good afternoon"); else -> L("Добрый вечер", "Good evening") }
    val date = d.format(DateTimeFormatter.ofPattern(L("d MMMM, EEEE", "EEEE, d MMMM"), Locale.forLanguageTag(L("ru", "en"))))
    Row(modifier.fillMaxWidth().statusBarsPadding().padding(start = 18.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            BasicText(date, style = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = C.cream))
            BasicText(greet, style = TextStyle(fontFamily = Serif, fontSize = 27.sp, color = C.cream, lineHeight = 29.sp))
        }
        ShelfObj(Art.tool[8], L("найти", "find")) { app.go(Screen.Ledger) }
        ShelfObj(Art.ui[8], L("меню", "menu")) { app.sheet(Sheet.Settings) }
        Column(Modifier.padding(start = 4.dp).clickable { app.sheet(Sheet.Ink) }, horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.BottomCenter) {
                Image(painterResource(Art.tool[7]), null, Modifier.size(38.dp))
                BasicText("${app.profile.ink}", Modifier.offset(x = 14.dp, y = 2.dp).background(C.leather, RoundedCornerShape(8.dp)).border(1.dp, C.gold, RoundedCornerShape(8.dp)).padding(horizontal = 5.dp),
                    style = TextStyle(fontFamily = Plate, fontSize = 12.sp, color = C.goldText))
            }
            BasicText(L("капли", "drops"), style = TextStyle(fontFamily = Plate, fontSize = 13.sp, color = C.goldText))
        }
    }
}

@Composable
private fun ShelfObj(img: Int, label: String, onClick: () -> Unit) {
    Column(Modifier.padding(horizontal = 4.dp).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painterResource(img), null, Modifier.size(38.dp))
        BasicText(label, style = TextStyle(fontFamily = Plate, fontSize = 13.sp, color = C.goldText))
    }
}

/** The walnut ledge at the bottom with the five rooms of the library. */
@Composable
fun Dock(cur: Screen, app: App, modifier: Modifier) {
    Box(modifier.widthIn(max = 640.dp).fillMaxWidth().navigationBarsPadding().padding(horizontal = 6.dp, vertical = 6.dp).height(78.dp)) {
        Image(painterResource(Art.dock), null, Modifier.fillMaxWidth().height(40.dp).align(Alignment.BottomCenter), contentScale = ContentScale.FillBounds)
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
            DockBtn(Art.ui[0], L("Полка", "Shelf"), cur == Screen.Shelf) { app.go(Screen.Shelf) }
            DockBtn(Art.tool[13], L("Опись", "Ledger"), cur == Screen.Ledger) { app.go(Screen.Ledger) }
            DockBtn(Art.tool[0], L("Записать", "Write"), false, big = true) { app.write() }
            DockBtn(Art.tool[12], L("Чары", "Spells"), cur == Screen.Spells) { app.go(Screen.Spells) }
            DockBtn(Art.tool[14], L("Экслибрисы", "Ex libris"), cur == Screen.Plates) { app.go(Screen.Plates) }
        }
    }
}

@Composable
private fun DockBtn(img: Int, label: String, on: Boolean, big: Boolean = false, onClick: () -> Unit) {
    Column(Modifier.clickable(interactionSource = null, indication = null, onClick = onClick).padding(bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painterResource(img), null, Modifier.size(if (big) 50.dp else 36.dp).graphicsLayer { translationY = if (on) -4f else 0f })
        BasicText(label, style = TextStyle(fontFamily = Plate, fontSize = 13.sp, color = if (on) Color(0xFFFFE2A0) else C.goldText))
        Box(Modifier.width(if (on) 26.dp else 0.dp).height(2.dp).background(C.gold))
    }
}

/** Red threads between books whose pages are linked; a link to a book on another shelf runs off the edge. */
@Composable
private fun Threads(app: App, books: List<BookRow>, board1: Dp, board2: Dp, w: Dp, scale: Float) {
    val all = app.shelf.books
    val pairs = remember(app.shelf.threads, all) {
        val bookOf = app.shelf.pages.associate { it.id to it.book }
        app.shelf.threads.mapNotNull { t -> val a = bookOf[t.a]; val b = bookOf[t.b]; if (a == null || b == null || a == b) null else listOf(a, b).sorted().let { it[0] to it[1] } }
            .groupingBy { it }.eachCount()
    }
    if (pairs.isEmpty()) return
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val inf = rememberInfiniteTransition(label = "thr")
    val sway by inf.animateFloat(-1f, 1f, infiniteRepeatable(tween(3800, easing = LinearEasing), RepeatMode.Reverse), label = "sway")
    val sway2 = if (app.profile.anim == "off") 0f else sway
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val cw = w.toPx() / 3
        fun pos(id: String): Offset? {
            val i = books.indexOfFirst { it.id == id }
            if (i >= 0) return Offset(cw * (i % 3) + cw / 2, (if (i < 3) board1 else board2).toPx() - (20.dp + 58.dp * scale).toPx())
            val j = all.indexOfFirst { it.id == id }; if (j < 0) return null
            val first = all.indexOfFirst { it.id == books.firstOrNull()?.id }
            return Offset(if (j < first) -6.dp.toPx() else size.width + 6.dp.toPx(), board1.toPx() - 150.dp.toPx() + (j % 3) * 30.dp.toPx())
        }
        var ix = 0
        pairs.forEach { (k, n) ->
            val a = pos(k.first) ?: return@forEach; val b = pos(k.second) ?: return@forEach
            if (books.none { it.id == k.first } && books.none { it.id == k.second }) return@forEach
            val mid = Offset((a.x + b.x) / 2 + sway2 * 6.dp.toPx(), maxOf(a.y, b.y) + (46 + 6 * sway2).dp.toPx())
            val path = androidx.compose.ui.graphics.Path().apply { moveTo(a.x, a.y); quadraticTo(mid.x, mid.y, b.x, b.y) }
            translate(0f, 3.dp.toPx()) { drawPath(path, Color(0x66000000), style = androidx.compose.ui.graphics.drawscope.Stroke((2.5f + n).dp.toPx(), cap = StrokeCap.Round)) }
            drawPath(path, Color(0xFFC0392E), style = androidx.compose.ui.graphics.drawscope.Stroke((1.4f + n * .8f).dp.toPx(), cap = StrokeCap.Round))
            listOf(a, b).forEach { p -> if (p.x in 0f..size.width) { drawCircle(Color(0xFF8E2219), 4.dp.toPx(), p); drawCircle(Color(0xFFE0B060), 1.6.dp.toPx(), p) } }
            val lx = (a.x + 2 * mid.x + b.x) / 4; val ly = (a.y + 2 * mid.y + b.y) / 4 + 14.dp.toPx() + ix * 4.dp.toPx()
            val t = measurer.measure("$n " + plural(n, L("нить", "thread"), L("нити", "threads"), L("нитей", "threads")), TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.cream))
            drawRoundRect(Color(0xB32A1810), Offset(lx - t.size.width / 2f - 6.dp.toPx(), ly - 2.dp.toPx()), androidx.compose.ui.geometry.Size(t.size.width + 12.dp.toPx(), t.size.height + 4.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()))
            drawText(t, topLeft = Offset(lx - t.size.width / 2f, ly))
            ix++
        }
    }
}

