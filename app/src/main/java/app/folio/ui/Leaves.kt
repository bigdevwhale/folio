package app.folio.ui

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.text.drawText
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import app.folio.data.Fields
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.widthIn
import android.media.MediaPlayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.folio.data.PageRow
import app.folio.data.Shot
import app.folio.domain.Part
import app.folio.domain.cutPages
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.folio.domain.Kind
import app.folio.domain.L
import app.folio.domain.Lang
import app.folio.domain.Levels
import app.folio.domain.Mood
import app.folio.domain.ROMAN
import app.folio.domain.plural
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val kindIndex = Kind.entries.associateWith { it.ordinal }

fun dayText(day: Long, weekday: Boolean = false): String {
    val d = LocalDate.ofEpochDay(day)
    val loc = Locale.forLanguageTag(L("ru", "en"))
    return d.format(DateTimeFormatter.ofPattern(if (weekday) L("d MMMM yyyy, EEEE", "EEEE, d MMMM yyyy") else L("d MMMM yyyy", "d MMMM yyyy"), loc))
}

@Composable
fun TitleLeaf(app: App, id: String, kind: Kind, look: BookLook) {
    val ps = app.shelf.pagesOf(id)
    val ch = app.shelf.chaptersOf(id)
    val threads = ps.sumOf { app.shelf.linksOf(it.id).size } / 2
    Column(Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Image(painterResource(Art.frontis[kindIndex.getValue(kind)]), null, Modifier.widthIn(max = 350.dp).fillMaxWidth(.78f).aspectRatio(420f / 360f))
        Spacer(Modifier.height(10.dp))
        BasicText(app.shelf.name(id), style = TextStyle(fontFamily = look.title, fontSize = 40.sp, color = look.accent, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold))
        BasicText(kind.sort.uppercase(), style = TextStyle(fontFamily = Plate, fontSize = 13.sp, letterSpacing = 3.sp, color = C.ink2))
        BasicText(look.orn, Modifier.padding(vertical = 10.dp), style = TextStyle(fontSize = 16.sp, color = look.gold))
        BasicText("«${kind.saying}»", style = TextStyle(fontFamily = look.body, fontStyle = FontStyle.Italic, fontSize = 18.sp, color = C.ink, textAlign = TextAlign.Center, lineHeight = 24.sp))
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
            Stat(ps.size, L("страниц", "pages"), look); Stat(ch.size, L("глав", "chapters"), look); Stat(threads, L("нитей", "threads"), look)
        }
        Spacer(Modifier.height(14.dp))
        BasicText(L("листайте – потяните страницу в сторону →", "turn pages – swipe sideways →"), style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = C.ink2))
    }
}

@Composable
private fun Stat(n: Int, l: String, look: BookLook) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        BasicText("$n", style = TextStyle(fontFamily = look.title, fontSize = 24.sp, color = look.accent))
        BasicText(l.uppercase(), style = TextStyle(fontFamily = Plate, fontSize = 11.sp, letterSpacing = 1.sp, color = C.ink2))
    }
}

@Composable
fun TocLeaf(app: App, book: String, ls: List<Leaf>, look: BookLook, selected: Int? = null, jump: (Int) -> Unit) {
    Column(Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 24.dp).clipToBounds().verticalScroll(rememberScrollState()).padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 2.dp)) {
        Image(painterResource(Art.head[0]), null, Modifier.fillMaxWidth().height(54.dp))
        BasicText(L("Оглавление", "Contents"), Modifier.fillMaxWidth().padding(vertical = 8.dp), style = TextStyle(fontFamily = look.title, fontSize = 30.sp, color = C.ink, textAlign = TextAlign.Center))
        ChapterControls(app, book)
        val notes = ls.mapIndexedNotNull { i, leaf -> (leaf as? Leaf.Note)?.let { IndexedValue(i, it) } }
            .groupBy { it.value.chapter?.id }
        app.shelf.chaptersOf(book).forEachIndexed { index, chapter ->
            val entries = notes[chapter.id].orEmpty()
            val first = entries.firstOrNull()?.index
            TocRow(ROMAN.getOrNull(index) ?: (index + 1).toString(), chapter.title, first?.plus(1), look, big = true) {
                if (first == null) app.write(book, chapter.id, useChapterForDraft = true) else jump(first)
            }
            entries.forEach { (i, l) -> TocRow("", l.page.title, i + 1, look, big = false, active = i == selected, sealed = l.page.isSealed()) { jump(i) } }
        }
        notes[null]?.forEach { (i, l) -> TocRow("", l.page.title, i + 1, look, big = false, sealed = l.page.isSealed()) { jump(i) } }
        TocRow("❦", L("Указатель", "Index"), ls.size, look, big = true) { jump(ls.lastIndex) }
        if (ls.none { it is Leaf.Note }) BasicText(L("Нажмите на главу, чтобы написать первую страницу.", "Tap a chapter to write its first page."),
            Modifier.padding(top = 18.dp), style = hand)
    }
}

@Composable
private fun TocRow(num: String, t: String, page: Int?, look: BookLook, big: Boolean, active: Boolean = false, sealed: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(if (active) C.mark else Color.Transparent, RoundedCornerShape(4.dp))
        .clickable(onClick = onClick).padding(vertical = if (big) 6.dp else 4.dp, horizontal = if (big) 0.dp else 18.dp), verticalAlignment = Alignment.Bottom) {
        if (big) BasicText(num, Modifier.widthIn(min = 24.dp).padding(end = 4.dp), style = TextStyle(fontFamily = Plate, fontSize = 14.sp, color = C.ink2))
        Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
            if (sealed) WaxSeal(Modifier.padding(end = 5.dp).align(Alignment.CenterVertically).size(17.dp))
            BasicText(t, style = TextStyle(fontFamily = if (big) look.title else look.body, fontSize = if (big) 19.sp else 14.sp, color = if (big) C.ink else C.ink2), maxLines = if (big) 3 else 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            BasicText(" ·······································································", Modifier.weight(1f), style = TextStyle(fontSize = 10.sp, color = Color(0x667A5028)), maxLines = 1)
        }
        BasicText(page?.toString() ?: L("+ Страница", "+ Page"), Modifier.padding(start = 4.dp), style = TextStyle(fontFamily = if (page == null) Hand else Plate, fontSize = 15.sp, color = if (page == null) look.accent else C.ink2))
    }
}

