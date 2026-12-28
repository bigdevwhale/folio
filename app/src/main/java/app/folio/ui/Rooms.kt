package app.folio.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.folio.data.PageRow
import app.folio.domain.Kind
import app.folio.domain.L
import app.folio.domain.Marks
import app.folio.domain.Mood
import app.folio.domain.plural
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle as JTextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** A painted parchment ribbon with the room's name. */
@Composable
fun Banner(t: String, sub: String, dark: Boolean = false) {
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        // the ribbon's flat face is its upper middle: the text sits there, between the curled ends
        Box(Modifier.width(300.dp).height(86.dp), contentAlignment = Alignment.TopCenter) {
            Image(painterResource(Art.ui[10]), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            BasicText(t, Modifier.padding(top = 16.dp).width(170.dp), style = TextStyle(fontFamily = Serif, fontSize = 23.sp, color = Color(0xFF3A2614), textAlign = TextAlign.Center),
                maxLines = 1, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 23.sp))
        }
        BasicText(sub, Modifier.padding(horizontal = 16.dp), style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = if (dark) C.cream else C.ink2, textAlign = TextAlign.Center))
    }
}

private fun ru() = Locale.forLanguageTag(L("ru", "en"))

/* ============================== the ledger ============================== */

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LedgerScreen(app: App) {
    var q by rememberSaveable { mutableStateOf("") }
    var book by rememberSaveable { mutableStateOf<String?>(null) }
    var newest by rememberSaveable { mutableStateOf(true) }
    val sel = remember { mutableStateListOf<Long>() }
    var moving by remember { mutableStateOf(false) }
    val all = app.shelf.pages
    val inbox = all.count { it.inbox }
    val rows = all.filter { p -> (book == null || p.book == book || (book == "inbox" && p.inbox)) && (q.isBlank() || matches(p, q)) }
        .let { if (newest) it.sortedWith(compareByDescending<PageRow> { it.day }.thenByDescending { it.created }) else it.sortedWith(compareBy<PageRow> { it.day }.thenBy { it.created }) }
    val months = rows.groupBy { YearMonth.from(LocalDate.ofEpochDay(it.day)) }
    Box(Modifier.fillMaxSize().background(C.paper)) {
        Image(painterResource(Art.paper.getValue("ledger")), null, Modifier.fillMaxSize().alpha(.55f), contentScale = ContentScale.Crop)
        Veil()
        LazyColumn(Modifier.align(Alignment.TopCenter).widthIn(max = 800.dp).fillMaxSize().navigationBarsPadding().drawBehind { // the ledger's red margin rule
            drawLine(Color(0x66B0302A), Offset(58.dp.toPx(), 0f), Offset(58.dp.toPx(), size.height), 1.5.dp.toPx())
            drawLine(Color(0x33B0302A), Offset(61.dp.toPx(), 0f), Offset(61.dp.toPx(), size.height), 1.dp.toPx())
        }, contentPadding = PaddingValues(bottom = 120.dp)) {
            item {
                Banner(L("Опись", "Ledger"), L("${all.size} ${plural(all.size, "страница", "страницы", "страниц")} во всех книгах" + (if (inbox > 0) " · $inbox в черновой" else ""), "${all.size} pages in all books" + if (inbox > 0) " · $inbox in the rough book" else ""))
                InkStrip(all)
            }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Tab(L("Все", "All"), book == null) { book = null }
                    if (inbox > 0) Tab(L("В черновой · $inbox", "Rough · $inbox"), book == "inbox") { book = "inbox" }
                    app.shelf.books.forEach { b -> Tab(app.shelf.name(b.id), book == b.id, Color(b.cover ?: Kind.of(b.kind).cover)) { book = b.id } }
                }
                Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(Art.tool[8]), null, Modifier.size(24.dp))
                    Box(Modifier.weight(1f).padding(start = 6.dp)) {
                        if (q.isEmpty()) BasicText(L("найти в описи", "search the ledger"), style = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = C.ink2.copy(alpha = .6f)))
                        BasicTextField(q, { q = it }, Modifier.fillMaxWidth(), textStyle = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = C.ink), singleLine = true, cursorBrush = SolidColor(C.leather))
                    }
                    if (sel.isNotEmpty()) BasicText(L("снять выбор", "clear"), Modifier.clickable { sel.clear(); moving = false }.padding(horizontal = 8.dp), style = TextStyle(fontFamily = Hand, fontSize = 16.sp, color = C.leather))
                    BasicText(if (newest) L("↓ новые", "↓ newest") else L("↑ старые", "↑ oldest"), Modifier.clickable { newest = !newest }, style = TextStyle(fontFamily = Hand, fontSize = 16.sp, color = C.leather))
                }
                if (book == "inbox" && rows.isNotEmpty()) Column(Modifier.padding(start = 70.dp, end = 14.dp, top = 6.dp).fillMaxWidth().background(Color(0x1AB0302A), RoundedCornerShape(6.dp)).padding(10.dp)) {
                    BasicText(L("Это страницы, наспех брошенные в черновую книжку. Разложите их по книгам – или оставьте как есть.",
                        "Pages jotted into the rough book. Sort them into books – or leave them be."), style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.ink, lineHeight = 17.sp))
                    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        BasicText(L("выбрать все и переложить", "pick all and move"), Modifier.clickable { sel.clear(); sel.addAll(rows.map { it.id }); moving = true },
                            style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.leather, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline))
                        rows.map { it.book }.distinct().singleOrNull()?.let { rb ->
                            BasicText(L("пишу там насовсем", "I write there for good"), Modifier.clickable { app.run { keep(rb, true) }; book = null
                                app.toast(L("«${app.shelf.name(rb)}» больше не черновая – её страницы разбирать не нужно", "«${app.shelf.name(rb)}» is no longer a rough book"), Art.tool[6]) },
                                style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.leather, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline))
                        }
                    }
                }
                else if (sel.isEmpty()) BasicText(L("долгое нажатие на строку – выбрать несколько и переложить", "long-press rows to pick several and move them"),
                    Modifier.padding(start = 70.dp, top = 2.dp), style = TextStyle(fontFamily = Hand, fontSize = 13.sp, color = C.ink2.copy(alpha = .7f)))
            }
            months.forEach { (ym, ps) ->
                item(key = "m$ym") { MonthHead(ym, ps) }
                items(ps, key = { it.id }) { p ->
                    LedgerRow(app, p, q, p.id in sel, Modifier.combinedClickable(
                        onClick = { if (sel.isNotEmpty()) { if (p.id in sel) sel.remove(p.id) else sel.add(p.id) } else app.go(Screen.Book(p.book, p.id)) },
                        onLongClick = { if (p.id in sel) sel.remove(p.id) else sel.add(p.id) }))
                }
            }
            if (rows.isEmpty()) item { BasicText(L("Ни одной страницы под такой фильтр", "No pages match"), Modifier.fillMaxWidth().padding(30.dp), style = hand.copy(textAlign = TextAlign.Center)) }
        }
        if (sel.isNotEmpty()) {
            val picked = all.filter { it.id in sel }
            Column(Modifier.align(Alignment.BottomCenter).widthIn(max = 800.dp).navigationBarsPadding().padding(bottom = 96.dp, start = 12.dp, end = 12.dp).fillMaxWidth()
                .shadow(8.dp, RoundedCornerShape(10.dp)).background(C.wood2, RoundedCornerShape(10.dp)).border(1.dp, C.gold, RoundedCornerShape(10.dp)).padding(12.dp)) {
                if (moving) {
                    BasicText(L("Переложить в книгу:", "Move into the book:"), style = TextStyle(fontFamily = Hand, fontSize = 16.sp, color = C.goldText))
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        app.shelf.books.forEach { b ->
                            Column(Modifier.width(62.dp).clickable {
                                val ch = app.shelf.chaptersOf(b.id).firstOrNull()?.id ?: return@clickable
                                app.run { move(picked, b.id, ch) }; sel.clear(); moving = false
                                app.toast(L("${picked.size} ${plural(picked.size, "страница", "страницы", "страниц")} теперь у книги «${app.shelf.name(b.id)}»", "${picked.size} pages moved to «${app.shelf.name(b.id)}»"), Art.tool[10])
                            }, horizontalAlignment = Alignment.CenterHorizontally) {
                                BookArt(Kind.of(b.kind), 1, b.cover, Modifier.height(50.dp))
                                BasicText(app.shelf.name(b.id), style = TextStyle(fontFamily = Hand, fontSize = 13.sp, color = C.cream), maxLines = 1)
                            }
                        }
                    }
                } else Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicText(L("выбрано: ${sel.size}", "${sel.size} picked"), Modifier.weight(1f), style = TextStyle(fontFamily = Plate, fontSize = 16.sp, color = C.goldText))
                    BarAct(L("переложить", "move")) { moving = true }
                    BarAct(L("вырвать", "tear out")) {
                        app.run { picked.forEach { delete(it) } }; sel.clear()
                        app.toast(L("Страницы вырваны", "Pages torn out"), Art.ui[11])
                    }
                }
            }
        }
    }
}

