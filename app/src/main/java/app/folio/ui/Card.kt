package app.folio.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import app.folio.R
import app.folio.data.PageRow
import app.folio.data.Shelf
import app.folio.domain.Kind
import app.folio.domain.L
import app.folio.domain.Lang
import app.folio.domain.Levels
import app.folio.domain.Mood
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Postcards: a page or a whole book drawn as a picture for social networks. */
object Card {
    enum class Tpl { QUOTE, PAGE, BOOK }

    private class Fonts(val title: Int, val body: Int, val italic: Boolean)
    private fun fonts(k: Kind) = when (k) {
        Kind.ELDER -> Fonts(R.font.ebgaramond, R.font.ebgaramond, false)
        Kind.WANDER -> Fonts(R.font.badscript, R.font.lora, false)
        Kind.LEDGER -> Fonts(R.font.ptmono, R.font.ptmono, false)
        Kind.DREAM -> Fonts(R.font.marck, R.font.cormorant, true)
        Kind.POCKET -> Fonts(R.font.caveat, R.font.caveat, false)
        Kind.COOK -> Fonts(R.font.lobster, R.font.lora, false)
    }

    private const val INK = 0xFF2B2119.toInt()
    private const val INK2 = 0xFF5B4A3A.toInt()

    fun render(c: Context, s: Shelf, bookId: String, page: PageRow?, tpl: Tpl, story: Boolean): Bitmap {
        val W = 1080; val H = if (story) 1920 else 1350
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val g = Canvas(bmp)
        val kind = s.kind(bookId); val look = BookLook.of(kind); val f = fonts(kind)
        val acc = look.accent.toArgb(); val gold = look.gold.toArgb()
        fun tf(id: Int) = ResourcesCompat.getFont(c, id) ?: Typeface.SERIF
        val tTitle = tf(f.title); val tBody = tf(f.body).let { if (f.italic) Typeface.create(it, Typeface.ITALIC) else it }
        val hand = tf(R.font.neucha); val plate = tf(R.font.forum)
        fun res(id: Int) = BitmapFactory.decodeResource(c.resources, id)
        val paper = res(Art.paper.getValue(kind.id))
        val idx = kind.ordinal
        val cover = s.book(bookId)?.cover
        val port = res(Art.book.getValue(kind.id)[1])
        val portPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
            if (cover != null && cover != kind.cover) colorFilter = ColorMatrixColorFilter(hueMatrix(hueOf(cover) - hueOf(kind.cover), .72f).values)
        }

        if (tpl == Tpl.BOOK || page == null) {
            coverImg(g, res(Art.endpaper[idx]), RectF(0f, 0f, W.toFloat(), H.toFloat()))
            val px = 110f; val py = if (story) 260f else 130f
            val r = RectF(px, py, W - px, H - py)
            g.drawRect(r, Paint().apply { color = 0xFFF1E6CF.toInt(); setShadowLayer(40f, 0f, 14f, 0x8C000000.toInt()) })
            coverImg(g, paper, r)
            frame(g, r, gold)
            var y = py + 110
            center(g, "EX  LIBRIS", W / 2f, y, plate, 40f, acc, .3f)
            val ph = if (story) 520f else 330f
            contain(g, port, RectF(W / 2f - ph / 2, y + 30, W / 2f + ph / 2, y + 30 + ph), portPaint)
            y += ph + 140
            center(g, s.name(bookId), W / 2f, y, tTitle, if (story) 110f else 96f, acc)
            y += 60
            center(g, "${kind.short} · ${Levels.title(s.level(bookId)).lowercase()}", W / 2f, y, hand, 40f, INK2)
            val ps = s.pagesOf(bookId)
            val stats = listOf(ps.size to L("страниц", "pages"), s.threads.count { t -> ps.any { it.id == t.a || it.id == t.b } } to L("нитей", "threads"), ps.flatMap { it.tagList }.distinct().size to L("слов", "words"))
            y += if (story) 160f else 120f
            stats.forEachIndexed { i, (n, l) ->
                val x = W / 2f + (i - 1) * 230
                center(g, "$n", x, y, plate, 72f, INK); center(g, l.uppercase(), x, y + 42, plate, 24f, INK2, .15f)
            }
            y += if (story) 170f else 120f
            para(g, "«${kind.saying}»", hand, 38f, INK, W / 2f - (W - 2 * px - 160) / 2, y - 38, (W - 2 * px - 160).toInt(), center = true, maxLines = 3)
            center(g, L("ФОЛИАНТ · ЖИВЫЕ КНИГИ", "FOLIO · LIVING BOOKS"), W / 2f, H - py - 60, plate, 24f, acc, .25f)
            return bmp
        }

