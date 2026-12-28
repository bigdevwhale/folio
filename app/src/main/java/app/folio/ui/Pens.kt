package app.folio.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.folio.domain.Ink
import app.folio.domain.L
import app.folio.domain.Marked
import app.folio.domain.Marks
import app.folio.domain.Pen

/** The text being written: what the field shows, the marks on it, and the pens that are down and mark whatever is typed. */
@Stable
class PageText(raw: String) {
    var value by mutableStateOf(TextFieldValue(""))
        private set
    var inks by mutableStateOf(emptyList<Ink>())
        private set
    var down by mutableStateOf(emptySet<Pen>())
        private set

    init { put(raw) }

    /** As it is stored: the signs around the words. */
    val raw get() = Marks.store(Marked(value.text, inks))

    fun put(raw: String) {
        val m = Marks.parse(raw)
        // the cursor waits at the beginning, or the first touch would scroll the sheet away to the end
        value = TextFieldValue(m.text); inks = m.inks; down = emptySet()
    }

    fun type(new: TextFieldValue) {
        val old = value.text; val now = new.text
        if (now == old) { value = new; return }
        // what stands behind the cursor didn't change; the rest is found from the beginning
        var tail = 0
        val maxTail = minOf(now.length - new.selection.max, old.length)
        while (tail < maxTail && old[old.length - 1 - tail] == now[now.length - 1 - tail]) tail++
        var a = 0
        while (a < minOf(old.length, now.length) - tail && old[a] == now[a]) a++
        val end = now.length - tail
        var marks = Marks.shift(inks, a, old.length - tail, end)
        if (end > a) down.forEach { marks = Marks.lay(marks, a, end, it) }
        // signs typed or pasted by hand turn into marks at once
        val (m, at) = Marks.lift(now)
        if (m.inks.isEmpty()) { value = new; inks = marks; return }
        marks = marks.map { Ink(at(it.start), at(it.end), it.pen) }
        m.inks.forEach { marks = Marks.lay(marks, it.start, it.end, it.pen) }
        value = TextFieldValue(m.text, TextRange(at(new.selection.start), at(new.selection.end))); inks = marks
    }

    /** What a pen would mark now: the chosen words, or the word at the cursor. */
    fun target(): IntRange? {
        val s = value.selection; val t = value.text
        if (s.collapsed) return Marks.word(t, s.start)
        var a = s.min; var b = s.max
        while (a < b && t[a].isWhitespace()) a++
        while (b > a && t[b - 1].isWhitespace()) b--
        return if (b > a) a until b else null
    }

    fun on(pen: Pen) = pen in down || target()?.let { Marks.covers(inks, it.first, it.last + 1, pen) } == true

    fun use(pen: Pen) {
        val t = if (pen in down) null else target()
        if (t != null) { inks = Marks.toggle(inks, t.first, t.last + 1, pen); down = emptySet(); return }
        // nothing under the pen: it stays down and marks the next words, until lifted
        down = if (pen in down) down - pen else if (pen.color != null) down.filter { it.color == null }.toSet() + pen else down + pen
    }

    fun wipe() { target()?.let { inks = Marks.wipe(inks, it.first, it.last + 1) }; down = emptySet() }
}

/** The see-through colour of a marker on the page. */
fun washOf(pen: Pen) = Color(pen.color ?: 0L).copy(alpha = if (C.dark) .34f else .55f)

/** Lines under and through the words; a word with both gets both. */
private fun AnnotatedString.Builder.lines(inks: List<Ink>) {
    val u = inks.filter { it.pen == Pen.UNDER }; val s = inks.filter { it.pen == Pen.STRIKE }
    u.forEach { addStyle(SpanStyle(textDecoration = TextDecoration.Underline), it.start, it.end) }
    s.forEach { addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), it.start, it.end) }
    u.forEach { a -> s.forEach { b ->
        val from = maxOf(a.start, b.start); val to = minOf(a.end, b.end)
        if (to > from) addStyle(SpanStyle(textDecoration = TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))), from, to)
    } }
}

/** Shows the marks and the red [[links]] while writing; the text itself is untouched. */
fun marksLive(inks: List<Ink>) = VisualTransformation { t ->
    val n = t.text.length
    val a = buildAnnotatedString {
        append(t.text)
        val fit = inks.map { it.copy(start = it.start.coerceAtMost(n), end = it.end.coerceAtMost(n)) }.filter { it.end > it.start }
        fit.filter { it.pen.color != null }.forEach { addStyle(SpanStyle(background = washOf(it.pen)), it.start, it.end) }
        THREAD.findAll(t.text).forEach { m -> addStyle(SpanStyle(color = Color(0xFFA8322A), textDecoration = TextDecoration.Underline), m.range.first, m.range.last + 1) }
        lines(fit)
    }
    TransformedText(a, OffsetMapping.Identity)
}