@Composable
private fun BarAct(t: String, onClick: () -> Unit) {
    BasicText(t, Modifier.padding(start = 8.dp).background(C.leather, RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 5.dp),
        style = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = C.cream))
}

/** The ledger's ink account: every mood's share of the pages as a strip of ink. */
@Composable
private fun InkStrip(all: List<PageRow>) {
    if (all.isEmpty()) return
    val counts = Mood.entries.map { m -> m to all.count { it.mood == m.id } }.filter { it.second > 0 }.sortedByDescending { it.second }
    Column(Modifier.padding(start = 70.dp, end = 16.dp, top = 8.dp)) {
        Row(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp))) {
            counts.forEach { (m, n) -> Box(Modifier.weight(n.toFloat()).fillMaxHeight().background(Color(m.color))) }
        }
        Row(Modifier.padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            counts.take(3).forEach { (m, n) -> BasicText("${m.title} $n", style = TextStyle(fontFamily = Hand, fontSize = 13.sp, color = Color(m.color))) }
            if (counts.size > 3) BasicText(L("и ещё ${counts.size - 3}", "and ${counts.size - 3} more"), style = TextStyle(fontFamily = Hand, fontSize = 13.sp, color = C.ink2))
        }
    }
}

@Composable
private fun MonthHead(ym: YearMonth, ps: List<PageRow>) {
    val name = ym.month.getDisplayName(JTextStyle.FULL_STANDALONE, ru()).replaceFirstChar { it.uppercase() }
    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp, start = 14.dp, end = 14.dp), verticalAlignment = Alignment.Bottom) {
        BasicText(name, style = TextStyle(fontFamily = Serif, fontSize = 22.sp, color = C.leather))
        BasicText("  " + ym.year, style = TextStyle(fontFamily = Plate, fontSize = 15.sp, color = C.ink2))
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) { ps.take(12).forEach { p -> Blot(Color(Mood.of(p.mood).color), Modifier.size(12.dp), p.id.toInt()) } }
    }
    Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(2.dp).background(Color(0x667A5028)))
}

fun matches(p: PageRow, q: String): Boolean {
    val t = q.trim().lowercase()
    if (p.isSealed()) return p.title.lowercase().contains(t)
    return listOf(p.title, Marks.plain(p.text), p.place.orEmpty(), p.music.orEmpty(), p.people, p.tags).any { it.lowercase().contains(t) }
}

