package app.folio.ui

import app.folio.domain.MoodSpec
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.draw.clip
import app.folio.domain.Mood
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import app.folio.Remind
import app.folio.data.Library
import app.folio.data.Profile
import app.folio.data.today
import app.folio.domain.Kind
import app.folio.domain.L
import app.folio.domain.Marks
import app.folio.domain.plural
import java.security.MessageDigest
import java.time.LocalDate
import java.time.format.DateTimeFormatter

fun pinHash(pin: String): String = MessageDigest.getInstance("SHA-256").digest(("folio:" + pin).toByteArray()).joinToString("") { "%02x".format(it) }

/* ============ the lock ============ */

/** The clasp on the diary: four digits, or the fingerprint. */
@Composable
fun LockScreen(p: Profile, open: () -> Unit) {
    val ctx = LocalContext.current
    var typed by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    fun bio() {
        val act = ctx as? FragmentActivity ?: return
        if (BiometricManager.from(ctx).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) != BiometricManager.BIOMETRIC_SUCCESS) return
        BiometricPrompt(act, ContextCompat.getMainExecutor(ctx), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult) = open()
        }).authenticate(BiometricPrompt.PromptInfo.Builder().setTitle(L("Фолиант", "Folio")).setSubtitle(L("Откройте застёжку", "Undo the clasp"))
            .setNegativeButtonText(L("ввести код", "use the code")).setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK).build())
    }
    LaunchedEffect(Unit) { if (p.bio) bio() }
    LaunchedEffect(typed) {
        if (typed.length == 4) {
            if (pinHash(typed) == p.pin) open() else { wrong = true; kotlinx.coroutines.delay(500); typed = ""; }
        }
    }
    Box(Modifier.fillMaxSize().background(C.wood), contentAlignment = Alignment.Center) {
        Image(painterResource(Art.shelf), null, Modifier.fillMaxSize().alpha(.35f), contentScale = ContentScale.Crop)
        Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            BookArt(Kind.ELDER, 3, null, Modifier.size(150.dp))
            BasicText(L("Книги спят под замком", "The books sleep under lock"), Modifier.padding(top = 8.dp), style = TextStyle(fontFamily = Serif, fontSize = 24.sp, color = C.cream))
            BasicText(if (wrong) L("не тот код – попробуйте ещё", "wrong code – try again") else L("введите код застёжки", "enter the clasp code"),
                style = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = if (wrong) Color(0xFFE8907A) else Color(0xFFD9C8A8)))
            Row(Modifier.padding(vertical = 18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                (0 until 4).forEach { i ->
                    Box(Modifier.size(18.dp).border(2.dp, Color(0xFFC99A2E), CircleShape).background(if (i < typed.length) Color(0xFFC99A2E) else Color.Transparent, CircleShape))
                }
            }
            Pad({ d -> wrong = false; if (typed.length < 4) typed += d }, { typed = typed.dropLast(1) }, if (p.bio) ({ bio() }) else null)
        }
    }
}

@Composable
private fun Pad(digit: (String) -> Unit, back: () -> Unit, bio: (() -> Unit)?) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf(if (bio != null) "☝" else "", "0", "⌫")).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                row.forEach { k ->
                    Box(Modifier.size(70.dp).alpha(if (k.isEmpty()) 0f else 1f).shadow(if (k.isEmpty()) 0.dp else 4.dp, CircleShape)
                        .background(Brush.radialGradient(listOf(Color(0xFF8E3A2E), Color(0xFF5A1A14))), CircleShape).border(1.5.dp, Color(0xFFC99A2E), CircleShape)
                        .clickable(enabled = k.isNotEmpty()) { when (k) { "⌫" -> back(); "☝" -> bio?.invoke(); else -> digit(k) } }, contentAlignment = Alignment.Center) {
                        BasicText(k, style = TextStyle(fontFamily = Plate, fontSize = 26.sp, color = Color(0xFFF6DDA0)))
                    }
                }
            }
        }
    }
}

