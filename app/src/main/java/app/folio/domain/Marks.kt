package app.folio.domain

/** What can be done to words on a page: a marker of some colour, a line under them, a line through them. */
enum class Pen(val open: String, val close: String, /** the marker's colour, null for the two lines */ val color: Long? = null) {
    AMBER("==", "==", 0xFFF6D86B), ROSE("<m1>", "</m1>", 0xFFE79AA0), GREEN("<m2>", "</m2>", 0xFF9CC08A), BLUE("<m3>", "</m3>", 0xFF8FB8D6), LILAC("<m4>", "</m4>", 0xFFBBA0D0),
    UNDER("<u>", "</u>"), STRIKE("<s>", "</s>");

    val title get() = when (this) {
        AMBER -> L("жёлтый маркер", "yellow marker"); ROSE -> L("розовый маркер", "pink marker"); GREEN -> L("зелёный маркер", "green marker")
        BLUE -> L("голубой маркер", "blue marker"); LILAC -> L("сиреневый маркер", "lilac marker"); UNDER -> L("подчеркнуть", "underline"); STRIKE -> L("зачеркнуть", "strike through")
    }
}

/** Words [start, end) under a [pen]. */
data class Ink(val start: Int, val end: Int, val pen: Pen)

/** Text as it is read, and what is marked in it. */
data class Marked(val text: String, val inks: List<Ink>)

/**
 * Marks are stored in the text itself, as signs around the words: ==marker==, <m1>…</m1> for the other colours, <u>, <s>.
 * The owner never sees the signs: the editor keeps clean text and a list of [Ink]s beside it.
 */
object Marks {
    /** ==…== as it was from the first version; a run of «=====» is only a drawn line. */
    private val AMBER = Regex("(?<!=)==(?!=)(.+?)(?<!=)==(?!=)", RegexOption.DOT_MATCHES_ALL)
    /** The same yellow for words that have «=» at their edge. */
    private const val AMBER_OPEN = "<m0>"; private const val AMBER_CLOSE = "</m0>"
    private fun tag(open: String, close: String) = Regex(Regex.escape(open) + "(.+?)" + Regex.escape(close), RegexOption.DOT_MATCHES_ALL)
    private val RULES: List<Pair<Regex, Pen>> = listOf(AMBER to Pen.AMBER, tag(AMBER_OPEN, AMBER_CLOSE) to Pen.AMBER) + Pen.entries.drop(1).map { tag(it.open, it.close) to it }

    fun parse(raw: String): Marked = lift(raw).first

    /** Takes the signs out of [raw]. The second value tells where a place of [raw] ended up in the clean text. */
    fun lift(raw: String): Pair<Marked, (Int) -> Int> {
        if ("==" !in raw && '<' !in raw) return Marked(raw, emptyList()) to { it }
        val cut = BooleanArray(raw.length)
        val found = mutableListOf<Ink>()
        RULES.forEach { (re, pen) -> re.findAll(raw).forEach { m ->
            val inner = m.groups[1]!!.range
            for (i in m.range.first until inner.first) cut[i] = true
            for (i in inner.last + 1..m.range.last) cut[i] = true
            found += Ink(inner.first, inner.last + 1, pen)
        } }
        val at = IntArray(raw.length + 1)
        for (i in raw.indices) at[i + 1] = at[i] + if (cut[i]) 0 else 1
        val text = buildString { raw.forEachIndexed { i, c -> if (!cut[i]) append(c) } }
        return Marked(text, tidy(found.map { Ink(at[it.start], at[it.end], it.pen) })) to { at[it.coerceIn(0, raw.length)] }
    }

    /** The words alone, without any signs. */
    fun plain(raw: String) = parse(raw).text

    fun store(m: Marked): String = weave(m) { ink ->
        if (ink.pen != Pen.AMBER) ink.pen.open to ink.pen.close
        else {
            val edge = m.text.getOrNull(ink.start - 1) == '=' || m.text.getOrNull(ink.end) == '=' || m.text[ink.start] == '=' || m.text[ink.end - 1] == '=' || "==" in m.text.substring(ink.start, ink.end)
            if (edge) AMBER_OPEN to AMBER_CLOSE else "==" to "=="
        }
    }