@Composable
private fun Tab(t: String, on: Boolean, spine: Color? = null, onClick: () -> Unit) {
    Row(Modifier.background(if (on) C.green else Color(0xFFD9C89F), RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        if (spine != null) Box(Modifier.padding(end = 5.dp).size(6.dp, 14.dp).background(spine, RoundedCornerShape(1.dp)))
        BasicText(t, style = TextStyle(fontFamily = Plate, fontSize = 14.sp, color = if (on) Color(0xFFF1E6CF) else Color(0xFF3A2A20)))
    }
}

@Composable
private fun LedgerRow(app: App, p: PageRow, q: String, picked: Boolean, click: Modifier) {
    val ch = app.shelf.chapters.firstOrNull { it.id == p.chapter }?.title.orEmpty()
    val b = app.shelf.book(p.book)
    val links = app.shelf.linksOf(p.id).size
    val d = LocalDate.ofEpochDay(p.day)
    Row(Modifier.fillMaxWidth().background(if (picked) Color(0x332F4A3A) else Color.Transparent).then(click).padding(start = 10.dp, end = 14.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.width(44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (picked) BasicText("✓", style = TextStyle(fontSize = 20.sp, color = C.green))
            else {
                BasicText("${d.dayOfMonth}", style = TextStyle(fontFamily = PtMono, fontSize = 17.sp, color = C.ink))
                BasicText(d.dayOfWeek.getDisplayName(JTextStyle.SHORT, ru()), style = TextStyle(fontFamily = PtMono, fontSize = 11.sp, color = C.ink2))
            }
        }
        Box(Modifier.padding(start = 10.dp, end = 8.dp).size(5.dp, 34.dp).background(Color(b?.cover ?: app.shelf.kind(p.book).cover), RoundedCornerShape(1.dp)))
        Column(Modifier.weight(1f)) {
            BasicText(p.title, style = TextStyle(fontFamily = Serif, fontSize = 17.sp, color = C.ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText(app.shelf.name(p.book) + " · " + ch, Modifier.weight(1f, false), style = TextStyle(fontFamily = Hand, fontSize = 13.sp, color = C.ink2), maxLines = 1, overflow = TextOverflow.Ellipsis)
                val marks = buildString {
                    if (p.shots.isNotEmpty() || p.drawing != null || p.gif != null) append("  ▣")
                    if (p.audio != null) append("  ♪")
                    if (links > 0) append("  ⌇$links")
                }
                if (marks.isNotEmpty()) BasicText(marks, style = TextStyle(fontFamily = Hand, fontSize = 13.sp, color = C.leather))
            }
            val words = if (q.isBlank() || p.isSealed()) "" else Marks.plain(p.text)
            if (q.isNotBlank() && words.lowercase().contains(q.lowercase())) {
                val i = words.lowercase().indexOf(q.lowercase())
                BasicText("…" + words.substring((i - 30).coerceAtLeast(0), (i + 60).coerceAtMost(words.length)) + "…", style = TextStyle(fontFamily = Text, fontSize = 13.sp, color = C.ink2), maxLines = 2)
            }
        }
        if (p.inbox) BasicText(L("В ЧЕРНОВОЙ\nКНИЖКЕ", "IN THE\nROUGH BOOK"), Modifier.rotate(-8f).border(1.5.dp, Color(0xCCB0302A), RoundedCornerShape(3.dp))
            .clickable { app.toast(L("Записано в черновую «${app.shelf.name(p.book)}». Переложите в книгу: долгое нажатие → «переложить». Или в «Полях страниц» черновой: «пишу здесь насовсем».",
                "Written in the rough book. Move it: long press → «move». Or keep the rough book for good in its page fields."), Art.tool[6]) }
            .padding(horizontal = 4.dp, vertical = 1.dp),
            style = TextStyle(fontFamily = Plate, fontSize = 8.sp, lineHeight = 9.sp, color = Color(0xCCB0302A), letterSpacing = .8.sp, textAlign = TextAlign.Center))
        Blot(Color(Mood.of(p.mood).color), Modifier.padding(start = 6.dp).size(24.dp, 22.dp), p.id.toInt())
    }
    Box(Modifier.fillMaxWidth().padding(start = 58.dp).height(1.dp).background(Color(0x337A5028)))
}

/* ============================== spells ============================== */

data class Rune(val k: String, val v: String) {
    fun fits(p: PageRow) = when (k) { "person" -> v in p.peopleList; "tag" -> v in p.tagList; "place" -> p.place == v; "mood" -> p.mood == v; else -> false }
    val label get() = if (k == "mood") Mood.of(v).title else v
    val kicker get() = when (k) { "person" -> L("кто", "who"); "mood" -> L("чернила", "ink"); "tag" -> L("слово", "word"); else -> L("где", "where") }
    val code get() = "$k:$v"
    companion object { fun of(code: String) = Rune(code.substringBefore(':'), code.substringAfter(':')) }
}

private const val GLYPHS = "ᚠᚢᚦᚨᚱᚲᚷᚹᚺᚾᛁᛃ"
private val GOLD = Color(0xFFF6DDA0)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpellsScreen(app: App) {
    val runes = remember { mutableStateListOf<Rune>() }
    var tab by rememberSaveable { mutableStateOf("person") }
    var whisper by rememberSaveable { mutableStateOf("") }
    var cast by remember { mutableStateOf<List<PageRow>?>(null) }
    var castName by remember { mutableStateOf("") }
    val spin = remember { Animatable(0f) }
    val flash = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    val ps = app.shelf.pages
    fun match() = ps.filter { p -> runes.all { it.fits(p) } && (whisper.isBlank() || matches(p, whisper)) }
    val n = if (runes.isEmpty() && whisper.isBlank()) null else match().size
    fun doCast() {
        if (runes.isEmpty() && whisper.isBlank()) { app.toast(L("Положите в круг хотя бы одно слово или шепните", "Lay at least one word in the circle, or whisper"), Art.tool[12]); return }
        scope.launch {
            launch { spin.snapTo(0f); spin.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }
            flash.snapTo(0f); flash.animateTo(1f, tween(700)); flash.animateTo(0f, tween(500))
            castName = (runes.map { it.label } + listOfNotNull(whisper.takeIf { it.isNotBlank() }?.let { "«$it»" })).joinToString(" + ")
            cast = match().sortedByDescending { it.day }
            delay(80); list.animateScrollToItem(4)
        }
    }
    LaunchedEffect(runes.toList(), whisper) { cast = null }
    val options: List<Rune> = when (tab) {
        "person" -> ps.flatMap { it.peopleList }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { Rune("person", it.key) }
        "mood" -> Mood.entries.map { Rune("mood", it.id) }
        "tag" -> app.shelf.learned.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).map { Rune("tag", it.key) }
        "place" -> ps.mapNotNull { it.place }.distinct().map { Rune("place", it) }
        else -> emptyList()
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF14101C))) {
        Image(painterResource(Art.night), null, Modifier.fillMaxSize().alpha(.6f), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC0E0A14)), startY = 600f)))
        LazyColumn(Modifier.align(Alignment.TopCenter).widthIn(max = 760.dp).fillMaxSize().navigationBarsPadding(), list, contentPadding = PaddingValues(bottom = 120.dp)) {
            item { Banner(L("Заклинания", "Spells"), L("Положите слова в круг – книги отдадут все страницы, где они встречаются вместе", "Lay words in the circle – the books give up every page where they meet"), dark = true) }
            item { Circle(runes, n, spin.value, flash.value, { runes.remove(it) }) { doCast() } }
            item {
                Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().border(1.dp, Color(0x55D8B56A), RoundedCornerShape(20.dp)).padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    BasicText("✦", style = TextStyle(fontSize = 15.sp, color = C.gold))
                    Box(Modifier.weight(1f).padding(start = 8.dp)) {
                        if (whisper.isEmpty()) BasicText(L("или шепните слово из текста…", "or whisper a word from the text…"), style = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = Color(0x99F3E7CF)))
                        BasicTextField(whisper, { whisper = it }, Modifier.fillMaxWidth(), textStyle = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = C.cream), singleLine = true,
                            cursorBrush = SolidColor(C.gold), keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { doCast() }))
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("person" to L("Люди", "People"), "mood" to L("Чернила", "Inks"), "tag" to L("Слова", "Words"), "place" to L("Места", "Places"), "grim" to L("Гримуар", "Grimoire")).forEach { (k, t) ->
                        BasicText(t.uppercase(), Modifier.background(if (tab == k) Color(0xFF6A2C27) else Color(0x33FFFFFF), RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                            .border(1.dp, if (tab == k) C.gold else Color.Transparent, RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp)).clickable { tab = k }.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = TextStyle(fontFamily = Plate, fontSize = 13.sp, color = GOLD, letterSpacing = .5.sp))
                    }
                }
                if (tab == "grim") Grimoire(app, ps) { rs -> runes.clear(); runes.addAll(rs); doCast() }
                else FlowRow(Modifier.padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { r ->
                        val on = r in runes
                        val c = ps.count { r.fits(it) }
                        val learned = r.k == "tag" && (app.shelf.learned[r.v] ?: 0) >= 2
                        Row(Modifier.alpha(if (c == 0) .4f else 1f).background(if (on) Color(0xFF6A2C27) else Color(0x402A2040), RoundedCornerShape(16.dp))
                            .border(1.dp, if (learned || on) C.gold else Color(0x66D8B56A), RoundedCornerShape(16.dp))
                            .clickable { if (on) runes.remove(r) else if (runes.size < 4) runes.add(r) else app.toast(L("В круге четыре места – уберите одно слово тапом", "Four places in the circle – tap one to remove it"), Art.tool[12]) }
                            .padding(horizontal = 12.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (r.k == "mood") Blot(Color(Mood.of(r.v).color), Modifier.padding(end = 5.dp).size(14.dp), r.v.length)
                            BasicText(r.label, style = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = if (learned) Color(0xFFFFE2A0) else GOLD))
                            BasicText(" $c", style = TextStyle(fontFamily = Plate, fontSize = 11.sp, color = Color(0x99F6DDA0)))
                        }
                    }
                }
                if (tab == "tag") BasicText(L("золотые – выученные слова: они есть на двух страницах и больше", "golden ones are learned words: on two pages or more"),
                    Modifier.padding(horizontal = 16.dp, vertical = 6.dp), style = TextStyle(fontFamily = Hand, fontSize = 13.sp, color = Color(0x99F3E7CF)))
                if (runes.isEmpty() && tab != "grim") Examples(app, ps) { rs -> runes.clear(); runes.addAll(rs) }
            }
            cast?.let { res -> item { Collection(app, castName, res, runes.toList()) } }
        }
    }
}