/* ============ settings: reminder, lock, feeding, copies ============ */

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiarySettings(app: App, part: String) {
    val ctx = LocalContext.current
    val p = app.profile
    // the reminder
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    var inks by remember { mutableStateOf(false) }
    if (part == "diary") {
    FieldLabel(L("Чернила настроений", "Inks of moods"), L("свои настроения и их цвета", "your own moods and their colours"))
    Row(Modifier.fillMaxWidth().border(1.dp, Color(0x557A5028), RoundedCornerShape(6.dp)).clickable { inks = true }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy((-3).dp)) { Mood.entries.take(10).forEach { Bottle(Color(it.color), Modifier.size(18.dp, 22.dp)) } }
        BasicText(L("изменить ›", "change ›"), style = TextStyle(fontFamily = Hand, fontSize = 16.sp, color = C.leather))
    }
    if (inks) MoodDialog(app) { inks = false }
    }
    if (part == "diary") {
    FieldLabel(L("Вечернее напоминание", "Evening reminder"), L("книга позовёт, если сегодня ещё ничего не записано", "a book calls if nothing was written today"))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        (listOf(-1) + listOf(9 * 60, 13 * 60, 19 * 60, 20 * 60, 21 * 60, 22 * 60, 23 * 60)).forEach { m ->
            val on = p.remind == m
            BasicText(if (m < 0) L("ВЫКЛ", "OFF") else "%d:%02d".format(m / 60, m % 60), Modifier.background(if (on) C.leather else Color(0xFFD8C8A2), RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp))
                .clickable {
                    if (m >= 0 && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                        askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                    Remind.set(ctx, m); app.run { setProfile { it.copy(remind = m) } }
                }.padding(horizontal = 10.dp, vertical = 6.dp),
                style = TextStyle(fontFamily = Plate, fontSize = 13.sp, color = if (on) Color(0xFFF3DCA0) else Color(0xFF3A2A20)))
        }
    }
    }
    // the lock
    var setting by remember { mutableStateOf<String?>(null) }
    var first by remember { mutableStateOf("") }
    if (part == "diary") {
    FieldLabel(L("Застёжка", "The clasp"), L("код из 4 цифр при входе", "a 4-digit code to open the app"))
    if (setting != null) {
        BasicText(if (first.isEmpty()) L("Придумайте код: ${setting!!.length}/4", "Choose a code: ${setting!!.length}/4") else L("Повторите код: ${setting!!.length}/4", "Repeat it: ${setting!!.length}/4"),
            style = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = C.ink))
        Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            (0 until 4).forEach { i -> Box(Modifier.size(14.dp).border(2.dp, C.leather, CircleShape).background(if (i < setting!!.length) C.leather else Color.Transparent, CircleShape)) }
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Pad({ d ->
                val s = setting!! + d
                if (s.length < 4) setting = s
                else if (first.isEmpty()) { first = s; setting = "" }
                else if (s == first) { app.run { setProfile { it.copy(pin = pinHash(s)) } }; app.toast(L("Застёжка закрыта: код при входе", "The clasp is set"), Art.tool[11]); setting = null; first = "" }
                else { app.toast(L("Коды не совпали – ещё раз", "The codes differ – again"), null); setting = ""; first = "" }
            }, { setting = setting!!.dropLast(1) }, null)
        }
        LinkText(L("отмена", "cancel")) { setting = null; first = "" }
    } else if (p.pin == null) LinkText(L("Поставить код", "Set a code")) { setting = ""; first = "" }
    else {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LinkText(L("сменить код", "change")) { setting = ""; first = "" }
            LinkText(L("снять застёжку", "remove")) { app.run { setProfile { it.copy(pin = null, bio = false) } } }
        }
        val canBio = BiometricManager.from(ctx).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS
        if (canBio) Seg(listOf("on" to L("и отпечатком", "fingerprint too"), "off" to L("только код", "code only")), if (p.bio) "on" else "off") { v -> app.run { setProfile { it.copy(bio = v == "on") } } }
    }
    }
    // feeding
    if (part == "shelf") {
    FieldLabel(L("Когда книга ест страницу", "When a book eats a page"))
    Seg(listOf("full" to L("показывать сцену", "show the scene"), "quick" to L("коротко", "briefly")), if (p.quick) "quick" else "full") { v -> app.run { setProfile { it.copy(quick = v == "quick") } } }
    }
    // copies
    val backupTo = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { u ->
        u?.let { app.run { runCatching { backup(it) }.onSuccess { app.toast(L("Копия сохранена", "Copy saved"), Art.tool[12]) }.onFailure { app.toast(L("Не получилось сохранить", "Couldn't save"), null) } } }
    }
    val mdTo = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { u ->
        u?.let { app.run { runCatching { markdown(it) }.onSuccess { app.toast(L("Тексты выгружены", "Texts exported"), Art.tool[12]) }.onFailure { app.toast(L("Не получилось", "Failed"), null) } } }
    }
    var confirm by remember { mutableStateOf(false) }
    val restoreFrom = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        u?.let { app.run { val n = runCatching { restore(it) }.getOrNull(); app.toast(n?.let { c -> L("Восстановлено: $c ${plural(c, "страница", "страницы", "страниц")}", "Restored: $c pages") } ?: L("Это не копия Фолианта", "Not a Folio copy"), Art.tool[12]) } }
    }
    if (part == "diary") {
    FieldLabel(L("Копия библиотеки", "Library copy"), L("всё в одном файле: книги, страницы, фото, голос", "everything in one file: books, pages, photos, voice"))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        LinkText(L("сохранить в файл", "save to a file")) { backupTo.launch("folio-${LocalDate.now()}.zip") }
        LinkText(L("восстановить", "restore")) { confirm = true }
    }
    if (confirm) {
        BasicText(L("Восстановление заменит всё, что сейчас на полке, содержимым файла.", "Restoring replaces everything on the shelf with the file's contents."), style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = Color(0xFFA8322A)))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LinkText(L("выбрать файл", "pick the file")) { confirm = false; restoreFrom.launch(arrayOf("application/zip", "application/octet-stream")) }
            LinkText(L("отмена", "cancel")) { confirm = false }
        }
    }
    LinkText(L("выгрузить тексты в Markdown", "export texts as Markdown")) { mdTo.launch("folio-texts-${LocalDate.now()}.zip") }
    }
}

