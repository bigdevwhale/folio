package app.folio.ui

import app.folio.domain.L

import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.folio.domain.Kind
import app.folio.domain.Mood
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

/** Hue rotation + saturation, the same maths as CSS hue-rotate()/saturate(): a book recoloured to its owner's cover. */
fun hueMatrix(deg: Float, sat: Float = 1f): ColorMatrix {
    val a = Math.toRadians(deg.toDouble()); val c = cos(a).toFloat(); val s = sin(a).toFloat()
    val h = floatArrayOf(
        .213f + c * .787f - s * .213f, .715f - c * .715f - s * .715f, .072f - c * .072f + s * .928f, 0f, 0f,
        .213f - c * .213f + s * .143f, .715f + c * .285f + s * .140f, .072f - c * .072f - s * .283f, 0f, 0f,
        .213f - c * .213f - s * .787f, .715f - c * .715f + s * .715f, .072f + c * .928f + s * .072f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f)
    val m = ColorMatrix(h)
    if (sat != 1f) m.timesAssign(ColorMatrix().apply { setToSaturation(sat) })
    return m
}

fun hueOf(argb: Long): Float {
    val r = ((argb shr 16) and 0xFF) / 255f; val g = ((argb shr 8) and 0xFF) / 255f; val b = (argb and 0xFF) / 255f
    val mx = maxOf(r, g, b); val d = mx - minOf(r, g, b)
    if (d == 0f) return 0f
    val x = when (mx) { r -> ((g - b) / d) % 6; g -> (b - r) / d + 2; else -> (r - g) / d + 4 }
    return (x * 60 + 360) % 360
}

/** The colour filter that turns [kind]'s painted cover into [cover], or null for the kind's own colour. */
fun coverFilter(kind: Kind, cover: Long?): ColorFilter? {
    if (cover == null || cover == kind.cover) return null
    return ColorFilter.colorMatrix(hueMatrix(hueOf(cover) - hueOf(kind.cover), .72f))
}

@Composable
fun BookArt(kind: Kind, frame: Int, cover: Long?, modifier: Modifier = Modifier) {
    Image(painterResource(Art.book.getValue(kind.id)[frame.coerceIn(0, 5)]), null, modifier, contentScale = ContentScale.Fit, colorFilter = coverFilter(kind, cover))
}

/** A picture kept with a page: "res:<n>" for bundled photos, otherwise a file in filesDir/media. */
@Composable
fun picture(path: String): Painter? {
    if (path.startsWith("res:")) return painterResource(Art.photo[path.removePrefix("res:").toInt().coerceIn(0, Art.photo.lastIndex)])
    val bmp: ImageBitmap? = remember(path) {
        runCatching {
            val f = File(path)
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.path, o)
            var s = 1; while (o.outWidth / (s * 2) >= 900) s *= 2
            BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = s })?.asImageBitmap()
        }.getOrNull()
    }
    return bmp?.let { BitmapPainter(it) }
}

/** Sticker numbers: 0.. bundled (by sets of 12), 1000+n – the owner's own, a file sticker_<n>.png in the media folder. */
object Stickers {
    const val OWN = 1000
    val sets get() = listOf(
        L("Природа", "Nature") to 0, L("Уют", "Home") to 12, L("Еда", "Food") to 24,
        L("В дороге", "Travel") to 36, L("Небо", "Sky") to 48, L("Праздник", "Fest") to 60,
    ).filter { it.second < Art.sticker.size }
    fun file(media: File, i: Int) = File(media, "sticker_${i - OWN}.png")
    /** Nature and Home come with the book; the other sets are bought with drops. */
    const val PRICE = 30
    fun locked(from: Int, owned: Set<String>) = from >= 24 && "st:$from" !in owned
    fun own(media: File): List<Int> = media.listFiles()?.mapNotNull { f -> f.name.removePrefix("sticker_").removeSuffix(".png").toIntOrNull()?.takeIf { f.name.startsWith("sticker_") } }
        ?.sorted()?.map { it + OWN }.orEmpty()

    /** Turns any picture into a sticker: rounded if it has no transparency, then a white die-cut edge all round. */
    fun make(c: android.content.Context, uri: android.net.Uri, media: File): Int? = runCatching {
        val src = android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(c.contentResolver, uri)) { d, info, _ ->
            val s = maxOf(info.size.width, info.size.height); if (s > 800) d.setTargetSampleSize(s / 800)
            d.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
        }
        val k = 360f / maxOf(src.width, src.height)
        var bmp = android.graphics.Bitmap.createScaledBitmap(src, (src.width * k).toInt().coerceAtLeast(1), (src.height * k).toInt().coerceAtLeast(1), true)
        val clear = bmp.hasAlpha() && (bmp.getPixel(0, 0) ushr 24) < 40
        if (!clear) {
            val r = android.graphics.Bitmap.createBitmap(bmp.width, bmp.height, android.graphics.Bitmap.Config.ARGB_8888)
            val g = android.graphics.Canvas(r); val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            g.drawRoundRect(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat(), 34f, 34f, p)
            p.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN); g.drawBitmap(bmp, 0f, 0f, p); bmp = r
        }
        val e = 12
        val out = android.graphics.Bitmap.createBitmap(bmp.width + e * 2, bmp.height + e * 2, android.graphics.Bitmap.Config.ARGB_8888)
        val g = android.graphics.Canvas(out)
        val white = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { colorFilter = android.graphics.PorterDuffColorFilter(0xFFFFFDF6.toInt(), android.graphics.PorterDuff.Mode.SRC_IN) }
        val shade = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { colorFilter = android.graphics.PorterDuffColorFilter(0x33000000, android.graphics.PorterDuff.Mode.SRC_IN) }
        g.drawBitmap(bmp, e + 2f, e + 4f, shade)
        for (a in 0 until 24) { val t = a * Math.PI / 12; g.drawBitmap(bmp, e + (Math.cos(t) * (e - 2)).toFloat(), e + (Math.sin(t) * (e - 2)).toFloat(), white) }
        g.drawBitmap(bmp, e.toFloat(), e.toFloat(), null)
        val n = (own(media).maxOrNull()?.minus(OWN) ?: -1) + 1
        file(media, n + OWN).outputStream().use { out.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        n + OWN
    }.getOrNull()
}

