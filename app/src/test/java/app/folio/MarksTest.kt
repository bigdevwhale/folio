package app.folio

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import app.folio.domain.Marks
import app.folio.domain.Part
import app.folio.domain.Pen
import app.folio.domain.cutPages
import app.folio.ui.PageText
import app.folio.ui.markup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The marker, the lines under and through words, and cutting a long entry into pages. */
class MarksTest {
    private fun PageText.select(a: Int, b: Int = a) = type(TextFieldValue(value.text, TextRange(a, b)))
    /** Types [s] at the cursor, over whatever is selected. */
    private fun PageText.write(s: String) {
        val v = value; val t = v.text.replaceRange(v.selection.min, v.selection.max, s)
        type(TextFieldValue(t, TextRange(v.selection.min + s.length)))
    }

    @Test fun oldPagesReadAsBefore() {
        val m = Marks.parse("Маша сказала, что ==снег – это тишина==. И ещё ==раз==.")
        assertEquals("Маша сказала, что снег – это тишина. И ещё раз.", m.text)
        assertEquals(listOf("снег – это тишина", "раз"), m.inks.map { m.text.substring(it.start, it.end) })
    }

    @Test fun strayDashesStayText() {
        for (s in listOf("конец ====", "a ==== b ==== c", "==========", "x == y", "1 < 2 и 3 > 2", "")) assertEquals(s, Marks.plain(s))
    }

    @Test fun everythingSurvivesStoring() {
        val p = PageText("один два три = четыре")
        p.select(0, 8); p.use(Pen.ROSE)
        p.select(5, 12); p.use(Pen.UNDER)
        p.select(9, 14); p.use(Pen.AMBER)
        p.select(0, 21); p.use(Pen.STRIKE)
        val again = Marks.parse(p.raw)
        assertEquals("один два три = четыре", again.text)
        assertEquals(p.inks.toSet(), again.inks.toSet())
    }

    @Test fun aMarkerTakesTheChosenWordsAndLetsThemGo() {
        val p = PageText("Первый снег выпал")
        p.select(7, 12); p.use(Pen.AMBER)
        assertEquals("Первый ==снег== выпал", p.raw)
        p.use(Pen.BLUE)
        assertEquals("Первый <m3>снег</m3> выпал", p.raw)
        p.use(Pen.BLUE)
        assertEquals("Первый снег выпал", p.raw)
        // with nothing chosen it is the word at the cursor
        p.select(9); p.use(Pen.STRIKE)
        assertEquals("Первый <s>снег</s> выпал", p.raw)
        p.wipe(); assertEquals("Первый снег выпал", p.raw)
    }

    @Test fun aPenPutDownMarksWhatIsTyped() {
        val p = PageText("")
        p.use(Pen.GREEN); assertEquals("", p.raw)
        for (c in "да") p.write("$c")
        p.use(Pen.GREEN); p.write(" нет")
        assertEquals("<m2>да</m2> нет", p.raw)
    }

    @Test fun marksMoveWithTheirWords() {
        val p = PageText("вот ==снег== идёт")
        p.select(0); p.write("Ну ")
        assertEquals("Ну вот ==снег== идёт", p.raw)
        p.select(9); p.write("ж")
        assertEquals("Ну вот ==снжег== идёт", p.raw)
        p.select(7, 12); p.write("дождь")
        assertEquals("Ну вот ==дождь== идёт", p.raw)
        p.select(12); p.write("!")
        assertEquals("Ну вот ==дождь==! идёт", p.raw)
        p.select(7, 13); p.write("")
        assertEquals("Ну вот  идёт", p.raw)
    }

    @Test fun signsTypedByHandWorkToo() {
        val p = PageText("")
        for (c in "и ==вот== так") p.write("$c")
        assertEquals("и вот так", p.value.text); assertEquals("и ==вот== так", p.raw); assertEquals(9, p.value.selection.end)
    }

    @Test fun threadsAndMarksTogether() {
        val a = markup("<u>см. [[Первый снег]] и</u> ==всё==", Color.Red)
        assertEquals("см. Первый снег и всё", a.text)
        assertEquals("всё", a.getStringAnnotations(0, a.length).single().let { a.text.substring(it.start, it.end) })
    }

    @Test fun markdownForOtherApps() = assertEquals("**a** ~~b~~ <u>c</u> **d**", Marks.markdown("==a== <s>b</s> <u>c</u> <m4>d</m4>"))

    @Test fun aShortEntryIsOnePage() = assertEquals(listOf(Part(0, 900)), cutPages(900, listOf(0..900), 1000, 960, 900))

    @Test fun aLongEntryIsCutBetweenThings() {
        val lines = (0 until 100).map { it * 50 + 1..it * 50 + 49 } + listOf(5000..5600)
        val parts = cutPages(5620, lines, 1000, 970, 930)
        assertEquals(0, parts.first().from)
        parts.forEach { p -> assertTrue("$p", p.to - p.from in 1..970); assertTrue("cut through something at $p", lines.none { it.first < p.to && it.last > p.to }) }
        // nothing is lost and nothing is shown twice
        lines.forEach { l -> assertEquals(1, parts.count { it.from <= l.first && it.to >= l.last }) }
        assertFalse(parts.any { p -> lines.none { it.first < p.to && it.last > p.from } })
    }

    @Test fun somethingTallerThanAPageStillEnds() {
        val parts = cutPages(5000, listOf(0..100, 200..4900), 1000, 970, 930)
        assertTrue(parts.size in 5..7); assertEquals(4900, parts.last().to.coerceAtMost(4900))
    }
}
