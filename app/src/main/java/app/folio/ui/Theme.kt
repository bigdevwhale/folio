package app.folio.ui

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import app.folio.R
import app.folio.domain.Kind

/** Kurale: headings of the app itself. */
val Serif = FontFamily(Font(R.font.kurale))
/** Alice: running text of the app's own sheets. */
val Text = FontFamily(Font(R.font.alice))
/** Neucha: handwriting – name tags, hints, what books say. */
val Hand = FontFamily(Font(R.font.neucha))
/** Forum: engraved capitals on plates and labels. */
val Plate = FontFamily(Font(R.font.forum))

val Garamond = FontFamily(Font(R.font.ebgaramond, FontWeight.Normal), Font(R.font.ebgaramond, FontWeight.SemiBold), Font(R.font.ebgaramond_italic, FontWeight.Normal, FontStyle.Italic))
val BadScript = FontFamily(Font(R.font.badscript))
val PtMono = FontFamily(Font(R.font.ptmono))
val Marck = FontFamily(Font(R.font.marck))
val Caveat = FontFamily(Font(R.font.caveat))
val Lobster = FontFamily(Font(R.font.lobster))
val Lora = FontFamily(Font(R.font.lora))
val Cormorant = FontFamily(Font(R.font.cormorant))

object C {
    val wood = Color(0xFF2A1D16)
    val wood2 = Color(0xFF3B2A20)
    val walnut = Color(0xFF4A3020)
    /** night mode: sheets turn to dark leather, pages get a dusk veil, ink goes pale */
    private val nightMode = androidx.compose.runtime.mutableStateOf(false)
    var dark: Boolean
        get() = nightMode.value
        set(v) { nightMode.value = v }
    val paper get() = if (dark) Color(0xFF2B231D) else Color(0xFFF3E9D2)
    val paper2 get() = if (dark) Color(0xFF3A2F26) else Color(0xFFE6D6B4)
    val ink get() = if (dark) Color(0xFFEADDC4) else Color(0xFF2E241C)
    val ink2 get() = if (dark) Color(0xFFC2B08F) else Color(0xFF594534)
    /** ink on things that stay light at night too: labels, tickets, cards */
    val inkFix = Color(0xFF2E241C)
    val ink2Fix = Color(0xFF594534)
    val leather get() = if (dark) Color(0xFFB65A4C) else Color(0xFF7A2A22)
    /** the marker's wash: yellow by day, a dim amber at night so pale ink still reads */
    val mark get() = if (dark) Color(0x66A9802A) else Color(0x80F6D86B)
    val gold = Color(0xFFD8B56A)
    val gold2 = Color(0xFFC99A2E)
    val goldText = Color(0xFFECD394)
    val cream = Color(0xFFF3E7CF)
    val green = Color(0xFF2F4A3A)
    val shade = Color(0x8C0A080E)
    val night = Color(0xA60C0E22)
}

/** How a kind of book lays out its pages: fonts, sizes and ornaments. */
data class BookLook(
    val title: FontFamily, val body: FontFamily, val bodySize: TextUnit, val titleSize: TextUnit, val line: Float,
    val accent: Color, val gold: Color, val orn: String, val dropCap: Boolean, val italic: Boolean = false,
) {
    companion object {
        fun of(k: Kind) = when (k) {
            Kind.ELDER -> BookLook(Garamond, Garamond, 17.sp, 30.sp, 1.5f, Color(0xFF7A2A22), Color(0xFFA07A32), "❦", true)
            Kind.WANDER -> BookLook(BadScript, Lora, 15.sp, 28.sp, 1.55f, Color(0xFF7A4422), Color(0xFF8A6A2C), "✈ · · ·", false)
            Kind.LEDGER -> BookLook(PtMono, PtMono, 14.sp, 21.sp, 1.9f, Color(0xFF2F4A3A), Color(0xFF9A3A2A), "— ✓ —", false)
            Kind.DREAM -> BookLook(Marck, Cormorant, 19.sp, 32.sp, 1.42f, Color(0xFF6B3A5E), Color(0xFF8A6A7A), "❀", true, italic = true)
            Kind.POCKET -> BookLook(Caveat, Caveat, 22.sp, 32.sp, 1.2f, Color(0xFFB0302A), Color(0xFF5A6F8A), "~ * ~", false)
            Kind.COOK -> BookLook(Lobster, Lora, 15.sp, 28.sp, 1.55f, Color(0xFF9A3A2A), Color(0xFF7A6A2C), "✿", true)
        }
    }
}

/** A book's look with the lettering it was given in the shop. */
fun bookLook(b: app.folio.data.BookRow?, k: app.folio.domain.Kind): BookLook {
    val base = BookLook.of(k).let { if (C.dark) it.copy(accent = androidx.compose.ui.graphics.lerp(it.accent, Color(0xFFF3E7CF), .45f), gold = androidx.compose.ui.graphics.lerp(it.gold, Color(0xFFF3E7CF), .3f)) else it }
    val f = b?.font?.let { app.folio.domain.Kind.of(it) } ?: return base
    val o = BookLook.of(f)
    return base.copy(title = o.title, body = o.body, bodySize = o.bodySize, titleSize = o.titleSize, line = o.line, italic = o.italic)
}

/** A dusk veil over a paper picture in night mode: the paper still shows through, the ink reads pale on it. */
@androidx.compose.runtime.Composable
fun androidx.compose.foundation.layout.BoxScope.Veil() {
    if (C.dark) androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.matchParentSize().background(Color(0xDE1E1813)))
}

/** The paper a book is printed on: its own or one bought in the shop. */
fun paperOf(b: app.folio.data.BookRow?, k: app.folio.domain.Kind) =
    if (paperId(b, k) == "ledger" && b != null && b.id in Margins.clean) app.folio.R.drawable.paper_ledger_clean
    else Art.paper[b?.paper] ?: Art.paper.getValue(k.id)

fun paperId(b: app.folio.data.BookRow?, k: app.folio.domain.Kind) = b?.paper ?: k.id

/** Papers with ruled margins: where the red lines lie, as parts of the page width (left, right). */
object Margins {
    private val ruled = mapOf("ledger" to (.125f to .085f))
    /** books whose owner took the red margins away; set from the profile */
    private val cleanState = androidx.compose.runtime.mutableStateOf(emptySet<String>())
    var clean: Set<String>
        get() = cleanState.value
        set(v) { cleanState.value = v }
    fun has(b: app.folio.data.BookRow?, k: app.folio.domain.Kind) = paperId(b, k) in ruled
    /** the lines text must stay between, or null if the page has none */
    fun of(b: app.folio.data.BookRow?, k: app.folio.domain.Kind) = ruled[paperId(b, k)]?.takeIf { b == null || b.id !in clean }
}

val hand get() = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = C.ink2, lineHeight = 19.sp)
val label get() = TextStyle(fontFamily = Plate, fontSize = 12.sp, letterSpacing = 1.2.sp, color = C.ink2)
val heading get() = TextStyle(fontFamily = Serif, fontSize = 26.sp, color = C.ink, lineHeight = 28.sp)
val body get() = TextStyle(fontFamily = Text, fontSize = 16.sp, color = C.ink, lineHeight = 21.sp)

@Composable
fun FolioTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = lightColorScheme(primary = C.leather, background = C.wood, surface = C.paper, onSurface = C.ink), content = content)
}