private val THREAD = Regex("\\[\\[(.+?)]]", RegexOption.DOT_MATCHES_ALL)
private const val STROKE = "marker"

/** Page text to read: marks become marker strokes (drawn by [strokes]) and lines, [[Title]] – a thread to another page. */
fun markup(raw: String, link: Color): AnnotatedString {
    val m = Marks.parse(raw)
    val ties = THREAD.findAll(m.text).map { it.range }.toList()
    // the double brackets go away, the marks move to where their words are now
    fun at(i: Int) = i - ties.sumOf { r -> (i - r.first).coerceIn(0, 2) + (i - (r.last - 1)).coerceIn(0, 2) }
    return buildAnnotatedString {
        var from = 0
        ties.forEach { r ->
            append(m.text, from, r.first)
            val a = length; append(m.text, r.first + 2, r.last - 1)
            addStyle(SpanStyle(color = link, textDecoration = TextDecoration.Underline), a, length)
            from = r.last + 1
        }
        append(m.text, from, m.text.length)
        val inks = m.inks.map { Ink(at(it.start), at(it.end), it.pen) }.filter { it.end > it.start }
        inks.filter { it.pen.color != null }.forEach { addStringAnnotation(STROKE, it.pen.name, it.start, it.end) }
        lines(inks)
    }
}

/** Marker strokes behind one laid out line: a little uneven, the paper shows through. */
fun DrawScope.strokes(line: androidx.compose.ui.text.TextLayoutResult, at: Offset) {
    val end = line.getLineEnd(0, visibleEnd = true)
    line.layoutInput.text.getStringAnnotations(STROKE, 0, end).forEach { m ->
        val a = maxOf(0, m.start); val b = minOf(end, m.end)
        if (b <= a) return@forEach
        stroke(washOf(Pen.valueOf(m.item)), at.x + line.getHorizontalPosition(a, true) - 2.dp.toPx(), at.x + line.getHorizontalPosition(b, true) + 2.dp.toPx(),
            at.y + line.getLineBaseline(0), line.layoutInput.style.fontSize.toPx(), a + b)
    }
}

private fun DrawScope.stroke(c: Color, l: Float, r: Float, base: Float, em: Float, seed: Int) {
    val top = base - em * .80f; val low = base + em * .24f; val k = em * .07f * if (seed % 2 == 0) 1f else -1f
    drawPath(Path().apply {
        moveTo(l + em * .06f, top + k); lineTo(r + em * .03f, top - k * .6f); lineTo(r - em * .05f, low + k * .5f); lineTo(l - em * .04f, low - k * .5f); close()
    }, c)
}

/** The pens on a strip of paper: five markers, two lines and a wipe. Works on the chosen words or on what will be typed next. */
@Composable
fun PenTray(page: PageText, changed: () -> Unit) {
    val picked = !page.value.selection.collapsed
    Column(Modifier.fillMaxWidth().background(C.paper2, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 6.dp)) {
        BasicText(when {
            page.down.isNotEmpty() -> L("пишите – слова сразу лягут под маркер; нажмите ещё раз, чтобы закончить", "write on – the words will be marked; tap again to stop")
            picked -> L("чем отметить выделенное?", "mark the chosen words with…")
            page.target() != null -> L("отметим слово у курсора; можно выделить и больше", "this marks the word at the cursor; or select more")
            else -> L("выделите слова в тексте или возьмите маркер и пишите", "select words, or take a marker and write")
        }, Modifier.fillMaxWidth().padding(bottom = 5.dp), style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = C.ink2, textAlign = TextAlign.Center))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Pen.entries.forEach { pen ->
                val on = page.on(pen)
                Box(Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(5.dp)).background(if (on) Color(0x33785028) else Color.Transparent)
                    .border(if (on) 1.5.dp else 1.dp, if (on) C.leather else Color(0x447A5028), RoundedCornerShape(5.dp))
                    .semantics { contentDescription = pen.title; selected = on }.clickable { page.use(pen); changed() }, contentAlignment = Alignment.Center) {
                    if (pen.color != null) Canvas(Modifier.fillMaxSize()) { stroke(washOf(pen), size.width * .16f, size.width * .84f, size.height * .66f, 19.sp.toPx(), pen.ordinal) }
                    BasicText(L("аб", "ab"), style = TextStyle(fontFamily = Text, fontSize = 17.sp, color = C.ink,
                        textDecoration = when (pen) { Pen.UNDER -> TextDecoration.Underline; Pen.STRIKE -> TextDecoration.LineThrough; else -> null }))
                }
            }
            Box(Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(5.dp)).border(1.dp, Color(0x447A5028), RoundedCornerShape(5.dp))
                .semantics { contentDescription = L("снять пометки", "remove marks") }.clickable { page.wipe(); changed() }, contentAlignment = Alignment.Center) {
                BasicText("✕", style = TextStyle(fontSize = 14.sp, color = C.leather))
            }
        }
    }
}