/** A blob of red wax with a leaf pressed into it: the entry is sealed. */
@Composable
private fun WaxSeal(modifier: Modifier) {
    val says = L("запечатано", "sealed")
    androidx.compose.foundation.Canvas(modifier.semantics { contentDescription = says }) {
        val r = size.minDimension / 2
        val blob = androidx.compose.ui.graphics.Path().apply {
            for (i in 0..36) {
                val a = i * Math.PI / 18; val k = r * (.90f + .06f * Math.sin(a * 5 + .6).toFloat() + .04f * Math.cos(a * 3).toFloat())
                val x = center.x + k * Math.cos(a).toFloat(); val y = center.y + k * Math.sin(a).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(blob, Brush.radialGradient(listOf(Color(0xFFC0392B), Color(0xFF7A1F16)), center + Offset(-r * .25f, -r * .3f), r * 1.4f))
        drawCircle(Color(0x66401008), r * .60f, style = androidx.compose.ui.graphics.drawscope.Stroke(r * .10f))
        drawOval(Color(0xFFE8A99A), center + Offset(-r * .17f, -r * .36f), androidx.compose.ui.geometry.Size(r * .34f, r * .72f))
        drawLine(Color(0xFF7A1F16), center + Offset(0f, -r * .3f), center + Offset(0f, r * .42f), r * .08f)
    }
}

/**
 * One entry on the book's paper. A long one either scrolls or – when [cuts] are asked for by [onCuts] – lies on several pages
 * turned sideways, this being the page number [part].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteLeaf(app: App, l: Leaf.Note, look: BookLook, n: Int, open: ((PageRow) -> Unit)? = null, arrange: ((String) -> Unit)? = null,
             part: Int = 0, cuts: List<Part>? = null, onCuts: ((List<Part>) -> Unit)? = null) {
    val p = l.page
    val mood = Mood.of(p.mood)
    val links = app.shelf.linksOf(p.id).mapNotNull { app.shelf.page(it) }
    if (p.isSealed()) { SealedLeaf(p, look); return }
    val fields = app.shelf.fields(p.book)
    val extraName = app.shelf.book(p.book)?.extra
    val scroll = rememberScrollState()
    val paged = onCuts != null && arrange == null
    // what must not be cut between two pages: where each thing lies on the sheet, from top to bottom
    val atoms = remember(p.id) { HashMap<String, Pair<androidx.compose.ui.layout.LayoutCoordinates, IntRange>>() }
    val sheetAt = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
    val lineAt = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
    var moved by remember { mutableIntStateOf(0) }
    var sheetHeight by remember { mutableIntStateOf(0) }
    fun Modifier.whole(key: String): Modifier = if (!paged) this else this.onGloballyPositioned { c ->
        val s = sheetAt[0]?.takeIf { it.isAttached } ?: return@onGloballyPositioned
        val y = s.localPositionOf(c, Offset.Zero).y.toInt()
        val at = y..y + c.size.height
        if (atoms[key]?.second != at) moved++
        atoms[key] = c to at
    }
    // pictures moved by hand sit where they were put; the rest flow after the text
    val spots = remember(p.id, p.layout) { androidx.compose.runtime.mutableStateMapOf<String, Spot>().apply { putAll(Spot.parse(p.layout)) } }
    val flowAt = remember { androidx.compose.runtime.mutableStateMapOf<String, Offset>() }
    var root by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    var arranging by remember { mutableStateOf(false) }
    val sizes = remember { androidx.compose.runtime.mutableStateMapOf<String, androidx.compose.ui.unit.IntSize>() }
    var textAt by remember { mutableStateOf(Offset.Zero) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    // Positions are stored in dp. Keep the original layout when the page temporarily narrows.
    var columnWidth by remember { mutableIntStateOf(0) }
    fun visibleSpot(key: String): Spot? {
        val spot = spots[key] ?: return null
        val image = sizes[key] ?: return spot
        if (columnWidth <= 0) return spot
        val rightmost = (columnWidth - image.width * spot.s).coerceAtLeast(0f) / density.density
        return spot.copy(x = spot.x.coerceAtMost(rightmost))
    }
    fun Modifier.outline(): Modifier = if (arrange == null) this else this.border(1.5.dp, Color(0x99B0302A), RoundedCornerShape(4.dp))
    fun Modifier.movable(@Suppress("UNUSED_PARAMETER") key: String): Modifier = this
    // which picture lies under a finger: the last placed on top wins
    fun hit(at: Offset): String? {
        val keys = p.shots.indices.map { Shot.key(it) } + listOf("drawing", "gif", "sticker")
        return keys.reversed().firstOrNull { k ->
            val sz = sizes[k] ?: return@firstOrNull false
            val sp = visibleSpot(k)
            val o = sp?.let { Offset(it.x * density.density, it.y * density.density) } ?: flowAt[k] ?: return@firstOrNull false
            val sc = sp?.s ?: 1f
            androidx.compose.ui.geometry.Rect(o.x, o.y, o.x + sz.width * sc, o.y + sz.height * sc).inflate(12f).contains(at)
        }
    }
    val arrangeInput = if (arrange == null) Modifier else Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val key = hit(down.position) ?: return@awaitEachGesture
            down.consume()
            do {
                val e = awaitPointerEvent()
                val pan = e.calculatePan()
                val zoom = e.calculateZoom()
                val turn = e.calculateRotation()
                val cur = visibleSpot(key) ?: flowAt[key]?.let { o -> Spot(o.x / density.density, o.y / density.density) } ?: Spot(0f, 0f)
                spots[key] = cur.copy(x = cur.x + pan.x / density.density, y = cur.y + pan.y / density.density, s = (cur.s * zoom).coerceIn(.4f, 2.5f), r = cur.r + turn)
                arrange(Spot.json(spots))
                e.changes.forEach { it.consume() }
            } while (e.changes.any { it.pressed })
        }
    }
    @Composable fun Placed(key: String, flow: Modifier, content: @Composable (Modifier) -> Unit) {
        if (key in spots) return
        content(flow.whole(key).onGloballyPositioned { c -> root?.let { r -> if (r.isAttached && c.isAttached) flowAt[key] = r.localPositionOf(c, Offset.Zero) } }.onSizeChanged { sizes[key] = it }.outline())
    }
    val shots = p.shots
    val photoViews: List<Pair<String, @Composable (Modifier) -> Unit>> = shots.mapIndexed { i, shot -> Shot.key(i) to { m: Modifier -> picture(shot.path)?.let { painter ->
        // one photo takes the page; several are pasted in pairs, a bit smaller
        val wide = if (shots.size == 1) 180.dp else 124.dp
        val words = shot.caption.ifBlank { if (i > 0) "" else if (Fields.PLACE in fields && p.place != null) p.title else p.place ?: p.title }
        Column(m.rotate(if ((p.id + i) % 2 == 0L) 2f else -2.4f).shadow(6.dp).background(Color(0xFFFBF6EA)).padding(8.dp).padding(bottom = 4.dp)) {
            Image(painter, null, Modifier.width(wide).aspectRatio(1.15f), contentScale = ContentScale.Crop)
            BasicText(words, Modifier.width(wide).padding(top = 4.dp), style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = C.ink2Fix, textAlign = TextAlign.Center), maxLines = 2)
        }
    } ?: Unit } }
    val drawingView: (@Composable (Modifier) -> Unit)? = p.drawing?.let { dr -> { m: Modifier -> picture(dr)?.let { painter ->
        Column(m, horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painter, null, Modifier.width(230.dp).aspectRatio(1f))
            BasicText(L("рисунок на полях", "a margin drawing"), style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = C.ink2))
        }
    } } }
    val gifView: (@Composable (Modifier) -> Unit)? = p.gif?.let { g -> { m: Modifier ->
        Column(m, horizontalAlignment = Alignment.CenterHorizontally) {
            Gif(g, Modifier.size(200.dp, 160.dp).clip(RoundedCornerShape(50)).border(4.dp, Color(0xFFC99A2E), RoundedCornerShape(50)))
            BasicText(L("живая картинка", "living picture"), style = TextStyle(fontFamily = Hand, fontSize = 13.sp, color = C.ink2))
        }
    } }
    val stickerView: (@Composable (Modifier) -> Unit)? = p.sticker?.let { st -> { m: Modifier -> sticker(app.lib.media, st)?.let { Image(it, null, m.size(72.dp).rotate(8f)) } } }
    val holesAt = remember { mutableStateOf(Flowed(emptyList(), emptyList())) }
    val views = photoViews + listOfNotNull(drawingView?.let { "drawing" to it }, gifView?.let { "gif" to it }, stickerView?.let { "sticker" to it })
    var tying by remember { mutableStateOf(false) }
    if (tying) ThreadDialog(app, p.id, app.shelf.linksOf(p.id).toSet(), { id, on -> app.run { if (on) link(p.id, id) else unlink(p.id, id) } }) { tying = false }
    if (arranging) ArrangeDialog(app, l, look, n, { arranging = false }) { lay -> app.run { savePage(p.copy(layout = lay)) }; arranging = false }
    // everything stays inside the printed frame: scrolled lines slide under its edge, not over it
    // on ruled paper the text keeps between the red lines
    val rule = Margins.of(app.shelf.book(p.book), app.shelf.kind(p.book))
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
    val padL = rule?.let { maxWidth * it.first + 6.dp } ?: maxOf(34.dp, maxWidth * .085f)
    val padR = rule?.let { maxWidth * it.second + 6.dp } ?: maxOf(30.dp, maxWidth * .08f)
    val edge = maxOf(22.dp, maxHeight * .036f)
    val room = with(density) { (maxHeight - edge * 2).roundToPx() }
    val headPx = with(density) { PART_HEAD.roundToPx() }; val footPx = with(density) { PART_FOOT.roundToPx() }
    val now = cuts?.getOrNull(part)
    if (paged) LaunchedEffect(moved, sheetHeight, room, spots.toMap(), sizes.toMap(), holesAt.value) {
        if (sheetHeight == 0) return@LaunchedEffect
        val s = sheetAt[0]?.takeIf { it.isAttached } ?: return@LaunchedEffect
        val text = lineAt[0]?.takeIf { it.isAttached }?.let { s.localPositionOf(it, Offset.Zero).y } ?: 0f
        val lines = holesAt.value.lines.map { (a, b) -> (text + a).toInt() + 1..(text + b).toInt() - 1 }
        val hand = holesAt.value.holes.map { (text + it.top).toInt()..(text + it.bottom).toInt() }
        // the little ornament never stays alone at the foot: it goes with the keepsakes under it
        val things = atoms.filterValues { it.first.isAttached }.mapValues { it.value.second }.toMutableMap()
        val orn = things["orn"]; val scraps = things["scraps"]
        if (orn != null && scraps != null) things["orn"] = orn.first..scraps.last
        onCuts!!(cutPages(sheetHeight, things.values + lines + hand, room, room - footPx, room - headPx - footPx))
    }
    Box(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = edge).clipToBounds()) {
    if (paged && part > 0) Row(Modifier.fillMaxWidth().height(PART_HEAD).padding(start = padL - 20.dp, end = padR - 20.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicText(p.title, Modifier.weight(1f), style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = C.ink2), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        BasicText("$n · ${part + 1}", style = TextStyle(fontFamily = Plate, fontSize = 12.sp, color = C.ink2))
    }
    // turned sideways, the page is a window onto its own part of the sheet
    val from = if (part == 0) 0 else now?.from ?: 0
    Column(if (!paged) Modifier.fillMaxSize().verticalScroll(scroll)
        else Modifier.padding(top = if (part > 0) PART_HEAD else 0.dp).fillMaxWidth()
            .height(with(density) { (now?.let { it.to - it.from } ?: if (part > 0) 0 else room).coerceAtMost(room).toDp() }).clipToBounds()
            .layout { m, c -> val sheet = m.measure(c.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity)); layout(sheet.width, c.maxHeight) { sheet.place(0, -from) } }
            .onGloballyPositioned { sheetAt[0] = it }.onSizeChanged { sheetHeight = it.height }) {
    Box(Modifier.fillMaxWidth().padding(start = padL - 20.dp, end = padR - 20.dp, top = 8.dp, bottom = 2.dp)
        .onSizeChanged { columnWidth = it.width }.onGloballyPositioned { root = it }.then(arrangeInput)) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.whole("top"), verticalAlignment = Alignment.CenterVertically) {
            BasicText((l.chapter?.title ?: "").uppercase(), Modifier.weight(1f), style = TextStyle(fontFamily = Plate, fontSize = 11.sp, letterSpacing = 2.sp, color = C.ink2))
            BasicText("$n", style = TextStyle(fontFamily = Plate, fontSize = 12.sp, color = C.ink2))
        }
        if (l.first && l.chapter != null) {
            Image(painterResource(Art.head[kindIndex.getValue(app.shelf.kind(p.book))]), null, Modifier.fillMaxWidth().whole("head").padding(top = 8.dp).height(50.dp))
            BasicText(l.chapter.title, Modifier.fillMaxWidth().whole("chapter").padding(bottom = 6.dp), style = TextStyle(fontFamily = look.title, fontSize = 28.sp, color = look.accent, textAlign = TextAlign.Center))
        }
        Row(Modifier.whole("title"), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                BasicText(dayText(p.day, true), Modifier.padding(top = 8.dp), style = TextStyle(fontFamily = Hand, fontSize = 16.sp, color = C.ink2))
                BasicText(p.title, style = TextStyle(fontFamily = look.title, fontSize = look.titleSize * .8f, color = C.ink, lineHeight = look.titleSize * .9f))
            }
            Image(painterResource(Art.vignette[p.vignette.coerceIn(0, Art.vignette.lastIndex)]), null, Modifier.size(56.dp).padding(top = 6.dp))
        }
        Spacer(Modifier.height(8.dp))
        val txt = markup(p.text, look.accent)
        val style = TextStyle(fontFamily = look.body, fontSize = look.bodySize, color = C.ink, lineHeight = (look.line).em, fontStyle = if (look.italic) FontStyle.Italic else FontStyle.Normal)
        // pictures placed by hand become holes the text runs around
        val holes = spots.keys.mapNotNull { k -> sizes[k]?.let { sz ->
            val sp = visibleSpot(k) ?: return@mapNotNull null
            val rad = Math.toRadians(sp.r.toDouble()); val c = Math.cos(rad).toFloat(); val sn = Math.sin(rad).toFloat()
            val w = sz.width * sp.s; val h = sz.height * sp.s
            val xs = listOf(0f, w * c, -h * sn, w * c - h * sn); val ys = listOf(0f, w * sn, h * c, w * sn + h * c)
            val ox = sp.x * density.density - textAt.x; val oy = sp.y * density.density - textAt.y
            androidx.compose.ui.geometry.Rect(ox + xs.min(), oy + ys.min(), ox + xs.max(), oy + ys.max())
        } }
        Box(Modifier.onGloballyPositioned { c -> lineAt[0] = c; root?.let { r -> if (r.isAttached && c.isAttached) textAt = r.localPositionOf(c, Offset.Zero) } }) {
            TextFlow(txt, style, holes, if (look.dropCap && txt.length > 40 && txt.text.first().isLetter()) Art.initial[kindIndex.getValue(app.shelf.kind(p.book))] to look else null) { lines -> if (paged) Flowed(lines, holes).let { if (it != holesAt.value) holesAt.value = it } }
        }
        val loose = photoViews.filter { it.first !in spots }
        if (loose.isNotEmpty()) FlowRow(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            loose.forEach { (key, v) -> androidx.compose.runtime.key(key) { Placed(key, Modifier, v) } }
        }
        drawingView?.let { v -> Placed("drawing", Modifier.padding(vertical = 10.dp).align(Alignment.CenterHorizontally), v) }
        gifView?.let { v -> Placed("gif", Modifier.padding(vertical = 12.dp).align(Alignment.CenterHorizontally), v) }
        stickerView?.let { v -> Placed("sticker", Modifier.align(Alignment.End), v) }
        p.audio?.let { a -> Box(Modifier.whole("voice")) { Voice(a, p.voiceSec) } }
        p.fileList.forEach { f -> Box(Modifier.whole("f:$f").padding(vertical = 4.dp)) { FileTag(f, look) } }
        p.linkUrl?.let { u ->
            Row(Modifier.whole("link").padding(vertical = 8.dp).fillMaxWidth().border(1.dp, Color(0x667A5028), RoundedCornerShape(4.dp)).padding(8.dp)) {
                BasicText(L("БИЛЕТ", "TICKET"), Modifier.padding(end = 8.dp), style = TextStyle(fontFamily = Plate, fontSize = 11.sp, color = look.accent))
                BasicText(p.linkTitle ?: u, style = TextStyle(fontFamily = look.body, fontSize = 14.sp, color = C.ink), maxLines = 2)
            }
        }
        Spacer(Modifier.height(4.dp))
        BasicText(look.orn, Modifier.fillMaxWidth().whole("orn"), style = TextStyle(fontSize = 15.sp, color = look.gold, textAlign = TextAlign.Center))
        // the page's keepsakes, pasted in like a scrapbook: each a thing of its own, with a small pencil caption
        // one row, swiped sideways if it is long, so the page keeps its height
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().whole("scraps").padding(top = 4.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()).widthIn(min = maxWidth), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.Top) {
            if (Fields.MOOD in fields) Scrap(L("настроение", "mood"), -3f) {
                Box(contentAlignment = Alignment.Center) {
                    Blot(Color(mood.color), Modifier.size(64.dp, 48.dp), p.id.toInt())
                    BasicText(mood.title, style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = Color.White.copy(alpha = .92f)))
                }
            }
            if (Fields.PLACE in fields && (p.place != null || p.hasPoint)) {
                val pl = p.place ?: L("точка на карте", "a point on the map")
                val map = p.hasPoint && open != null
                Scrap(if (map) L("где · на карте ›", "where · map ›") else L("где", "where"), 6f, if (map) ({ app.go(Screen.Map(p.book, p.id)) }) else null) {
                    Box(Modifier.size(66.dp).border(2.dp, look.accent.copy(alpha = .6f), CircleShape).padding(3.dp).border(1.dp, look.accent.copy(alpha = .45f), CircleShape).padding(5.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            BasicText(pl, style = TextStyle(fontFamily = Plate, fontSize = 8.sp, lineHeight = 9.sp, color = look.accent.copy(alpha = .85f), textAlign = TextAlign.Center), maxLines = 3)
                            BasicText(LocalDate.ofEpochDay(p.day).let { "%02d.%02d".format(it.dayOfMonth, it.monthValue) }, style = TextStyle(fontFamily = Plate, fontSize = 11.sp, color = look.accent.copy(alpha = .85f)))
                        }
                    }
                }
            }
            if (Fields.PEOPLE in fields && p.peopleList.isNotEmpty()) Scrap(L("с кем", "with"), -2f) {
                Box {
                    Column(Modifier.padding(top = 8.dp).shadow(2.dp).background(Color(0xFFFBF7EC)).drawBehind {
                        var y = 19.dp.toPx(); while (y < size.height) { drawLine(Color(0x334B6584), Offset(0f, y), Offset(size.width, y), 1f); y += 16.dp.toPx() }
                    }.padding(start = 10.dp, end = 12.dp, top = 6.dp, bottom = 4.dp)) {
                        p.peopleList.forEach { BasicText(it, style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = Color(0xFF2E3E5C), lineHeight = 16.sp)) }
                    }
                    Image(painterResource(Art.deco[4]), null, Modifier.align(Alignment.TopStart).offset(x = 4.dp, y = (-2).dp).size(14.dp, 28.dp).rotate(8f))
                }
            }
            if (Fields.MUSIC in fields && (p.music != null || p.track != null)) {
                val m = p.music ?: p.track?.let { java.io.File(it).nameWithoutExtension } ?: ""
                Scrap(L("звучало", "playing"), 2.5f) { MusicTicket(m, p.track, look) }
            }
            if (extraName != null) p.extra?.let { ex ->
                Scrap(extraName, -1.5f) {
                    Box(Modifier.padding(top = 2.dp).widthIn(max = 150.dp).shadow(2.dp, RoundedCornerShape(50)).background(Color(0xFFF7EEDA), RoundedCornerShape(50))
                        .border(1.5.dp, look.gold, RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 6.dp)) {
                        BasicText(ex, style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.inkFix, textAlign = TextAlign.Center, lineHeight = 16.sp), maxLines = 3)
                    }
                }
            }
            if (Fields.THREAD in fields && links.isNotEmpty()) Scrap(L("нить к", "a thread to"), 1.5f) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(Art.ui[2]), null, Modifier.size(32.dp))
                    // each end of the thread is a way to the page it is tied to
                    Column { links.forEach { t ->
                        BasicText("«${t.title}»", Modifier.let { m -> if (open != null) m.clickable { open(t) }.padding(vertical = 3.dp) else m },
                            style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = Color(0xFFA8322A), lineHeight = 15.sp,
                                textDecoration = if (open != null) androidx.compose.ui.text.style.TextDecoration.Underline else null))
                    } }
                }
            }
        }
        }
        if (Fields.TAGS in fields && p.tagList.isNotEmpty()) Column(Modifier.fillMaxWidth().whole("tags").padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText(L("слова для указателя", "index words"), style = TextStyle(fontFamily = Hand, fontSize = 11.sp, color = C.ink2.copy(alpha = .75f), fontStyle = FontStyle.Italic))
            Box {
                Box(Modifier.matchParentSize().padding(top = 5.dp).drawBehind { drawLine(Color(0xFFB08A56), Offset(0f, 0f), Offset(size.width, 0f), 1.5.dp.toPx()) })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    p.tagList.forEachIndexed { k, t ->
                        Column(Modifier.rotate(if (k % 2 == 0) -4f else 3f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(1.5.dp, 8.dp).background(Color(0xFFB08A56)))
                            Row(Modifier.shadow(1.dp, RoundedCornerShape(topStart = 7.dp, bottomStart = 7.dp, topEnd = 2.dp, bottomEnd = 2.dp)).background(Color(0xFFEFE2C2), RoundedCornerShape(topStart = 7.dp, bottomStart = 7.dp, topEnd = 2.dp, bottomEnd = 2.dp))
                                .padding(start = 5.dp, end = 8.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(4.dp).border(1.dp, Color(0xFFB08A56), CircleShape))
                                BasicText(" $t", style = TextStyle(fontFamily = look.body, fontSize = 13.sp, color = look.accent, fontStyle = FontStyle.Italic))
                            }
                        }
                    }
                }
            }
        }
        FlowRow(Modifier.align(Alignment.CenterHorizontally).whole("acts").padding(top = 6.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (arrange == null) {
            BasicText(L("✎ править", "✎ edit"), Modifier.clickable { app.write(edit = p) }, style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.ink2))
            if (views.isNotEmpty() && p.id > 0) BasicText(L("✥ двигать", "✥ move"), Modifier.clickable { arranging = true }, style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.ink2))
            if (p.id > 0) BasicText(L("🧵 нить", "🧵 thread"), Modifier.clickable { tying = true }, style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.ink2))
            if (p.id > 0) BasicText(L("◉ запечатать", "◉ seal"), Modifier.clickable { app.sheet(Sheet.Seal(p.id)) }, style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.ink2))
            }
        }
    }
    // the pictures placed by hand, over the page; they scroll with it
    views.forEach { (key, v) -> visibleSpot(key)?.let { sp ->
        v(Modifier.offset { androidx.compose.ui.unit.IntOffset((sp.x * density.density).toInt(), (sp.y * density.density).toInt()) }.movable(key)
            .onSizeChanged { sizes[key] = it }
            .graphicsLayer { scaleX = sp.s; scaleY = sp.s; rotationZ = sp.r; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f) }.outline())
    } }
    // room below for a picture dragged past the end of the text
    if (!paged) Spacer(Modifier.width(1.dp).height((spots.values.maxOfOrNull { it.y + 260f * it.s } ?: 0f).dp))
    }
    }
    if (paged && cuts != null && part < cuts.lastIndex) BasicText(L("дальше →", "read on →"), Modifier.align(Alignment.BottomEnd).padding(end = padR - 20.dp), style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = C.leather))
    // something is still below: a soft fade and a pencilled «more» at the foot of the page
    if (!paged && scroll.maxValue - scroll.value > with(androidx.compose.ui.platform.LocalDensity.current) { 36.dp.toPx() }) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(54.dp)
        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x55B08A56)))), contentAlignment = Alignment.BottomCenter) {
        BasicText(L("ещё ↓", "more ↓"), Modifier.padding(bottom = 8.dp).background(Color(0xE6F3E9D2), RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 1.dp),
            style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = C.leather))
    }
    }
    }
}

@Composable
private fun Voice(path: String, sec: Int) {
    var playing by remember { mutableStateOf(false) }
    val mp = remember(path) { mutableStateOf<MediaPlayer?>(null) }
    Row(Modifier.padding(vertical = 8.dp).clickable {
        if (playing) { mp.value?.stop(); mp.value?.release(); mp.value = null; playing = false }
        else runCatching { MediaPlayer().apply { setDataSource(path); prepare(); start(); setOnCompletionListener { playing = false; release(); mp.value = null } }.also { mp.value = it; playing = true } }
    }, verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(Art.tool[4]), null, Modifier.size(34.dp))
        BasicText(if (playing) " ■ " else " ▶ ", style = TextStyle(fontSize = 16.sp, color = C.ink))
        BasicText("%d:%02d".format(sec / 60, sec % 60), style = TextStyle(fontFamily = Hand, fontSize = 16.sp, color = C.ink2))
    }
}

/** The index at the back: people, places and words with the pages they appear on. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IndexLeaf(app: App, ls: List<Leaf>, look: BookLook, jump: (Int) -> Unit) {
    var kind by remember { mutableStateOf(0) }
    val notes = ls.withIndex().filter { it.value is Leaf.Note }.map { it.index to (it.value as Leaf.Note).page }
    val entries: Map<String, List<Int>> = notes.flatMap { (i, p) ->
        when (kind) { 0 -> p.peopleList; 1 -> p.tagList; 2 -> listOfNotNull(p.place); else -> listOf(Mood.of(p.mood).title) }.map { it to i }
    }.groupBy({ it.first }, { it.second }).toSortedMap(compareBy { it.lowercase() })
    Column(Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 24.dp).clipToBounds().verticalScroll(rememberScrollState()).padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 2.dp)) {
        Image(painterResource(Art.head[0]), null, Modifier.fillMaxWidth().height(54.dp))
        BasicText(L("Указатель", "Index"), Modifier.fillMaxWidth().padding(vertical = 6.dp), style = TextStyle(fontFamily = look.title, fontSize = 30.sp, color = C.ink, textAlign = TextAlign.Center))
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(L("Именной", "Names"), L("Предметный", "Subjects"), L("Места", "Places"), L("Настроения", "Moods")).forEachIndexed { i, t ->
                BasicText(t, Modifier.background(if (kind == i) C.leather else Color(0x22000000), RoundedCornerShape(3.dp)).clickable { kind = i }.padding(horizontal = 7.dp, vertical = 3.dp),
                    style = TextStyle(fontFamily = Plate, fontSize = 12.sp, color = if (kind == i) C.goldText else C.ink2))
            }
        }
        if (kind == 2 && notes.any { it.second.hasPoint }) BasicText(L("развернуть карту ›", "unfold the map ›"), Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp).clickable { app.go(Screen.Map(notes.first().second.book)) }.padding(horizontal = 10.dp, vertical = 4.dp),
            style = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = look.accent, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline))
        Spacer(Modifier.height(10.dp))
        var letter = ""
        entries.forEach { (w, pages) ->
            val f = w.first().uppercase()
            if (f != letter) { letter = f; BasicText(f, Modifier.padding(top = 8.dp), style = TextStyle(fontFamily = look.title, fontSize = 22.sp, color = look.accent)) }
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.Bottom) {
                BasicText(w, style = TextStyle(fontFamily = look.body, fontSize = 15.sp, color = C.ink))
                BasicText(" ································································", Modifier.weight(1f), style = TextStyle(fontSize = 10.sp, color = Color(0x667A5028)), maxLines = 1)
                pages.distinct().forEachIndexed { k, pg ->
                    BasicText((if (k > 0) ", " else "") + "${pg + 1}", Modifier.clickable { jump(pg) }, style = TextStyle(fontFamily = Plate, fontSize = 14.sp, color = look.accent))
                }
            }
        }
        if (entries.isEmpty()) BasicText(L("Указатель составится сам, когда в книге появятся люди, места и слова.", "The index fills itself as people, places and words appear."), style = hand)
    }
}

/** ⋯ – what you can do with the book and the open page. */
@Composable
fun BookMenu(app: App, id: String, page: PageRow?, close: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0x99000000)).tapAway(close), contentAlignment = Alignment.BottomCenter) {
        Column(Modifier.widthIn(max = 540.dp).fillMaxWidth().background(C.paper, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)).tapAway {}.verticalScroll(rememberScrollState()).padding(20.dp).padding(bottom = 24.dp)) {
            BasicText(app.shelf.name(id), style = heading)
            page?.let { BasicText("«${it.title}»", style = hand) }
            Spacer(Modifier.height(10.dp))
            val items = buildList {
                if (page != null) add(Triple(Art.tool[0], L("Править страницу", "Edit page")) { close(); app.write(edit = page) })
                add(Triple(Art.tool[0], L("Новая страница", "New page")) { close(); app.write(book = id, chapter = page?.chapter) })
                add(Triple(Art.ui[9], L("Открытка", "Postcard")) { close(); app.sheet(Sheet.Card(id, page?.id)) })
                add(Triple(Art.tool[13], L("Формуляр книги", "The book's card")) { close(); app.sheet(Sheet.Profile(id)) })
                add(Triple(Art.tool[6], L("Поля страниц", "Page fields")) { close(); app.sheet(Sheet.Fields(id)) })
                add(Triple(Art.ui[10], L("Оформление книги", "The book's dress")) { close(); app.sheet(Sheet.Style(id)) })
                add(Triple(Art.tool[15], L("Карта мест", "The map of places")) { close(); app.go(Screen.Map(id)) })
                if (page != null) add(Triple(Art.ui[11], L("Вырвать страницу", "Tear out the page")) {
                    close(); app.run { delete(page) }; app.toast(L("Страница вырвана. Книга чуть-чуть обиделась.", "Page torn out. The book is a little hurt."), Art.ui[11])
                })
            }
            items.forEach { (img, t, f) ->
                Row(Modifier.fillMaxWidth().clickable(onClick = f).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(img), null, Modifier.size(30.dp))
                    BasicText(t, Modifier.padding(start = 12.dp), style = TextStyle(fontFamily = Serif, fontSize = 19.sp, color = C.ink))
                }
            }
        }
    }
}