/* ============ the shop: lettering and paper for a book ============ */

const val PRICE_FONT = 40
const val PRICE_PAPER = 30

/** A book's dress: any other kind's lettering or paper, bought once with drops and then free for every book. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StyleSheet(app: App, id: String) {
    val b = app.shelf.book(id) ?: return
    val kind = Kind.of(b.kind)
    val owned = app.profile.owned
    val look = bookLook(b, kind)
    SheetTitle(L("Оформление", "The book's dress"), app.shelf.name(id))
    // a sample of how the page looks now
    Box(Modifier.fillMaxWidth().height(120.dp).shadow(3.dp).background(Color.White)) {
        Image(painterResource(paperOf(b, kind)), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Veil()
        Column(Modifier.padding(start = 28.dp, end = 24.dp, top = 16.dp)) {
            BasicText(L("Первый снег", "First snow"), style = TextStyle(fontFamily = look.title, fontSize = 24.sp, color = C.ink))
            BasicText(L("Проснулись, а за окном всё белое. Пили какао у окна.", "We woke and everything outside was white."), style = TextStyle(fontFamily = look.body, fontSize = look.bodySize, color = C.ink,
                fontStyle = if (look.italic) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal), maxLines = 2)
        }
    }
    FieldLabel(L("Длинные записи", "Long entries"), L("листать вбок, как страницы книги, или прокручивать вверх и вниз", "turn sideways like book pages, or scroll up and down"))
    Seg(listOf("turn" to L("листать", "turn"), "scroll" to L("прокручивать", "scroll")), if (b.id in app.profile.scroll) "scroll" else "turn") { v ->
        app.run { setProfile { it.copy(scroll = if (v == "scroll") it.scroll + b.id else it.scroll - b.id) } }
    }
    BasicText(L("у вас ${app.profile.ink} капель · купленное подходит любой книге", "you have ${app.profile.ink} drops · what you buy suits any book"), Modifier.padding(top = 18.dp), style = hand)
    FieldLabel(L("Почерк", "Lettering"), "$PRICE_FONT " + L("капель", "drops"))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 3) {
        Kind.entries.forEach { k ->
            val mine = k == kind; val has = mine || "font:${k.id}" in owned; val on = (b.font ?: kind.id) == k.id
            val l = BookLook.of(k)
            Column(Modifier.weight(1f).height(84.dp).background(if (on) Color(0x1A785028) else Color.Transparent, RoundedCornerShape(6.dp))
                .border(if (on) 2.dp else 1.dp, if (on) C.leather else Color(0x557A5028), RoundedCornerShape(6.dp)).clickable {
                    app.run {
                        if (has || buy("font:${k.id}", PRICE_FONT)) saveBook(b.copy(font = if (mine) null else k.id))
                        else app.toast(L("Не хватает капель: нужно $PRICE_FONT", "Not enough drops: $PRICE_FONT needed"), Art.tool[7])
                    }
                }.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                BasicText(L("Аа Бб", "Aa Bb"), style = TextStyle(fontFamily = l.title, fontSize = 24.sp, color = C.ink))
                BasicText(if (mine) L("свой", "its own") else if (has) L("куплен", "owned") else "◉ $PRICE_FONT", style = TextStyle(fontFamily = Hand, fontSize = 13.sp, color = if (has) C.green else C.leather))
            }
        }
    }
    FieldLabel(L("Бумага", "Paper"), "$PRICE_PAPER " + L("капель", "drops"))
    Kind.entries.chunked(3).forEach { row -> Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        row.forEach { k ->
            val mine = k == kind; val has = mine || "paper:${k.id}" in owned; val on = (b.paper ?: kind.id) == k.id
            Box(Modifier.weight(1f).height(84.dp).border(if (on) 3.dp else 1.dp, if (on) C.leather else Color(0x557A5028), RoundedCornerShape(6.dp)).padding(3.dp).clickable {
                app.run {
                    if (has || buy("paper:${k.id}", PRICE_PAPER)) saveBook(b.copy(paper = if (mine) null else k.id))
                    else app.toast(L("Не хватает капель: нужно $PRICE_PAPER", "Not enough drops: $PRICE_PAPER needed"), Art.tool[7])
                }
            }, contentAlignment = Alignment.BottomCenter) {
                Image(painterResource(Art.paper.getValue(k.id)), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                BasicText(if (mine) L("своя", "its own") else if (has) L("куплена", "owned") else "◉ $PRICE_PAPER", Modifier.padding(4.dp).background(Color(0xE6F3E9D2), RoundedCornerShape(8.dp)).padding(horizontal = 6.dp),
                    style = TextStyle(fontFamily = Hand, fontSize = 13.sp, color = if (has) C.green else C.leather))
            }
        }
    } }
    // ruled paper: the red margins may go
    if (Margins.has(b, kind)) {
        val clean = b.id in app.profile.clean
        FieldLabel(L("Красные поля", "Red margins"), L("с полями текст держится между линиями", "with margins the text keeps between the lines"))
        Seg(listOf("keep" to L("оставить", "keep"), "off" to L("убрать", "remove")), if (clean) "off" else "keep") { v ->
            app.run { setProfile { it.copy(clean = if (v == "off") it.clean + b.id else it.clean - b.id) } }
        }
    }
}

/* ============ the wax seal: a letter to one's future self ============ */