/** The circle: dashed rings of runes that turn, four seats for words and the seal in the middle. */
@Composable
private fun Circle(runes: List<Rune>, n: Int?, spin: Float, flash: Float, remove: (Rune) -> Unit, cast: () -> Unit) {
    val inf = rememberInfiniteTransition(label = "circle")
    val turn by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(60000, easing = LinearEasing)), label = "turn")
    val pulse by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "pulse")
    val t by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(7000, easing = LinearEasing)), label = "motes")
    val measurer = rememberTextMeasurer()
    val lit = runes.isNotEmpty()
    Box(Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(290.dp)) {
            val c = center; val r = size.minDimension / 2 * .82f
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFC870).copy(alpha = (.10f + .12f * (if (lit) pulse else 0f) + .5f * flash).coerceAtMost(1f)), Color.Transparent), c, r * 1.25f), r * 1.25f, c)
            rotate(turn + spin * 540f, c) {
                drawCircle(Color(0x8CD8B56A), r, c, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 7.dp.toPx()))))
                for (i in 0 until 24) {
                    val a = i * PI / 12
                    val g = measurer.measure(GLYPHS[i % 12].toString(), TextStyle(fontSize = 11.sp, color = Color(0x99D8B56A)))
                    drawText(g, topLeft = Offset(c.x + (r - 11.dp.toPx()) * cos(a).toFloat() - g.size.width / 2, c.y + (r - 11.dp.toPx()) * sin(a).toFloat() - g.size.height / 2))
                }
            }
            rotate(-turn * 1.5f - spin * 300f, c) { drawCircle(Color(0x4DD8B56A), r * .78f, c, style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14.dp.toPx(), 5.dp.toPx(), 2.dp.toPx(), 5.dp.toPx())))) }
            runes.indices.forEach { i ->
                val a = -PI / 2 + i * PI / 2
                drawLine(Color(0xFFFFCD78).copy(alpha = .45f + .3f * pulse), c, Offset(c.x + r * cos(a).toFloat(), c.y + r * sin(a).toFloat()), 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 5.dp.toPx()), -pulse * 14.dp.toPx()))
            }
            for (k in 0 until 14) {
                val ph = (t + k / 14f) % 1f
                val x = c.x + sin(k * 2.4f + ph * 6f) * r * .9f
                val y = c.y + r * .9f - ph * r * 1.8f
                drawCircle(Color(0xFFFFE2A0).copy(alpha = (sin(ph * PI).toFloat() * (if (lit) .8f else .35f)).coerceIn(0f, 1f)), (1.2f + (k % 3)).dp.toPx(), Offset(x, y))
            }
        }
        listOf(0 to -1, 1 to 0, 0 to 1, -1 to 0).forEachIndexed { i, (dx, dy) ->
            val rn = runes.getOrNull(i)
            Box(Modifier.offset((dx * 119).dp, (dy * 119).dp).size(74.dp).scale(if (rn != null) 1f + .04f * pulse else 1f)
                .shadow(if (rn != null) 10.dp else 0.dp, CircleShape, ambientColor = Color(0xFFFFC870), spotColor = Color(0xFFFFC870))
                .background(if (rn != null) Brush.radialGradient(listOf(Color(0xFF7A2E22), Color(0xFF3A1410))) else Brush.radialGradient(listOf(Color(0x66000000), Color(0x33000000))), CircleShape)
                .border(1.dp, if (rn != null) C.gold else Color(0x88D8B56A), CircleShape).clickable(enabled = rn != null) { rn?.let(remove) }, contentAlignment = Alignment.Center) {
                if (rn == null) BasicText("ᚠᚱᛟᛉ"[i].toString(), style = TextStyle(fontSize = 22.sp, color = Color(0x99D8B56A)))
                else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    BasicText(rn.kicker.uppercase(), style = TextStyle(fontFamily = Plate, fontSize = 9.sp, letterSpacing = 1.sp, color = Color(0xB3F6DDA0)))
                    BasicText(rn.label, style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = GOLD, textAlign = TextAlign.Center, lineHeight = 14.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        val ready = (n ?: 0) > 0
        Column(Modifier.size(110.dp).scale(if (ready) 1f + .05f * pulse else 1f).shadow(14.dp, CircleShape, ambientColor = Color(0xFFFFB050), spotColor = Color(0xFFFFB050))
            .background(Brush.radialGradient(listOf(Color(0xFF9A4232), Color(0xFF4A1510))), CircleShape)
            .border(2.dp, if (ready) Color(0xFFFFD98A) else C.gold2, CircleShape).clickable(onClick = cast), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            BasicText(L("Произнести", "Cast"), style = TextStyle(fontFamily = Serif, fontSize = 16.sp, color = GOLD))
            BasicText(when (n) { null -> L("выберите слова", "pick words"); 0 -> L("никто не отзовётся", "no one answers"); else -> "$n " + plural(n, L("страница", "page"), L("страницы", "pages"), L("страниц", "pages")) },
                Modifier.padding(horizontal = 6.dp), style = TextStyle(fontFamily = Hand, fontSize = 12.sp, color = Color(0xCCF6DDA0), textAlign = TextAlign.Center))
        }
        if (flash > 0f) Box(Modifier.size(300.dp).alpha(flash * .5f).background(Brush.radialGradient(listOf(Color(0xFFFFF0C0), Color.Transparent)), CircleShape))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Examples(app: App, ps: List<PageRow>, pick: (List<Rune>) -> Unit) {
    val p0 = ps.flatMap { it.peopleList }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
    val pl0 = ps.mapNotNull { it.place }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
    val t0 = app.shelf.learned.maxByOrNull { it.value }?.key
    val ex = listOfNotNull(
        p0?.let { listOf(Rune("person", it), Rune("mood", "joy")) to "$it + ${Mood.JOY.title}" },
        pl0?.let { listOf(Rune("place", it)) to L("всё, что было: $it", "all that was: $it") },
        t0?.let { listOf(Rune("tag", it), Rune("mood", "calm")) to "$it + ${Mood.CALM.title}" },
    )
    if (ex.isEmpty()) return
    FlowRow(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BasicText(L("или возьмите готовое:", "or take a ready one:"), Modifier.padding(top = 5.dp), style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = Color(0x99F3E7CF)))
        ex.forEach { (rs, t) ->
            BasicText(t, Modifier.border(1.dp, Color(0x88D8B56A), RoundedCornerShape(14.dp)).clickable { pick(rs) }.padding(horizontal = 10.dp, vertical = 4.dp),
                style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = GOLD, fontStyle = FontStyle.Italic))
        }
    }
}

/** Saved spells, plus two that are always there. */
@Composable
private fun Grimoire(app: App, ps: List<PageRow>, cast: (List<Rune>) -> Unit) {
    Column(Modifier.padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (app.profile.spells.isEmpty()) BasicText(L("Тут будут ваши заклинания. Произнесите любое и нажмите «Запомнить».", "Your spells will live here. Cast one and press «Remember»."),
            style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = Color(0xCCF3E7CF)))
        app.profile.spells.forEachIndexed { i, (name, codes) ->
            val rs = codes.map { Rune.of(it) }
            SpellLine(name, rs.joinToString(" + ") { it.label }, "${ps.count { p -> rs.all { it.fits(p) } }}", { cast(rs) }) {
                app.run { setProfile { it.copy(spells = it.spells.filterIndexed { j, _ -> j != i }) } }
            }
        }
        SpellLine(L("✦ Год назад", "✦ A year ago"), L("страница из прошлого года", "a page from a year ago"), null, {
            val old = ps.filter { it.day <= LocalDate.now().toEpochDay() - 300 }.randomOrNull()
            if (old != null) app.go(Screen.Book(old.book, old.id)) else app.toast(L("Книгам ещё нет года", "The books are not a year old yet"), Art.tool[12])
        })
        SpellLine(L("✦ Карта мест", "✦ The map of places"), L("все точки, которые вы поставили на страницах", "every point put on your pages"), "${ps.count { it.hasPoint }}", { app.go(Screen.Map()) })
        SpellLine(L("✦ Наугад", "✦ At random"), L("любая страница из любой книги", "any page from any book"), null, { ps.randomOrNull()?.let { app.go(Screen.Book(it.book, it.id)) } })
    }
}