/** Russian instrumental for «с кем»: Маша → Машей, Лёва → Лёвой, Петя → Петей, мама → мамой, Иван → Иваном. */
fun instrumental(n: String): String = when {
    Regex("[шжчщц]а$", RegexOption.IGNORE_CASE).containsMatchIn(n) -> n.dropLast(1) + "ей"
    n.endsWith("а") || n.endsWith("А") -> n.dropLast(1) + "ой"
    n.endsWith("я") || n.endsWith("Я") -> n.dropLast(1) + "ей"
    n.endsWith("й") || n.endsWith("ь") -> n.dropLast(1) + "ем"
    Regex("[бвгджзклмнпрстфхцчшщ]$", RegexOption.IGNORE_CASE).containsMatchIn(n) -> n + "ом"
    else -> n
}

/** An illuminated initial with the first lines wrapping beside it and the rest running full width below. */
@Composable
private fun DropCap(txt: androidx.compose.ui.text.AnnotatedString, style: TextStyle, look: BookLook, frame: Int) {
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val dens = androidx.compose.ui.platform.LocalDensity.current
        val cap = 50.dp; val gap = 8.dp
        val body = txt.subSequence(1, txt.length)
        val side = with(dens) { (maxWidth - cap - gap).roundToPx() }
        val m = remember(body, side, style) { measurer.measure(body, style, constraints = androidx.compose.ui.unit.Constraints(maxWidth = side.coerceAtLeast(1))) }
        val capPx = with(dens) { cap.toPx() }
        var lines = 0
        while (lines < m.lineCount && m.getLineTop(lines) < capPx - 4) lines++
        val cut = if (lines >= m.lineCount) body.length else m.getLineEnd(lines - 1, visibleEnd = false).coerceIn(0, body.length)
        Column {
            Row {
                Box(Modifier.size(cap).padding(top = 2.dp), contentAlignment = Alignment.Center) {
                    Image(painterResource(frame), null, Modifier.fillMaxSize())
                    BasicText(txt.text.first().uppercase(), style = TextStyle(fontFamily = look.title, fontSize = 26.sp, color = look.accent))
                }
                Spacer(Modifier.width(gap))
                BasicText(body.subSequence(0, cut), style = style)
            }
            if (cut < body.length) {
                val rest = body.subSequence(cut, body.length)
                BasicText(if (rest.text.startsWith("\n")) rest.subSequence(1, rest.length) else rest, style = style)
            }
        }
    }
}