@Composable
fun sticker(media: File, i: Int): Painter? = if (i >= Stickers.OWN) picture(Stickers.file(media, i).path) else painterResource(Art.sticker[i.coerceIn(0, Art.sticker.lastIndex)])

/** An animated gif: "asset:<path>" for bundled ones, otherwise a file. Plays with the platform decoder. */
@Composable
fun Gif(path: String, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    AndroidView({ c -> ImageView(c).apply { scaleType = ImageView.ScaleType.CENTER_CROP } }, modifier, update = { v ->
        val src = if (path.startsWith("asset:")) ImageDecoder.createSource(ctx.assets, path.removePrefix("asset:")) else ImageDecoder.createSource(File(path))
        runCatching { val d = ImageDecoder.decodeDrawable(src); v.setImageDrawable(d); (d as? AnimatedImageDrawable)?.start() }
    })
}

/** Page text: ==marker== becomes a highlight, [[Title]] a thread to another page. */
fun markup(text: String, link: Color, mark: Color = C.mark): AnnotatedString = buildAnnotatedString {
    var i = 0
    val re = Regex("==(.+?)==|\\[\\[(.+?)]]", RegexOption.DOT_MATCHES_ALL)
    re.findAll(text).forEach { m ->
        append(text.substring(i, m.range.first))
        if (m.groupValues[1].isNotEmpty()) withStyle(SpanStyle(background = mark)) { append(m.groupValues[1]) }
        else withStyle(SpanStyle(color = link, textDecoration = TextDecoration.Underline)) { append(m.groupValues[2]) }
        i = m.range.last + 1
    }
    append(text.substring(i))
}

/** A mood ink as a pill: a small bottle and the word, filled with the ink's colour when chosen. */
@Composable
fun InkPill(m: Mood, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val col = Color(m.color)
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(if (on) col.copy(alpha = .22f) else Color(0x59FFFAF0))
            .border(if (on) 2.dp else 1.dp, if (on) col else Color(0x387A5028), RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(start = 7.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Bottle(col, Modifier.size(16.dp, 19.dp))
        BasicText(m.title, style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.ink), maxLines = 1)
    }
}

@Composable
fun Bottle(c: Color, modifier: Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val w = size.width; val h = size.height
        val body = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * .33f, h * .1f); lineTo(w * .67f, h * .1f); lineTo(w * .67f, h * .25f)
            cubicTo(w * .95f, h * .32f, w * .98f, h * .55f, w * .95f, h * .65f)
            cubicTo(w * .9f, h * .92f, w * .7f, h * .98f, w * .5f, h * .98f)
            cubicTo(w * .3f, h * .98f, w * .1f, h * .92f, w * .05f, h * .65f)
            cubicTo(w * .02f, h * .55f, w * .05f, h * .32f, w * .33f, h * .25f); close()
        }
        drawPath(body, Color(0xFFEFE6D2))
        clipPath(body) { drawRect(c, topLeft = androidx.compose.ui.geometry.Offset(0f, h * .55f)) }
        drawPath(body, Color(0xFF5B4A3A), style = androidx.compose.ui.graphics.drawscope.Stroke(w * .07f))
        drawRect(Color(0xFF5B4A3A), androidx.compose.ui.geometry.Offset(w * .3f, 0f), androidx.compose.ui.geometry.Size(w * .4f, h * .1f))
    }
}

/** An ink blot in a mood's colour. */
@Composable
fun Blot(c: Color, modifier: Modifier, seed: Int = 0) {
    androidx.compose.foundation.Canvas(modifier) {
        val w = size.width; val h = size.height; val k = seed % 3
        val p = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * .5f, h * .08f)
            cubicTo(w * (.75f + k * .03f), h * .05f, w * .95f, h * .3f, w * .9f, h * .55f)
            cubicTo(w * .88f, h * .85f, w * .6f, h * .95f, w * .42f, h * .9f)
            cubicTo(w * .2f, h * .92f, w * .03f, h * .75f, w * .08f, h * .5f)
            cubicTo(w * .1f, h * (.22f - k * .03f), w * .3f, h * .1f, w * .5f, h * .08f); close()
        }
        drawPath(p, c.copy(alpha = .88f))
        drawCircle(c.copy(alpha = .7f), w * .055f, androidx.compose.ui.geometry.Offset(w * .92f, h * .16f))
    }
}

val noRipple = MutableInteractionSource()

/** Box that swallows taps (for veils behind sheets). */
fun Modifier.tapAway(onTap: () -> Unit) = this.clickable(interactionSource = null, indication = null, onClick = onTap)

@Composable
fun Paper(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.background(C.paper, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))) { content() }
}