/** Seals a page until a chosen day: the text is hidden under wax till then. */
@Composable
fun SealSheet(app: App, pageId: Long) {
    val p = app.shelf.page(pageId) ?: return
    val fmt = DateTimeFormatter.ofPattern("d MMMM yyyy", java.util.Locale(L("ru", "en")))
    SheetTitle(L("Запечатать страницу", "Seal the page"), "«${p.title}»")
    BasicText(L("Страница ляжет в книгу под сургучом: до выбранного дня её не прочесть – ни вам, ни Чарам. Письмо самому себе в будущее.",
        "The page goes under wax: nobody – not you, not the spells – reads it before the day. A letter to your future self."), style = body)
    BasicText(L("Сургуч стоит ${Library.SEAL} капель · у вас ${app.profile.ink}", "Wax costs ${Library.SEAL} drops · you have ${app.profile.ink}"),
        Modifier.padding(top = 6.dp), style = hand)
    val now = LocalDate.now()
    listOf(
        L("через месяц", "in a month") to now.plusMonths(1), L("через полгода", "in half a year") to now.plusMonths(6),
        L("через год", "in a year") to now.plusYears(1), L("в новый год", "on New Year") to LocalDate.of(now.year + 1, 1, 1),
        L("через пять лет", "in five years") to now.plusYears(5),
    ).forEach { (t, d) ->
        Row(Modifier.fillMaxWidth().padding(top = 8.dp).border(1.dp, Color(0x557A5028), RoundedCornerShape(6.dp)).clickable(enabled = app.profile.ink >= Library.SEAL) {
            app.sheet(null)
            app.run { if (seal(p, d.toEpochDay())) app.toast(L("Запечатано до ${d.format(fmt)}", "Sealed until ${d.format(fmt)}"), Art.tool[10]) }
        }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(Art.tool[10]), null, Modifier.size(30.dp))
            BasicText(t, Modifier.padding(start = 10.dp).weight(1f), style = TextStyle(fontFamily = Serif, fontSize = 18.sp, color = C.ink))
            BasicText(d.format(fmt), style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.ink2))
        }
    }
}