/**
 * Page text that runs around obstacles: the illuminated initial and any picture placed over it.
 * Each line takes the widest free stretch of its band; a band with too little room is skipped.
 */
@Composable
fun TextFlow(txt: androidx.compose.ui.text.AnnotatedString, style: TextStyle, holes: List<androidx.compose.ui.geometry.Rect>, cap: Pair<Int, BookLook>?, laid: ((List<Pair<Float, Float>>) -> Unit)? = null) {
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val dens = androidx.compose.ui.platform.LocalDensity.current
        val W = with(dens) { maxWidth.toPx() }
        val capPx = with(dens) { 50.dp.toPx() }; val gapPx = with(dens) { 8.dp.toPx() }; val pad = with(dens) { 8.dp.toPx() }; val minW = with(dens) { 70.dp.toPx() }
        val body = if (cap != null) txt.subSequence(1, txt.length) else txt
        val all = holes.map { androidx.compose.ui.geometry.Rect(it.left - pad, it.top - pad / 2, it.right + pad, it.bottom + pad / 2) } +
            listOfNotNull(cap?.let { androidx.compose.ui.geometry.Rect(0f, 0f, capPx + gapPx, capPx) })
        class Line(val r: androidx.compose.ui.text.TextLayoutResult, val x: Float, val y: Float)
        val lines = remember(body, style, W, all) {
            val out = mutableListOf<Line>()
            var pos = 0; var y = 0f; var guard = 0
            val lh = measurer.measure("Ag", style).size.height.toFloat()
            while (pos < body.length && guard++ < 2000) {
                // free stretches of this band
                var free = listOf(0f to W)
                all.filter { it.top < y + lh && it.bottom > y }.forEach { h ->
                    free = free.flatMap { (a, b) -> listOfNotNull((a to minOf(b, h.left)).takeIf { it.second - it.first > 0 }, (maxOf(a, h.right) to b).takeIf { it.second - it.first > 0 }) }
                }
                val best = free.maxByOrNull { it.second - it.first }
                if (best == null || best.second - best.first < minW) { y += lh / 2; continue }
                val chunk = body.subSequence(pos, minOf(body.length, pos + 600))
                val m = measurer.measure(chunk, style, constraints = androidx.compose.ui.unit.Constraints(maxWidth = (best.second - best.first).toInt().coerceAtLeast(1)), maxLines = 1)
                val end = m.getLineEnd(0, visibleEnd = false).coerceAtLeast(1)
                out += Line(m, best.first, y)
                pos += end; y += m.size.height
            }
            out
        }
        if (laid != null) androidx.compose.runtime.SideEffect { laid(lines.map { it.y to it.y + it.r.size.height }) }
        // what follows the text (keepsakes, tags) starts below every picture placed by hand, never under it
        val total = (lines.maxOfOrNull { it.y + it.r.size.height } ?: 0f).coerceAtLeast(if (cap != null) capPx else 0f)
            .coerceAtLeast((holes.maxOfOrNull { it.bottom } ?: 0f) + pad)
        Box(Modifier.fillMaxWidth().height(with(dens) { total.toDp() })) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) { lines.forEach { l -> strokes(l.r, Offset(l.x, l.y)); drawText(l.r, topLeft = Offset(l.x, l.y)) } }
            cap?.let { (frame, look) ->
                Box(Modifier.size(50.dp).padding(top = 2.dp), contentAlignment = Alignment.Center) {
                    Image(painterResource(frame), null, Modifier.fillMaxSize())
                    BasicText(txt.text.first().uppercase(), style = TextStyle(fontFamily = look.title, fontSize = 26.sp, color = look.accent))
                }
            }
        }
    }
}

