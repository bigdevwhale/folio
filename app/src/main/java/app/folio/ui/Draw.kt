package app.folio.ui

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.folio.domain.L
import app.folio.domain.Mood
import java.io.File
import java.util.UUID

/** One stroke of the pen, in 0..1 coordinates of the square sheet. */
private class Stroke1(val color: Color, val width: Float, val pts: MutableList<Offset> = mutableListOf())

private val INKS = listOf(Color(0xFF3A2A20)) + listOf(Mood.AWE, Mood.CALM, Mood.SAD, Mood.JOY, Mood.TENDER, Mood.WORRY).map { Color(it.color) }

/** A sheet of drawing paper over everything: draw with the finger, then it is glued into the page. */
@Composable
fun DrawPad(dir: File, close: () -> Unit, done: (String) -> Unit) {
    val strokes = remember { mutableStateListOf<Stroke1>() }
    var color by remember { mutableStateOf(INKS[0]) }
    var width by remember { mutableStateOf(.012f) }
    var side by remember { mutableStateOf(1f) }
    var tick by remember { mutableStateOf(0) }
    Box(Modifier.fillMaxSize().background(Color(0xF0140E0A)).tapAway {}, contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 800.dp).fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BasicText(L("Рисунок на поля", "A drawing for the margin"), Modifier.weight(1f), style = TextStyle(fontFamily = Serif, fontSize = 24.sp, color = C.cream))
                BasicText(L("отмена", "cancel"), Modifier.clickable(onClick = close).padding(8.dp), style = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = C.goldText))
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.weight(1f, fill = false).aspectRatio(1f).shadow(8.dp).background(Color(0xFFFBF6EA))) {
                Canvas(Modifier.fillMaxSize().onSizeChanged { side = it.width.toFloat() }.pointerInput(color, width) {
                    detectDragGestures(
                        onDragStart = { o -> strokes += Stroke1(color, width, mutableListOf(o / side)); tick++ },
                        onDrag = { ch, _ -> strokes.lastOrNull()?.pts?.add(ch.position / side); tick++ },
                    )
                }) {
                    tick.let { }
                    strokes.forEach { s ->
                        if (s.pts.size == 1) drawCircle(s.color, s.width * size.width / 2, s.pts[0] * size.width)
                        else drawPath(Path().apply { s.pts.forEachIndexed { i, p -> if (i == 0) moveTo(p.x * size.width, p.y * size.width) else lineTo(p.x * size.width, p.y * size.width) } },
                            s.color, style = Stroke(s.width * size.width, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
                if (strokes.isEmpty()) BasicText(L("рисуйте пальцем", "draw with a finger"), Modifier.align(Alignment.Center), style = TextStyle(fontFamily = Hand, fontSize = 18.sp, color = Color(0x80594534)))
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                INKS.forEach { c -> Box(Modifier.size(32.dp).background(c, CircleShape).border(if (c == color) 3.dp else 1.dp, if (c == color) C.gold else Color(0x66FFFFFF), CircleShape).clickable { color = c }) }
            }
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(.006f to L("тонко", "fine"), .012f to L("перо", "pen"), .03f to L("кисть", "brush")).forEach { (w, t) ->
                    Column(Modifier.clickable { width = w }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) { Box(Modifier.size((4 + w * 600).dp).background(if (w == width) C.gold else C.cream, CircleShape)) }
                        BasicText(t, style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = if (w == width) C.goldText else C.cream))
                    }
                }
                BasicText(L("↶ назад", "↶ undo"), Modifier.clickable { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) }.padding(6.dp), style = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = C.cream))
                BasicText(L("стереть", "clear"), Modifier.clickable { strokes.clear() }.padding(6.dp), style = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = C.cream))
            }
            BigButton(L("Вклеить в страницу", "Glue it into the page"), enabled = strokes.isNotEmpty()) { save(dir, strokes)?.let(done) }
        }
    }
}

/** Renders the strokes on a transparent 900×900 PNG, so the drawing sits on any paper. */
private fun save(dir: File, strokes: List<Stroke1>): String? = runCatching {
    val n = 900
    val bmp = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    strokes.forEach { s ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = s.color.toArgb(); strokeWidth = s.width * n; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        if (s.pts.size == 1) c.drawCircle(s.pts[0].x * n, s.pts[0].y * n, s.width * n / 2, p.apply { style = Paint.Style.FILL })
        else c.drawPath(android.graphics.Path().apply { s.pts.forEachIndexed { i, o -> if (i == 0) moveTo(o.x * n, o.y * n) else lineTo(o.x * n, o.y * n) } }, p)
    }
    val f = File(dir, "${UUID.randomUUID()}.png")
    f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    f.path
}.getOrNull()