@Composable
private fun SpellLine(name: String, runes: String, n: String?, cast: () -> Unit, forget: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(Color(0x664A1E18), Color(0x222A2040))), RoundedCornerShape(6.dp))
        .border(1.dp, Color(0x66D8B56A), RoundedCornerShape(6.dp)).clickable(onClick = cast).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            BasicText(name, style = TextStyle(fontFamily = Serif, fontSize = 17.sp, color = GOLD))
            BasicText(runes, style = TextStyle(fontFamily = Hand, fontSize = 13.sp, color = Color(0xB3F3E7CF)))
        }
        n?.let { BasicText(it, style = TextStyle(fontFamily = Plate, fontSize = 18.sp, color = Color(0xFFFFE2A0))) }
        forget?.let { BasicText("  ✕", Modifier.clickable(onClick = it), style = TextStyle(fontSize = 14.sp, color = Color(0x88F3E7CF))) }
    }
}

/** What the spell brought: the pages fanned out, and a way to keep the spell. */
@Composable
private fun Collection(app: App, name: String, res: List<PageRow>, runes: List<Rune>) {
    Column(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        BasicText(L("Сборник", "A gathering"), style = TextStyle(fontFamily = Serif, fontSize = 24.sp, color = GOLD))
        val books = res.map { it.book }.distinct().size
        BasicText("$name · " + if (res.isEmpty()) L("ни одна книга не откликнулась", "no book answered")
            else L("${res.size} ${plural(res.size, "страница", "страницы", "страниц")} из $books ${plural(books, "книги", "книг", "книг")}", "${res.size} pages from $books books"),
            Modifier.padding(horizontal = 16.dp), style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = Color(0xCCF3E7CF), textAlign = TextAlign.Center))
        if (res.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 18.dp), horizontalArrangement = Arrangement.spacedBy((-22).dp)) {
                res.forEachIndexed { i, p -> MiniPage(app, p, if (i % 2 == 0) -4f else 3.5f) }
            }
            BasicText(L("Страницы никуда не переезжают – сборник лишь собирает их вместе.", "Pages stay where they are – a gathering only brings them together."),
                Modifier.padding(horizontal = 20.dp), style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = Color(0x99F3E7CF), textAlign = TextAlign.Center))
            val saved = app.profile.spells.any { it.second == runes.map { r -> r.code } }
            if (runes.isNotEmpty() && !saved) BasicText(L("✦ Запомнить заклинание", "✦ Remember the spell"),
                Modifier.padding(top = 12.dp).border(1.dp, C.gold, RoundedCornerShape(18.dp)).clickable {
                    app.run { setProfile { it.copy(spells = it.spells + (name to runes.map { r -> r.code })) } }
                    app.toast(L("Заклинание записано в гримуар", "The spell is written into the grimoire"), Art.tool[12])
                }.padding(horizontal = 18.dp, vertical = 8.dp), style = TextStyle(fontFamily = Serif, fontSize = 17.sp, color = GOLD))
        }
    }
}