/** How the text lay down: its lines from top to bottom and the pictures it runs around. */
private data class Flowed(val lines: List<Pair<Float, Float>>, val holes: List<androidx.compose.ui.geometry.Rect>)

/** The running title of a following page and the «read on» at the foot. */
private val PART_HEAD = 30.dp
private val PART_FOOT = 24.dp

/** A keepsake pasted onto the page, a little askew, with a pencilled word above saying what it is. */
@Composable
private fun Scrap(caption: String, tilt: Float, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Column(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        BasicText(caption, style = TextStyle(fontFamily = Hand, fontSize = 12.sp, color = if (onClick != null) C.leather else C.ink2.copy(alpha = .75f), fontStyle = FontStyle.Italic))
        Box(Modifier.rotate(tilt)) { content() }
    }
}

/** Where a picture was moved on its page: dp from the text's top left, a scale and a turn in degrees. */
data class Spot(val x: Float, val y: Float, val s: Float = 1f, val r: Float = 0f) {
    companion object {
        fun parse(j: String?): Map<String, Spot> = runCatching {
            val o = org.json.JSONObject(j ?: return emptyMap())
            o.keys().asSequence().associateWith { k -> o.getJSONArray(k).let { a -> Spot(a.getDouble(0).toFloat(), a.getDouble(1).toFloat(), a.optDouble(2, 1.0).toFloat(), a.optDouble(3, 0.0).toFloat()) } }
        }.getOrDefault(emptyMap())
        fun json(m: Map<String, Spot>): String = org.json.JSONObject().apply { m.forEach { (k, v) -> put(k, org.json.JSONArray(listOf(v.x.toDouble(), v.y.toDouble(), v.s.toDouble(), v.r.toDouble()))) } }.toString()
    }
}