    /** For other note apps: bold for any marker, ~~struck~~, <u>underlined</u>. */
    fun markdown(raw: String): String = weave(parse(raw)) { when (it.pen) { Pen.UNDER -> "<u>" to "</u>"; Pen.STRIKE -> "~~" to "~~"; else -> "**" to "**" } }

    private fun weave(m: Marked, signs: (Ink) -> Pair<String, String>): String {
        if (m.inks.isEmpty()) return m.text
        val opens = m.inks.groupBy { it.start }; val closes = m.inks.groupBy { it.end }
        return buildString {
            for (i in 0..m.text.length) {
                // the last opened closes first
                closes[i]?.sortedWith(compareByDescending<Ink> { it.start }.thenByDescending { it.pen.ordinal })?.forEach { append(signs(it).second) }
                opens[i]?.sortedWith(compareByDescending<Ink> { it.end }.thenBy { it.pen.ordinal })?.forEach { append(signs(it).first) }
                if (i < m.text.length) append(m.text[i])
            }
        }
    }

    /** Joins touching marks of one pen and drops empty ones. */
    private fun tidy(inks: List<Ink>): List<Ink> = inks.filter { it.end > it.start }.groupBy { it.pen }.flatMap { (pen, all) ->
        val out = mutableListOf<Ink>()
        all.sortedBy { it.start }.forEach { k ->
            val last = out.lastOrNull()
            if (last != null && k.start <= last.end) out[out.lastIndex] = Ink(last.start, maxOf(last.end, k.end), pen) else out += k
        }
        out
    }.sortedBy { it.start }

    fun covers(inks: List<Ink>, a: Int, b: Int, pen: Pen) = b > a && inks.any { it.pen == pen && it.start <= a && it.end >= b }

    private fun without(inks: List<Ink>, a: Int, b: Int, drop: (Pen) -> Boolean) = inks.flatMap { k ->
        if (!drop(k.pen) || k.end <= a || k.start >= b) listOf(k) else listOf(Ink(k.start, a, k.pen), Ink(b, k.end, k.pen))
    }

    /** Lays [pen] over the words; one marker colour takes the place of another. */
    fun lay(inks: List<Ink>, a: Int, b: Int, pen: Pen) = tidy((if (pen.color != null) without(inks, a, b) { it.color != null } else inks) + Ink(a, b, pen))
    fun wipe(inks: List<Ink>, a: Int, b: Int, pen: Pen? = null) = tidy(without(inks, a, b) { pen == null || it == pen })
    /** The same pen over the same words takes its mark off. */
    fun toggle(inks: List<Ink>, a: Int, b: Int, pen: Pen) = if (covers(inks, a, b, pen)) wipe(inks, a, b, pen) else lay(inks, a, b, pen)

    /** The text between [a] and [oldEnd] was replaced and now ends at [newEnd]: marks move with their words. */
    fun shift(inks: List<Ink>, a: Int, oldEnd: Int, newEnd: Int): List<Ink> = tidy(inks.mapNotNull { k ->
        val d = newEnd - oldEnd
        when {
            k.end <= a -> k
            k.start >= oldEnd -> Ink(k.start + d, k.end + d, k.pen)
            // exactly these words were typed over: the new ones stay marked
            k.start == a && k.end == oldEnd -> Ink(a, newEnd, k.pen)
            k.start >= a && k.end <= oldEnd -> null
            else -> Ink(if (k.start <= a) k.start else newEnd, if (k.end >= oldEnd) k.end + d else a, k.pen)
        }
    })

    /** The word the cursor stands in or right behind, or null. */
    fun word(text: String, at: Int): IntRange? {
        fun part(i: Int) = i in text.indices && (text[i].isLetterOrDigit() || (text[i] in "-'’" && i > 0 && i < text.lastIndex && text[i - 1].isLetterOrDigit() && text[i + 1].isLetterOrDigit()))
        var a = at; var b = at
        while (part(a - 1)) a--
        while (part(b)) b++
        return if (b > a) a until b else null
    }
}