@Composable
private fun MiniPage(app: App, p: PageRow, tilt: Float) {
    val kind = app.shelf.kind(p.book); val look = bookLook(app.shelf.book(p.book), kind)
    Box(Modifier.width(150.dp).height(200.dp).rotate(tilt).shadow(8.dp, RoundedCornerShape(2.dp)).clip(RoundedCornerShape(2.dp)).clickable { app.go(Screen.Book(p.book, p.id)) }) {
        Image(painterResource(paperOf(app.shelf.book(p.book), kind)), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Veil()
        Column(Modifier.padding(10.dp)) {
            BasicText(app.shelf.name(p.book).uppercase(), style = TextStyle(fontFamily = Plate, fontSize = 9.sp, letterSpacing = 1.sp, color = look.accent))
            BasicText(p.title, style = TextStyle(fontFamily = look.title, fontSize = 17.sp, color = C.ink, lineHeight = 18.sp), maxLines = 2)
            BasicText(Marks.plain(p.text).replace("[[", "«").replace("]]", "»"), Modifier.padding(top = 4.dp).weight(1f),
                style = TextStyle(fontFamily = look.body, fontSize = 11.sp, color = C.ink2, lineHeight = 14.sp), overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Blot(Color(Mood.of(p.mood).color), Modifier.size(14.dp), p.id.toInt())
                BasicText(" " + LocalDate.ofEpochDay(p.day).let { "%02d.%02d.%02d".format(it.dayOfMonth, it.monthValue, it.year % 100) }, style = TextStyle(fontFamily = Hand, fontSize = 11.sp, color = C.ink2))
            }
        }
    }
}

/* ============================== ex libris ============================== */

private class Plate1(val t: String, val d: String, val cur: Int, val goal: Int, val img: Int) { val ok get() = cur >= goal }

@Composable
fun PlatesScreen(app: App) {
    val ps = app.shelf.pages
    val v = Art.vignette
    val plates = listOf(
        Plate1(L("Первый лист", "The first leaf"), L("первая страница в книге", "a first page in a book"), ps.size, 1, v[18]),
        Plate1(L("Пятнадцать страниц", "Fifteen pages"), L("и это только начало", "and it's only the start"), ps.size, 15, v[13]),
        Plate1(L("Сшиватель", "The stitcher"), L("пять нитей между страницами", "five threads between pages"), app.shelf.threads.size, 5, v[20]),
        Plate1(L("Все чернила", "Every ink"), L("писать всеми восемью настроениями", "write in all eight moods"), ps.map { it.mood }.distinct().size, 8, v[9]),
        Plate1(L("Штемпели", "Postmarks"), L("пять разных мест", "five different places"), ps.mapNotNull { it.place }.distinct().size, 5, v[22]),
        Plate1(L("Вклейщик", "The paster"), L("десять фото, рисунков, голосов и гифок", "ten photos, drawings, voices and gifs"), ps.count { it.photo != null || it.gif != null || it.audio != null || it.drawing != null }, 10, v[14]),
        Plate1(L("Заклинатель", "The spellcaster"), L("три заклинания в гримуаре", "three spells in the grimoire"), app.profile.spells.size, 3, v[21]),
        Plate1(L("Семья на полке", "A family on the shelf"), L("шесть живых книг", "six living books"), app.shelf.books.size, 6, v[12]),
        Plate1(L("Тридцать дней", "Thirty days"), L("страницы за тридцать разных дней", "pages on thirty different days"), ps.map { it.day }.distinct().size, 30, v[16]),
        Plate1(L("Сотня", "A hundred"), L("сто страниц", "a hundred pages"), ps.size, 100, v[19]),
    )
    val got = plates.count { it.ok }
    val days = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.of(LocalDate.now().year, 12, 31))
    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF4A1E18), Color(0xFF2A1410))))) {
        Image(painterResource(Art.endpaper[0]), null, Modifier.fillMaxSize().alpha(.12f), contentScale = ContentScale.Crop)
        val columns = if (maxWidth >= 600.dp) GridCells.Adaptive(180.dp) else GridCells.Fixed(2)
        LazyVerticalGrid(columns, Modifier.align(Alignment.TopCenter).widthIn(max = 1180.dp).fillMaxSize().navigationBarsPadding(), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 120.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Banner(L("Экслибрисы", "Ex libris"), L("Наклейки на форзаце – за то, как вы ведёте книги", "Bookplates – for the way you keep your books"), dark = true)
                    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        BasicText(L("наклеено ", "pasted "), style = TextStyle(fontFamily = Hand, fontSize = 16.sp, color = C.goldText))
                        BasicText("$got", style = TextStyle(fontFamily = Serif, fontSize = 26.sp, color = Color(0xFFFFE2A0)))
                        BasicText(L(" из ${plates.size}", " of ${plates.size}"), style = TextStyle(fontFamily = Hand, fontSize = 16.sp, color = C.goldText))
                    }
                }
            }
            items(plates.size) { i -> PlateView(app, plates[i], i) }
            item(span = { GridItemSpan(maxLineSpan) }) { Yearbook(app, days) }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.padding(top = 10.dp)) {
                    BasicText(L("Переплётная", "The bindery"), style = TextStyle(fontFamily = Serif, fontSize = 26.sp, color = C.cream))
                    BasicText(L("новые живые книги – за 120 капель, можно несколько одного вида · у вас ${app.profile.ink}", "new living books for 120 drops, several of a kind too · you have ${app.profile.ink}"),
                        style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = Color(0xFFD9C8A8)))
                }
            }
            items(Kind.entries.size) { i -> BindCard(app, Kind.entries[i]) }
        }
    }
}