/** The page full size, its pictures loose: drag with one finger, two fingers turn and resize. */
@Composable
fun ArrangeDialog(app: App, l: Leaf.Note, look: BookLook, n: Int, close: () -> Unit, done: (String?) -> Unit) {
    var lay by remember { mutableStateOf(l.page.layout) }
    var round by remember { mutableStateOf(0) }
    val kind = app.shelf.kind(l.page.book)
    androidx.compose.ui.window.Dialog(close, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.widthIn(max = 704.dp).fillMaxSize().background(Color(0xF0140E0A)).padding(horizontal = 12.dp, vertical = 26.dp)) {
            BasicText(L("Двигайте картинки пальцем", "Drag the pictures"), style = TextStyle(fontFamily = Serif, fontSize = 20.sp, color = C.cream))
            BasicText(L("двумя пальцами – повернуть и изменить размер", "two fingers turn and resize them"), style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = Color(0xFFD9C8A8)))
            Box(Modifier.padding(top = 8.dp).fillMaxWidth().weight(1f).shadow(8.dp).clip(RoundedCornerShape(3.dp))) {
                Image(painterResource(paperOf(app.shelf.book(l.page.book), kind)), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                Veil()
                androidx.compose.runtime.key(round) { NoteLeaf(app, l.copy(page = l.page.copy(layout = if (round > 0) null else l.page.layout)), look, n, arrange = { lay = it }) }
            }
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicText(L("↺ как было", "↺ reset"), Modifier.clickable { lay = null; round++ }.padding(8.dp), style = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = Color(0xFFE9DCC0)))
                BasicText(L("отмена", "cancel"), Modifier.clickable(onClick = close).padding(8.dp), style = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = Color(0xFFE9DCC0)))
                Box(Modifier.weight(1f)) { BigButton(L("Готово", "Done")) { done(lay) } }
            }
        }
    }
}