/** What a sealed page shows in the book: an envelope with wax and the day it opens. */
@Composable
fun SealedLeaf(p: app.folio.data.PageRow, look: BookLook) {
    val fmt = DateTimeFormatter.ofPattern("d MMMM yyyy", java.util.Locale(L("ru", "en")))
    Column(Modifier.fillMaxSize().padding(30.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        BasicText(p.title, style = TextStyle(fontFamily = look.title, fontSize = 26.sp, color = C.ink, textAlign = TextAlign.Center))
        Box(Modifier.padding(vertical = 20.dp).width(230.dp).height(150.dp).rotate(-2f).shadow(6.dp).background(Color(0xFFEDE0C2)), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val c = Color(0x557A5028)
                drawLine(c, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(size.width / 2, size.height * .58f), 2f)
                drawLine(c, androidx.compose.ui.geometry.Offset(size.width, 0f), androidx.compose.ui.geometry.Offset(size.width / 2, size.height * .58f), 2f)
            }
            Image(painterResource(Art.tool[10]), null, Modifier.padding(top = 20.dp).size(62.dp))
        }
        BasicText(L("запечатано", "sealed"), style = TextStyle(fontFamily = Plate, fontSize = 13.sp, letterSpacing = 3.sp, color = look.accent))
        BasicText(L("вскрыть можно ${LocalDate.ofEpochDay(p.sealed ?: today()).format(fmt)}", "opens on ${LocalDate.ofEpochDay(p.sealed ?: today()).format(fmt)}"),
            style = TextStyle(fontFamily = Hand, fontSize = 18.sp, color = C.ink2))
        val left = (p.sealed ?: today()) - today()
        BasicText(L("ещё $left ${plural(left.toInt(), "день", "дня", "дней")}", "$left days to go"), style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.ink2))
    }
}

/* ---- the owner's inks: moods recoloured, renamed, hidden or mixed anew ---- */

/** Muted inks that sit well on old paper. */
private val INKS = listOf(
    0xFFC99A2E, 0xFFB5762C, 0xFFA4502E, 0xFF8E2F2A, 0xFFB0707A, 0xFF9A4E6E, 0xFF6B4A6E, 0xFF4E4A7A,
    0xFF4B6584, 0xFF2F6A7A, 0xFF3F7A6E, 0xFF3F6B52, 0xFF667A3A, 0xFF8A6A45, 0xFF7D766C, 0xFF3A3532,
)

/** The ink room, as a full-screen leaf over whatever was open: pick a mood, change it, or mix a new one. */
@Composable
fun MoodDialog(app: App, close: () -> Unit) {
    androidx.compose.ui.window.Dialog(close, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.widthIn(max = 700.dp).fillMaxWidth(.94f).fillMaxHeight(.9f).clip(RoundedCornerShape(6.dp))) {
            Image(painterResource(Art.paper.getValue("elder")), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Veil()
            MoodEditor(app, close)
        }
    }
}