@Composable
private fun PlateView(app: App, p: Plate1, i: Int) {
    val tilt = if (p.ok) listOf(-1.6f, 1.2f, -.6f, 1.8f)[i % 4] else 0f
    Column(Modifier.aspectRatio(.8f).rotate(tilt).then(
        if (p.ok) Modifier.shadow(6.dp, RoundedCornerShape(2.dp)).background(Color(0xFFF6EEDC), RoundedCornerShape(2.dp)).padding(5.dp).border(2.5.dp, Color(0xFF3F6B52)).padding(3.dp).border(.8.dp, Color(0xFF3F6B52))
        else Modifier.drawBehind { drawRoundRect(Color(0x66D8B56A), style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))), cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())) }.background(Color(0x14FFFFFF))
    ).clickable {
        app.toast(if (p.ok) "«${p.t}» – ${p.d}" else L("«${p.t}»: ${p.d}. Сейчас ${p.cur.coerceAtMost(p.goal)} из ${p.goal}", "«${p.t}»: ${p.d}. Now ${p.cur.coerceAtMost(p.goal)} of ${p.goal}"), p.img)
    }.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        BasicText("EX LIBRIS", style = TextStyle(fontFamily = Plate, fontSize = 10.sp, letterSpacing = 2.sp, color = if (p.ok) Color(0xFF3F6B52) else Color(0x99ECD394)))
        Image(painterResource(p.img), null, Modifier.weight(1f).fillMaxWidth().padding(6.dp).alpha(if (p.ok) 1f else .22f),
            colorFilter = if (p.ok) null else ColorFilter.tint(Color(0xFFD8B56A), androidx.compose.ui.graphics.BlendMode.SrcIn))
        BasicText(p.t, style = TextStyle(fontFamily = Serif, fontSize = 16.sp, color = if (p.ok) C.inkFix else C.cream.copy(alpha = .7f), textAlign = TextAlign.Center), maxLines = 2)
        if (p.ok) BasicText(p.d, style = TextStyle(fontFamily = Hand, fontSize = 12.sp, color = C.ink2Fix, textAlign = TextAlign.Center), maxLines = 2)
        else {
            Box(Modifier.padding(top = 4.dp).fillMaxWidth(.8f).height(4.dp).background(Color(0x33FFFFFF), RoundedCornerShape(2.dp))) {
                Box(Modifier.fillMaxWidth((p.cur.toFloat() / p.goal).coerceIn(0f, 1f)).fillMaxHeight().background(C.gold, RoundedCornerShape(2.dp)))
            }
            BasicText("${p.cur.coerceAtMost(p.goal)} / ${p.goal}", style = TextStyle(fontFamily = Plate, fontSize = 11.sp, color = C.goldText))
        }
    }
}

