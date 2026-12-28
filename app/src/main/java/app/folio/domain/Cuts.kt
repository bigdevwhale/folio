package app.folio.domain

/** The part of a long entry that one paper page shows: from one height to another, in pixels. */
data class Part(val from: Int, val to: Int)

/**
 * Cuts an entry [total] high into pages. [atoms] are things that must stay whole: lines of text, pictures, keepsakes.
 * [whole] is the page without a header and a footer, [first] and [rest] – what is left for the text on the first and the following pages.
 */
fun cutPages(total: Int, atoms: List<IntRange>, whole: Int, first: Int, rest: Int): List<Part> {
    if (total <= whole || first <= 0 || rest <= 0) return listOf(Part(0, total))
    val out = mutableListOf<Part>()
    var at = 0
    while (out.size < 200) {
        val room = if (out.isEmpty()) first else rest
        if (total - at <= room || atoms.none { it.last > at + room }) { out += Part(at, minOf(total, at + room)); break }
        var cut = at + room
        // step back over whatever would be cut in two; a thing taller than a page is cut anyway
        while (true) cut = atoms.filter { it.first < cut && it.last > cut && it.first > at + room / 20 }.minOfOrNull { it.first } ?: break
        out += Part(at, cut)
        // the next page begins with a line, not with the gap before it
        at = atoms.filter { it.last > cut }.minOf { it.first }.coerceAtLeast(cut)
    }
    return out
}