/** A file kept with the page, as a luggage tag: its name, opened by any app that can show it. */
@Composable
fun FileTag(path: String, look: BookLook) {
    val c = androidx.compose.ui.platform.LocalContext.current
    val name = app.folio.data.Backup.fileName(path)
    Row(Modifier.shadow(2.dp, RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp, topEnd = 3.dp, bottomEnd = 3.dp))
        .background(Color(0xFFEFE2C2), RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp, topEnd = 3.dp, bottomEnd = 3.dp))
        .clickable { openFile(c, path) }.padding(start = 8.dp, end = 12.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).border(1.5.dp, Color(0xFFB08A56), CircleShape))
        BasicText(" 📎 ", style = TextStyle(fontSize = 14.sp))
        BasicText(name, style = TextStyle(fontFamily = look.body, fontSize = 14.sp, color = C.inkFix), maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}

/** Hands a kept file to the app that can show it; says so when none can. */
fun openFile(c: android.content.Context, path: String) {
    val f = java.io.File(path)
    if (!f.exists()) { android.widget.Toast.makeText(c, L("Файла больше нет", "The file is gone"), android.widget.Toast.LENGTH_SHORT).show(); return }
    val uri = androidx.core.content.FileProvider.getUriForFile(c, c.packageName + ".files", f)
    val type = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: "*/*"
    val view = android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(uri, type).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    runCatching { c.startActivity(android.content.Intent.createChooser(view, app.folio.data.Backup.fileName(f.path)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { android.widget.Toast.makeText(c, L("Нечем открыть этот файл", "No app can open this file"), android.widget.Toast.LENGTH_SHORT).show() }
}

/** One song at a time across the whole app. */
object Player {
    private var mp: MediaPlayer? = null
    var now by mutableStateOf<String?>(null)
        private set
    fun toggle(path: String) {
        val again = now == path
        stop()
        if (again) return
        runCatching {
            MediaPlayer().apply { setDataSource(path); prepare(); start(); setOnCompletionListener { stop() } }.also { mp = it; now = path }
        }
    }
    fun stop() { mp?.let { runCatching { it.stop() }; it.release() }; mp = null; now = null }
    fun position() = runCatching { mp?.currentPosition ?: 0 }.getOrDefault(0)
    fun length() = runCatching { mp?.duration ?: 0 }.getOrDefault(0)
}

/** The «what was playing» ticket; with a song file attached a little record peeks out and spins while it plays. */
@Composable
fun MusicTicket(title: String, track: String?, look: BookLook) {
    val playing = track != null && Player.now == track
    val spin = androidx.compose.animation.core.rememberInfiniteTransition(label = "rec").animateFloat(0f, 360f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(2400, easing = androidx.compose.animation.core.LinearEasing)), label = "spin")
    var pos by remember { mutableStateOf(0f) }
    LaunchedEffect(playing) { while (playing) { val l = Player.length(); pos = if (l > 0) Player.position().toFloat() / l else 0f; kotlinx.coroutines.delay(300) } ; pos = 0f }
    Box(Modifier.let { if (track != null) it.clickable { Player.toggle(track) } else it }) {
        if (track != null) androidx.compose.foundation.Canvas(Modifier.padding(top = 4.dp).size(46.dp).graphicsLayer { rotationZ = if (playing) spin.value else 0f; translationX = if (playing) -26.dp.toPx() else -16.dp.toPx() }) {
            val r = size.minDimension / 2
            drawCircle(Color(0xFF1E1A18), r)
            for (k in 1..4) drawCircle(Color(0x22FFFFFF), r * (.55f + k * .1f), style = androidx.compose.ui.graphics.drawscope.Stroke(1f))
            drawCircle(look.accent, r * .34f)
            drawCircle(Color(0xFFF1D9A0), r * .06f)
            drawLine(Color(0x55FFFFFF), center + Offset(r * .45f, -r * .45f), center + Offset(r * .7f, -r * .7f), 2f)
        }
        Box(Modifier.padding(top = 6.dp).widthIn(max = 170.dp).shadow(2.dp).background(Color(0xFFF1D9A0)).drawBehind {
            val r = 6.dp.toPx()
            drawCircle(Color(0x33000000), r, Offset(0f, size.height / 2)); drawCircle(Color(0x33000000), r, Offset(size.width, size.height / 2))
            drawLine(Color(0x55A07A32), Offset(26.dp.toPx(), 4.dp.toPx()), Offset(26.dp.toPx(), size.height - 4.dp.toPx()), 1.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4f, 4f)))
            if (playing) drawLine(look.accent, Offset(30.dp.toPx(), size.height - 3.dp.toPx()), Offset(30.dp.toPx() + (size.width - 40.dp.toPx()) * pos, size.height - 3.dp.toPx()), 2.dp.toPx())
        }.padding(start = 8.dp, end = 10.dp, top = 6.dp, bottom = 7.dp), contentAlignment = Alignment.CenterStart) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText(if (track == null) "♫" else if (playing) "■" else "▶", Modifier.width(24.dp), style = TextStyle(fontSize = 15.sp, color = look.accent))
                BasicText(title, style = TextStyle(fontFamily = Hand, fontSize = 13.sp, color = C.inkFix, lineHeight = 14.sp), maxLines = 3)
            }
        }
        Image(painterResource(Art.deco[0]), null, Modifier.align(Alignment.TopCenter).width(52.dp).height(14.dp).rotate(-4f), contentScale = ContentScale.FillBounds)
    }
}