@Composable
fun MoodEditor(app: App, close: () -> Unit) {
    val specs = app.profile.moods
    val hidden = Mood.base.filter { b -> specs.any { it.id == b.id && it.hidden } }
    var sel by remember { mutableStateOf<Mood?>(null) }
    var name by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(0xFF8A6A45L) }
    fun pick(m: Mood?) { sel = m; name = m?.title ?: ""; color = m?.color ?: INKS.random() }
    fun save(f: (List<MoodSpec>) -> List<MoodSpec>) = app.run { setProfile { it.copy(moods = f(it.moods)) } }
    val used = app.shelf.pages.groupingBy { it.mood }.eachCount()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 20.dp)) {
        BasicText(L("Чернила настроений", "Inks of moods"), style = TextStyle(fontFamily = Serif, fontSize = 26.sp, color = C.ink))
        BasicText(L("Каждое настроение – свои чернила. Перекрасьте любое, назовите по-своему или смешайте новое.",
            "Every mood is its own ink. Recolour one, rename it, or mix a new one."), Modifier.padding(top = 4.dp, bottom = 10.dp), style = hand)
        // the inkstand: every mood as a bottle, the chosen one lifted
        Mood.entries.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                row.forEach { m ->
                    val on = sel == m
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(if (on) Color(m.color).copy(alpha = .16f) else Color.Transparent)
                        .clickable { pick(m) }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Bottle(Color(if (on) color else m.color), Modifier.size(30.dp, 36.dp).graphicsLayer { translationY = if (on) -4.dp.toPx() else 0f })
                        BasicText(if (on && name.isNotBlank()) name else m.title, style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = C.ink, textAlign = TextAlign.Center), maxLines = 1)
                        BasicText("${used[m.id] ?: 0}", style = TextStyle(fontFamily = Hand, fontSize = 11.sp, color = C.ink2))
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        BasicText(L("+ смешать новое", "+ mix a new one"), Modifier.fillMaxWidth().padding(top = 6.dp).border(1.dp, Color(0x557A5028), RoundedCornerShape(6.dp))
            .clickable { sel = Mood("own_" + System.currentTimeMillis(), INKS.random()); name = ""; color = sel!!.color }.padding(10.dp),
            style = TextStyle(fontFamily = Hand, fontSize = 16.sp, color = C.leather, textAlign = TextAlign.Center))
        if (hidden.isNotEmpty()) {
            BasicText(L("Спрятанные – нажмите, чтобы вернуть:", "Hidden – tap to bring back:"), Modifier.padding(top = 10.dp), style = hand)
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                hidden.forEach { m -> Row(Modifier.alpha(.6f).clickable { save { l -> l.filterNot { it.id == m.id } } }, verticalAlignment = Alignment.CenterVertically) {
                    Bottle(Color(m.color), Modifier.size(16.dp, 19.dp)); BasicText(" " + m.title, style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.ink))
                } }
            }
        }
        val s = sel
        if (s != null) {
            val isNew = Mood.entries.none { it.id == s.id }
            Box(Modifier.fillMaxWidth().padding(top = 14.dp).height(1.dp).background(Color(0x557A5028)))
            FieldLabel(if (isNew) L("Новое настроение", "New mood") else L("Настроение «${s.title}»", "Mood «${s.title}»"))
            Line(name, L("как его назвать", "its name"), null, { name = it.take(18) })
            BasicText(L("Цвет чернил", "Ink colour"), Modifier.padding(top = 10.dp, bottom = 4.dp), style = hand)
            INKS.chunked(8).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    row.forEach { c ->
                        Box(Modifier.size(30.dp).clip(androidx.compose.foundation.shape.CircleShape).background(Color(c))
                            .border(if (c == color) 3.dp else 0.dp, if (c == color) C.ink else Color.Transparent, androidx.compose.foundation.shape.CircleShape).clickable { color = c })
                    }
                }
            }
            // any hue at all: drag along the strip, then along the shade
            BasicText(L("или своё – проведите по полоскам", "or your own – slide along the strips"), Modifier.padding(top = 8.dp, bottom = 4.dp), style = hand)
            val hsv = remember(color) { FloatArray(3).also { android.graphics.Color.colorToHSV(color.toInt(), it) } }
            Strip({ f -> android.graphics.Color.HSVToColor(floatArrayOf(f * 360f, .55f, .62f)) }, hsv[0] / 360f) { f ->
                color = android.graphics.Color.HSVToColor(floatArrayOf(f * 360f, hsv[1].coerceAtLeast(.3f), hsv[2].coerceIn(.3f, .8f))).toLong() and 0xFFFFFFFFL
            }
            Strip({ f -> android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], .25f + f * .5f, .85f - f * .6f)) }, ((.85f - hsv[2]) / .6f).coerceIn(0f, 1f)) { f ->
                color = android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], .25f + f * .5f, .85f - f * .6f)).toLong() and 0xFFFFFFFFL
            }
            // how a page reads in it
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(contentAlignment = Alignment.Center) {
                    Blot(Color(color), Modifier.size(64.dp, 48.dp), 7)
                    BasicText(name.ifBlank { "…" }, style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = Color.White.copy(alpha = .92f)), maxLines = 1)
                }
                BasicText(L("Так будет подписана страница", "That's how a page is signed"), Modifier.padding(start = 10.dp), style = TextStyle(fontFamily = Serif, fontSize = 16.sp, color = Color(color)))
            }
            Spacer(Modifier.height(12.dp))
            BigButton(L("Сохранить", "Save"), enabled = name.isNotBlank()) {
                val spec = MoodSpec(s.id, if (!s.own && name.trim() == Mood.base.first { it.id == s.id }.title) "" else name.trim(), color)
                save { l -> l.filterNot { it.id == s.id } + spec }; sel = null
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally)) {
                if (!isNew && !s.own && specs.any { it.id == s.id }) BasicText(L("↺ как было", "↺ as it was"), Modifier.clickable { save { l -> l.filterNot { it.id == s.id } }; sel = null }, style = hand)
                if (!isNew) BasicText(if (s.own) L("убрать", "remove") else L("спрятать", "hide"), Modifier.clickable {
                    save { l -> l.filterNot { it.id == s.id } + MoodSpec(s.id, if (s.own) s.title else "", s.color, hidden = true) }; sel = null
                }, style = hand)
                BasicText(L("отмена", "cancel"), Modifier.clickable { sel = null }, style = hand)
            }
            if (!isNew && (used[s.id] ?: 0) > 0) BasicText(L("Уже написанные страницы сохранят цвет, даже если настроение убрать.", "Pages already written keep their ink even if the mood is removed."),
                Modifier.fillMaxWidth().padding(top = 6.dp), style = TextStyle(fontFamily = Hand, fontSize = 13.sp, color = C.ink2, textAlign = TextAlign.Center))
        }
        Spacer(Modifier.height(16.dp))
        BasicText(L("Закрыть", "Close"), Modifier.align(Alignment.CenterHorizontally).clickable(onClick = close).padding(10.dp), style = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = C.leather))
    }
}