@Composable
private fun Yearbook(app: App, days: Long) {
    val year = LocalDate.now().year
    val thisYear = app.shelf.pages.filter { LocalDate.ofEpochDay(it.day).year == year }
    val places = thisYear.mapNotNull { it.place }.distinct().size
    Row(Modifier.padding(top = 8.dp).fillMaxWidth().background(Brush.horizontalGradient(listOf(Color(0xFF5A221D), Color(0xFF3A1612))), RoundedCornerShape(3.dp))
        .border(1.dp, C.gold2, RoundedCornerShape(3.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.width(70.dp).border(1.dp, Color(0x88D8B56A), RoundedCornerShape(2.dp)).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText("$days", style = TextStyle(fontFamily = Serif, fontSize = 36.sp, color = Color(0xFFFFE2A0), lineHeight = 36.sp))
            BasicText(plural(days.toInt(), L("день", "day"), L("дня", "days"), L("дней", "days")), style = TextStyle(fontFamily = Hand, fontSize = 13.sp, color = C.goldText))
        }
        Column(Modifier.padding(start = 14.dp)) {
            BasicText(L("Летопись $year", "Chronicle $year"), style = TextStyle(fontFamily = Serif, fontSize = 20.sp, color = C.cream))
            BasicText(L("31 декабря книги переплетут годовой том: лучшие страницы, виньетки года и карту нитей.", "On 31 December the books bind the year's volume: its best pages, vignettes and the map of threads."),
                style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = Color(0xFFD9C8A8)))
            BasicText(L("в томе уже ${thisYear.size} ${plural(thisYear.size, "страница", "страницы", "страниц")} · $places ${plural(places, "место", "места", "мест")}", "${thisYear.size} pages so far · $places places"),
                Modifier.padding(top = 4.dp), style = TextStyle(fontFamily = Plate, fontSize = 12.sp, color = C.goldText, letterSpacing = .5.sp))
        }
    }
}

@Composable
private fun BindCard(app: App, k: Kind) {
    val have = app.shelf.books.count { it.kind == k.id }
    val inf = rememberInfiniteTransition(label = "bk")
    val b by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(3600 + k.ordinal * 300), RepeatMode.Reverse), label = "b")
    Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0x14000000))), RoundedCornerShape(4.dp))
        .border(1.dp, Color(0x55D8B56A), RoundedCornerShape(4.dp)).clickable { app.sheet(Sheet.Bind(k.id)) }.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        BookArt(k, 1, null, Modifier.height(96.dp).scale(1f + .015f * b, 1f + .025f * b))
        BasicText(k.title, style = TextStyle(fontFamily = Serif, fontSize = 18.sp, color = C.cream))
        BasicText(k.short.uppercase(), style = TextStyle(fontFamily = Plate, fontSize = 11.sp, letterSpacing = 1.sp, color = C.goldText))
        BasicText(k.character, Modifier.padding(vertical = 4.dp), style = TextStyle(fontFamily = Hand, fontSize = 13.sp, color = Color(0xFFD9C8A8), textAlign = TextAlign.Center, lineHeight = 14.sp), maxLines = 3)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.background(Color(0x66000000), RoundedCornerShape(12.dp)).border(1.dp, C.gold2, RoundedCornerShape(12.dp)).padding(horizontal = 8.dp, vertical = 2.dp)) {
            Image(painterResource(Art.tool[7]), null, Modifier.size(18.dp))
            BasicText(" 120", style = TextStyle(fontFamily = Plate, fontSize = 14.sp, color = Color(0xFFFFE2A0)))
        }
        BasicText(if (have > 0) L("на полках: $have", "on the shelves: $have") else L("ещё нет", "none yet"), Modifier.padding(top = 3.dp), style = TextStyle(fontFamily = Hand, fontSize = 12.sp, color = Color(0x99F3E7CF)))
    }
}