        coverImg(g, paper, RectF(0f, 0f, W.toFloat(), H.toFloat()))
        g.drawRect(0f, 0f, W.toFloat(), H.toFloat(), Paint().apply { shader = android.graphics.RadialGradient(W / 2f, H / 2f, H * .75f, intArrayOf(0x00000000, 0x33402810), floatArrayOf(.55f, 1f), android.graphics.Shader.TileMode.CLAMP) })
        frame(g, RectF(40f, 40f, W - 40f, H - 40f), acc)
        val mood = Mood.of(page.mood)
        val date = LocalDate.ofEpochDay(page.day).format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag(L("ru", "en"))))
        val plain = app.folio.domain.Marks.plain(page.text).replace("[[", "«").replace("]]", "»")
        if (tpl == Tpl.QUOTE) {
            var y = if (story) 300f else 210f
            contain(g, res(Art.head[idx]), RectF(W / 2f - 260, y - 65, W / 2f + 260, y + 65))
            val q = "«" + quote(page) + "»"
            // the quote and its source sit together, centred between the headpiece and the signature
            val ruleY = H - (if (story) 330f else 250f) - 40
            val top0 = y + 80; val room = ruleY - 50 - top0
            val (lay, _) = fit(q, tBody.takeIf { kind == Kind.LEDGER } ?: tTitle.let { if (f.italic) Typeface.create(it, Typeface.ITALIC) else it }, W - 260, room - 130, 104f, 44f, 1.1f, INK, true)
            val ty = top0 + (room - (lay.height + 130)) / 2
            // a marker stroke behind each line, sized to the letters themselves
            val mark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x70D6A634 }
            val fm = lay.paint.fontMetrics
            for (i in 0 until lay.lineCount) {
                val l = lay.getLineLeft(i) + 130; val r = lay.getLineRight(i) + 130
                val base = ty + lay.getLineBaseline(i)
                val t0 = base + fm.ascent * .62f; val b0 = base + fm.descent * .55f
                val wob = (i % 2) * 4f
                g.drawPath(Path().apply { moveTo(l - 12, t0 + wob); lineTo(r + 14, t0 - 3 + wob); lineTo(r + 10, b0 + 2); lineTo(l - 8, b0 + 4 - wob); close() }, mark)
            }
            g.save(); g.translate(130f, ty); lay.draw(g); g.restore()
            var by = ty + lay.height + 66
            center(g, "– «${page.title}»", W / 2f, by, hand, 46f, acc)
            center(g, date + (page.place?.let { " · $it" } ?: ""), W / 2f, by + 54, hand, 34f, INK2)
            // the signature: which book kept it, and in what ink
            by = H - if (story) 330f else 250f
            val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = (acc and 0x00FFFFFF) or 0x55000000; strokeWidth = 2f }
            g.drawLine(120f, by - 40, W - 120f, by - 40, rule)
            center(g, "❦", W / 2f, by - 28, tTitle, 34f, gold)
            contain(g, port, RectF(110f, by - 10, 270f, by + 150), portPaint)
            text(g, s.name(bookId), 290f, by + 70, tTitle, 60f, acc)
            text(g, kind.short, 292f, by + 116, hand, 36f, INK2)
            blot(g, mood.color.toInt(), W - 310f, by - 4, 190f, page.id.toInt())
            center(g, mood.title, W - 215f, by + 84, hand, 38f, 0xF2FFFFFF.toInt())
            brand(g, W, H, plate, acc)
            return bmp
        }
        // the page
        var y = if (story) 210f else 140f
        center(g, date + (page.place?.let { " · $it" } ?: ""), W / 2f, y, hand, 36f, INK2)
        val (tl, _) = fit(page.title, tTitle, W - 240, 170f, 84f, 52f, 1.1f, INK, true)
        g.save(); g.translate(120f, y + 30); tl.draw(g); g.restore()
        y += 50 + tl.height + 60
        val media = page.photo ?: page.drawing
        val mh = if (story) 720f else 420f
        val im = media?.let { m -> runCatching { if (m.startsWith("res:")) res(Art.photo[m.removePrefix("res:").toInt().coerceIn(0, Art.photo.lastIndex)]) else BitmapFactory.decodeFile(m) }.getOrNull() }
        if (im != null) {
            val mw = minOf(W - 300f, im.width.toFloat() / im.height * mh)
            g.save(); g.translate(W / 2f, y + mh / 2 + 20); g.rotate(-2f)
            g.drawRect(-mw / 2 - 18, -mh / 2 - 18, mw / 2 + 18, mh / 2 + 72, Paint().apply { color = 0xFFFBF7EE.toInt(); setShadowLayer(26f, 0f, 10f, 0x733C2814) })
            if (page.photo != null) coverImg(g, im, RectF(-mw / 2, -mh / 2, mw / 2, mh / 2)) else contain(g, im, RectF(-mw / 2, -mh / 2, mw / 2, mh / 2))
            center(g, page.place ?: page.title, 0f, mh / 2 + 52, hand, 34f, INK2)
            listOf(Triple(res(Art.deco[0]), -mw / 2 - 10, -.6f), Triple(res(Art.deco[3]), mw / 2 + 10, .55f)).forEach { (t, tx, a) ->
                if (t == null) return@forEach
                g.save(); g.translate(tx, -mh / 2 - 21); g.rotate(Math.toDegrees(a.toDouble()).toFloat())
                val th = t.height * 180f / t.width; g.drawBitmap(t, null, RectF(-90f, -th / 2, 90f, th / 2), Paint(Paint.FILTER_BITMAP_FLAG)); g.restore()
            }
            g.restore(); y += mh + 120
        } else {
            contain(g, res(Art.vignette[page.vignette.coerceIn(0, Art.vignette.lastIndex)]), RectF(W / 2f - 150, y + 150, W / 2f + 150, y + 450)); y += 340
        }
        val bottom = H - if (story) 360f else 290f
        val (bl, _) = fit(plain, tBody, W - 260, maxOf(80f, bottom - y), 40f, 28f, 1.45f, INK, false)
        g.save(); g.translate(130f, y); g.clipRect(0f, 0f, W.toFloat(), bottom - y); bl.draw(g); g.restore()
        val by = H - if (story) 220f else 150f
        blot(g, mood.color.toInt(), 120f, by - 56, 58f, page.id.toInt())
        val with = page.peopleList.takeIf { it.isNotEmpty() }?.let { "  ·  " + L("с ", "with ") + it.map { n -> if (Lang.ru) instrumental(n) else n }.joinToString(L(" и ", " and ")) } ?: ""
        text(g, mood.title + with, 196f, by - 14, hand, 36f, INK)
        page.place?.let { stamp(g, W - 210f, by - 70, 92f, it, LocalDate.ofEpochDay(page.day).let { d -> "%02d.%02d".format(d.dayOfMonth, d.monthValue) }, plate) }
        brand(g, W, H, plate, acc)
        return bmp
    }

    /** The highlighted words if any, otherwise the first sentence or two. */
    fun quote(p: PageRow): String {
        val m = app.folio.domain.Marks.parse(p.text)
        m.inks.firstOrNull { it.pen.color != null }?.let { return m.text.substring(it.start, it.end).replace("[[", "").replace("]]", "").trim() }
        val t = m.text.replace("[[", "«").replace("]]", "»").trim()
        val sents = Regex("(?<=[.!?…])\\s+").split(t)
        val b = StringBuilder()
        for (x in sents) { if (b.length + x.length > 170 && b.isNotEmpty()) break; if (b.isNotEmpty()) b.append(' '); b.append(x) }
        return b.toString().take(220)
    }

    private fun coverImg(g: Canvas, b: Bitmap?, r: RectF) {
        b ?: return
        val k = maxOf(r.width() / b.width, r.height() / b.height)
        val w = r.width() / k; val h = r.height() / k
        val src = Rect(((b.width - w) / 2).toInt(), ((b.height - h) / 2).toInt(), ((b.width + w) / 2).toInt(), ((b.height + h) / 2).toInt())
        g.drawBitmap(b, src, r, Paint(Paint.FILTER_BITMAP_FLAG))
    }

    private fun contain(g: Canvas, b: Bitmap?, r: RectF, p: Paint = Paint(Paint.FILTER_BITMAP_FLAG)) {
        b ?: return
        val k = minOf(r.width() / b.width, r.height() / b.height)
        val w = b.width * k; val h = b.height * k
        g.drawBitmap(b, null, RectF(r.centerX() - w / 2, r.centerY() - h / 2, r.centerX() + w / 2, r.centerY() + h / 2), p)
    }

    private fun frame(g: Canvas, r: RectF, col: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = col }
        p.strokeWidth = 4f; g.drawRect(r.left + 22, r.top + 22, r.right - 22, r.bottom - 22, p)
        p.strokeWidth = 1.5f; g.drawRect(r.left + 34, r.top + 34, r.right - 34, r.bottom - 34, p)
    }

    private fun paint(tf: Typeface, size: Float, col: Int, spacing: Float = 0f) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; textSize = size; color = col; letterSpacing = spacing }
    private fun center(g: Canvas, t: String, x: Float, y: Float, tf: Typeface, size: Float, col: Int, spacing: Float = 0f) =
        g.drawText(t, x, y, paint(tf, size, col, spacing).apply { textAlign = Paint.Align.CENTER })
    private fun text(g: Canvas, t: String, x: Float, y: Float, tf: Typeface, size: Float, col: Int) = g.drawText(t, x, y, paint(tf, size, col))

    private fun layout(t: String, p: TextPaint, w: Int, line: Float, center: Boolean, maxLines: Int = Int.MAX_VALUE) =
        StaticLayout.Builder.obtain(t, 0, t.length, p, w).setAlignment(if (center) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, line).setMaxLines(maxLines).setEllipsize(android.text.TextUtils.TruncateAt.END).build()

    private fun para(g: Canvas, t: String, tf: Typeface, size: Float, col: Int, x: Float, y: Float, w: Int, center: Boolean, maxLines: Int) {
        val l = layout(t, paint(tf, size, col), w, 1.2f, center, maxLines); g.save(); g.translate(x, y); l.draw(g); g.restore()
    }

    /** The largest size between [max] and [min] at which [t] fits [w]×[h]; at the smallest it is cut with an ellipsis. */
    private fun fit(t: String, tf: Typeface, w: Int, h: Float, max: Float, min: Float, line: Float, col: Int, center: Boolean): Pair<StaticLayout, Float> {
        var s = max
        while (s > min) { val l = layout(t, paint(tf, s, col), w, line, center); if (l.height <= h) return l to s; s -= 2 }
        val p = paint(tf, min, col)
        val lines = maxOf(1, (h / (p.fontSpacing * line)).toInt())
        return layout(t, p, w, line, center, lines) to min
    }

    private fun blot(g: Canvas, col: Int, x: Float, y: Float, sz: Float, seed: Int) {
        val k = seed % 3; val w = sz; val h = sz * .9f
        val p = Path().apply {
            moveTo(x + w * .5f, y + h * .08f)
            cubicTo(x + w * (.75f + k * .03f), y + h * .05f, x + w * .95f, y + h * .3f, x + w * .9f, y + h * .55f)
            cubicTo(x + w * .88f, y + h * .85f, x + w * .6f, y + h * .95f, x + w * .42f, y + h * .9f)
            cubicTo(x + w * .18f, y + h * .86f, x + w * .04f, y + h * .64f, x + w * .1f, y + h * .4f)
            cubicTo(x + w * .15f, y + h * .18f, x + w * .3f, y + h * .1f, x + w * .5f, y + h * .08f); close()
        }
        g.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col })
    }

    private fun stamp(g: Canvas, cx: Float, cy: Float, r: Float, place: String, date: String, plate: Typeface) {
        val col = 0xD98E2F2A.toInt()
        g.save(); g.rotate(-10f, cx, cy)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = col; strokeWidth = 5f }
        g.drawCircle(cx, cy, r, p); p.strokeWidth = 2f; g.drawCircle(cx, cy, r - 12, p)
        val tp = paint(plate, 22f, col, .08f).apply { textAlign = Paint.Align.CENTER }
        g.drawTextOnPath(place.uppercase().take(18), Path().apply { addArc(RectF(cx - r + 28, cy - r + 28, cx + r - 28, cy + r - 28), 200f, 140f) }, 0f, 0f, tp)
        center(g, date, cx, cy + 14, plate, 38f, col)
        g.restore()
    }

    private fun brand(g: Canvas, W: Int, H: Int, plate: Typeface, acc: Int) =
        center(g, L("ФОЛИАНТ · ЖИВЫЕ КНИГИ", "FOLIO · LIVING BOOKS"), W / 2f, H - 92f, plate, 22f, (acc and 0x00FFFFFF) or 0xB0000000.toInt(), .4f)

    /** Writes the card to cache/cards and opens the system share sheet. */
    fun share(c: Context, b: Bitmap) {
        val dir = File(c.cacheDir, "cards").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val f = File(dir, "folio-${System.currentTimeMillis()}.png")
        f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(c, c.packageName + ".files", f)
        val i = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        c.startActivity(Intent.createChooser(i, L("Открытка", "Postcard")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private fun Color.toArgb() = android.graphics.Color.argb((alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt())

/** The postcard sheet: pick a look and a size, see it drawn, share. */
@Composable
fun CardSheet(app: App, bookId: String, pageId: Long?) {
    val ctx = LocalContext.current
    val page = pageId?.let { app.shelf.page(it) }
    var tpl by remember { mutableStateOf(if (page != null) Card.Tpl.QUOTE else Card.Tpl.BOOK) }
    var story by remember { mutableStateOf(false) }
    var bmp by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(tpl, story) { bmp = null; bmp = withContext(Dispatchers.Default) { Card.render(ctx, app.shelf, bookId, page, tpl, story) } }
    SheetTitle(L("Открытка", "Postcard"))
    BasicText(L("картинка для соцсетей – выберите вид и размер", "a picture for social networks – pick a look and a size"), style = hand)
    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        (if (page != null) listOf(Card.Tpl.QUOTE to L("Цитата", "Quote"), Card.Tpl.PAGE to L("Страница", "Page"), Card.Tpl.BOOK to L("Книга", "Book")) else listOf(Card.Tpl.BOOK to L("Книга", "Book")))
            .forEach { (t, n) -> Seg2(n, tpl == t) { tpl = t } }
    }
    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Seg2(L("Пост 4:5", "Post 4:5"), !story) { story = false }
        Seg2(L("История 9:16", "Story 9:16"), story) { story = true }
    }
    Box(Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 300.dp), contentAlignment = Alignment.Center) {
        bmp?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxWidth(if (story) .62f else .82f).shadow(8.dp)) }
            ?: BasicText(L("рисую открытку…", "drawing the postcard…"), style = hand)
    }
    BigButton(L("Поделиться", "Share"), enabled = bmp != null) { bmp?.let { Card.share(ctx, it) } }
}

@Composable
private fun Seg2(t: String, on: Boolean, onClick: () -> Unit) {
    BasicText(t, Modifier.background(if (on) C.leather else Color(0x1A785028), RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 6.dp),
        style = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = if (on) C.cream else C.ink))
}