/** A strip of colour with a marker: tap or drag along it. */
@Composable
private fun Strip(at: (Float) -> Int, value: Float, onPick: (Float) -> Unit) {
    var w by remember { mutableStateOf(1f) }
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(26.dp).onSizeChanged { w = it.width.toFloat() }
        .pointerInput(Unit) {
            awaitEachGesture {
                val d = awaitFirstDown(); onPick((d.position.x / w).coerceIn(0f, 1f)); d.consume()
                do { val e = awaitPointerEvent(); e.changes.forEach { c -> onPick((c.position.x / w).coerceIn(0f, 1f)); c.consume() } } while (e.changes.any { it.pressed })
            }
        }) {
        val n = 48
        for (i in 0 until n) drawRect(Color(at(i / (n - 1f))), Offset(size.width * i / n, 4f), androidx.compose.ui.geometry.Size(size.width / n + 1, size.height - 8f))
        val x = size.width * value
        drawRoundRect(Color.White, Offset(x - 5f, 0f), androidx.compose.ui.geometry.Size(10f, size.height), androidx.compose.ui.geometry.CornerRadius(4f))
        drawRoundRect(C.ink, Offset(x - 5f, 0f), androidx.compose.ui.geometry.Size(10f, size.height), androidx.compose.ui.geometry.CornerRadius(4f), style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
    }
}

