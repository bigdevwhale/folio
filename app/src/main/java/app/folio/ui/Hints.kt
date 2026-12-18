package app.folio.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.folio.domain.L
import kotlinx.coroutines.delay

/** A short first-visit note for each screen: what it is and the one gesture worth knowing. */
class Hint(val key: String, val img: Int, val title: String, val text: String)

fun hintFor(key: String): Hint? = when (key) {
    "shelf" -> Hint(key, Art.tool[0], L("Это ваша полка", "This is your shelf"),
        L("Книги живые: тап – открыть, долгое нажатие – формуляр книги. Перо внизу – новая страница: книга её съест и заплатит каплями.",
          "The books are alive: tap to open, long-press for the book's card. The quill below writes a page – the book eats it and pays in drops."))
    "book" -> Hint(key, Art.tool[13], L("Листайте, как бумажную", "Turn it like paper"),
        L("Потяните страницу в сторону – она загнётся. Сверху главы и указатель, в «⋯» – правка, открытка и формуляр.",
          "Drag a page sideways and it curls over. Chapters and the index are on top; «⋯» holds editing, postcards and the book's card."))
    "write" -> Hint(key, Art.tool[1], L("Новая страница", "A new page"),
        L("Пары строк хватит. Выберите цвет настроения – им страница и напишется. Фото, голос и рисунок – по желанию.",
          "A couple of lines will do. Pick a mood – the page is written in its ink. A photo, voice or drawing if you like."))
    "ledger" -> Hint(key, Art.tool[8], L("Опись – все страницы разом", "The ledger – every page at once"),
        L("Ищите по любому слову. Долгое нажатие выделяет несколько строк – их можно переложить в другую книгу.",
          "Search by any word. Long-press to pick several rows and move them to another book."))
    "spells" -> Hint(key, Art.tool[12], L("Соберите сборник", "Gather a collection"),
        L("Тапните людей, чернила или места – слова лягут в круг. Потом нажмите печать «Произнести».",
          "Tap people, inks or places – the words go into the circle. Then press the seal «Cast»."))
    "plates" -> Hint(key, Art.vignette[18], L("Наклейки за привычки", "Plates for your habits"),
        L("Экслибрисы наклеиваются сами, когда вы ведёте книги. Тап по пустому – что нужно сделать. Ниже Переплётная.",
          "Bookplates paste themselves as you keep your books. Tap an empty one to see what it needs. The bindery is below."))
    else -> null
}

/** Shows [key]'s hint once, a moment after the screen opens; «понятно» or a tap puts it away for good. */
@Composable
fun FirstHint(app: App, key: String, modifier: Modifier) {
    val h = remember(key) { hintFor(key) } ?: return
    if (key in app.profile.seen) return
    var shown by remember(key) { mutableStateOf(false) }
    LaunchedEffect(key) { delay(700); shown = true }
    AnimatedVisibility(shown, modifier, enter = slideInVertically { it / 2 } + fadeIn(), exit = slideOutVertically { it / 2 } + fadeOut()) {
        Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
            Row(Modifier.padding(top = 10.dp).fillMaxWidth().rotate(-.6f).shadow(10.dp, RoundedCornerShape(3.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFF8EFD9), Color(0xFFEADBB7))), RoundedCornerShape(3.dp))
                .border(1.dp, Color(0x66A07A32), RoundedCornerShape(3.dp))
                .clickable { shown = false; app.run { setProfile { it.copy(seen = it.seen + key) } } }
                .padding(start = 12.dp, end = 14.dp, top = 14.dp, bottom = 10.dp), verticalAlignment = Alignment.Top) {
                Image(painterResource(h.img), null, Modifier.size(40.dp))
                Column(Modifier.padding(start = 10.dp).weight(1f)) {
                    BasicText(h.title, style = TextStyle(fontFamily = Serif, fontSize = 19.sp, color = C.inkFix))
                    BasicText(h.text, Modifier.padding(top = 2.dp), style = TextStyle(fontFamily = Hand, fontSize = 16.sp, color = C.ink2Fix, lineHeight = 18.sp))
                    BasicText(L("понятно", "got it"), Modifier.align(Alignment.End).padding(top = 4.dp), style = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = C.leather))
                }
            }
            // a wax seal pins the note
            Box(Modifier.align(Alignment.TopCenter).offset(y = 2.dp).size(20.dp).shadow(3.dp, CircleShape).background(Brush.radialGradient(listOf(Color(0xFFB0443A), Color(0xFF6A1E18))), CircleShape))
        }
    }
}