/* ---- red threads: tie a page to others by picking them, not by typing titles ---- */

/** Every page of every book, with a search; tap one to tie or untie a thread. */
@Composable
fun ThreadDialog(app: App, self: Long?, tied: Set<Long>, toggle: (Long, Boolean) -> Unit, close: () -> Unit) {
    var q by remember { mutableStateOf("") }
    // the order is set once: rows never jump under the finger while tying
    val first = remember { tied }
    val fmt = remember { DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale(L("ru", "en"))) }
    androidx.compose.ui.window.Dialog(close, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.widthIn(max = 700.dp).fillMaxWidth(.94f).fillMaxHeight(.9f).clip(RoundedCornerShape(6.dp))) {
            Image(painterResource(Art.paper.getValue("elder")), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Veil()
            Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(Art.ui[2]), null, Modifier.size(40.dp))
                    Column(Modifier.padding(start = 8.dp)) {
                        BasicText(L("Провести нить", "Tie a thread"), style = TextStyle(fontFamily = Serif, fontSize = 24.sp, color = C.ink))
                        BasicText(L("нажмите на страницу – нить свяжет их; ещё раз – развяжет", "tap a page to tie it; tap again to untie"), style = hand)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Line(q, L("найти по названию или словам", "find by title or words"), null, { q = it })
                val pages = app.shelf.pages.filter { it.id != self && it.id > 0 }
                    .filter { p -> q.isBlank() || p.title.contains(q.trim(), true) || (!p.isSealed() && Marks.plain(p.text).contains(q.trim(), true)) }
                    .sortedWith(compareByDescending<app.folio.data.PageRow> { it.id in first }.thenByDescending { it.day })
                androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f).padding(top = 6.dp)) {
                    items(pages.size) { i ->
                        val p = pages[i]; val on = p.id in tied
                        Row(Modifier.fillMaxWidth().clickable { toggle(p.id, !on) }.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            // a spool: full when tied, a bare reel when not
                            Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
                                if (on) Image(painterResource(Art.ui[2]), null, Modifier.size(26.dp))
                                else Box(Modifier.size(14.dp).border(1.5.dp, Color(0x777A5028), androidx.compose.foundation.shape.CircleShape))
                            }
                            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                                BasicText("«${p.title.ifBlank { L("без названия", "untitled") }}»", style = TextStyle(fontFamily = Serif, fontSize = 17.sp, color = if (on) Color(0xFFA8322A) else C.ink), maxLines = 1)
                                BasicText(app.shelf.name(p.book) + " · " + java.time.LocalDate.ofEpochDay(p.day).format(fmt), style = TextStyle(fontFamily = Hand, fontSize = 13.sp, color = C.ink2))
                            }
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x337A5028)))
                    }
                }
                if (pages.isEmpty()) BasicText(L("Ничего не нашлось", "Nothing found"), Modifier.padding(16.dp), style = hand)
                BigButton(L("Готово", "Done"), onClick = close)
            }
        }
    }
}

/** While a «[[…» is left open in the text, pages whose titles fit; tapping one closes the brackets. */
@Composable
fun ThreadHints(app: App, text: String, self: Long?, pick: (String) -> Unit) {
    val open = text.lastIndexOf("[[")
    if (open < 0 || text.indexOf("]]", open) >= 0) return
    val part = text.substring(open + 2)
    if (part.contains('\n') || part.length > 40) return
    val fits = app.shelf.pages.filter { it.id != self && it.title.isNotBlank() && it.title.contains(part.trim(), true) }.sortedByDescending { it.day }.take(6)
    if (fits.isEmpty()) return
    androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        fits.forEach { p ->
            Row(Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0x22A8322A)).border(1.dp, Color(0x66A8322A), RoundedCornerShape(12.dp))
                .clickable { pick(text.substring(0, open) + "[[" + p.title + "]] ") }.padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(Art.ui[2]), null, Modifier.size(16.dp))
                BasicText(" " + p.title, style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = Color(0xFFA8322A)), maxLines = 1)
            }
        }
    }
}
