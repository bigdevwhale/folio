package app.folio.ui

import app.folio.BuildConfig
import app.folio.setLanguage
import app.folio.data.Fields
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.aspectRatio
import app.folio.domain.pickVignette
import app.folio.data.PageRow
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.MediaRecorder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.folio.data.Draft
import app.folio.data.Fed
import app.folio.data.Library
import app.folio.data.MAX_PHOTOS
import app.folio.data.Shot
import app.folio.data.today
import app.folio.domain.Kind
import app.folio.domain.L
import app.folio.domain.Marks
import app.folio.domain.Levels
import app.folio.domain.Mood
import app.folio.domain.ROMAN
import app.folio.domain.plural
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import kotlinx.coroutines.delay
import java.io.File
import java.util.UUID

/** A paper sheet that slides up over a dark veil, sealed with red wax at the top. */
@Composable
fun SheetHost(open: Boolean, close: () -> Unit, writing: Boolean = false, content: @Composable () -> Unit) {
    AnimatedVisibility(open, enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) {
        Box(Modifier.fillMaxSize().background(Color(0x8C000000)).tapAway(close))
    }
    AnimatedVisibility(open, Modifier.fillMaxSize(), enter = slideInVertically(tween(320)) { it }, exit = slideOutVertically(tween(240)) { it }) {
        BoxWithConstraints(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.BottomCenter) {
            val footer = remember { mutableStateOf<(@Composable () -> Unit)?>(null) }
            val tablet = maxWidth >= 600.dp
            val split = writing && maxWidth >= 840.dp
            val shape = if (tablet) RoundedCornerShape(10.dp) else RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)
            val width = if (split) 1100.dp else 660.dp
            Box(Modifier.align(if (tablet) Alignment.Center else Alignment.BottomCenter)
                .widthIn(max = width).fillMaxWidth(if (tablet) .94f else 1f)
                .heightIn(max = if (tablet) 1040.dp else 760.dp).fillMaxHeight(.92f)) {
                Column(Modifier.fillMaxWidth().padding(top = 16.dp).shadow(16.dp, shape)
                    .background(C.paper, shape).tapAway {}) {
                    val scroll = rememberScrollState()
                    Column(Modifier.weight(1f, fill = false).then(if (split) Modifier else Modifier.verticalScroll(scroll))
                        .padding(horizontal = 16.dp, vertical = 18.dp)) {
                        androidx.compose.runtime.CompositionLocalProvider(LocalFooter provides footer, LocalSplitWriter provides split) { content() }
                        if (footer.value == null) Spacer(Modifier.navigationBarsPadding())
                    }
                    // a button that stays above the keyboard while the rest scrolls
                    footer.value?.let { f -> Box(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 620.dp).fillMaxWidth()
                        .navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 10.dp)) { f() } }
                }
                Seal(Modifier.align(Alignment.TopCenter))
            }
        }
    }
}

private val LocalSplitWriter = androidx.compose.runtime.staticCompositionLocalOf { false }

@Composable
private fun WriterColumns(page: @Composable () -> Unit, tools: @Composable () -> Unit) {
    if (LocalSplitWriter.current) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(Modifier.weight(1.35f).verticalScroll(rememberScrollState())) { page() }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { tools() }
        }
    } else {
        page()
        tools()
    }
}

/** Lets a sheet pin its main button under the scrolling part. */
val LocalFooter = androidx.compose.runtime.staticCompositionLocalOf<androidx.compose.runtime.MutableState<(@Composable () -> Unit)?>> { mutableStateOf(null) }

@Composable
private fun Seal(modifier: Modifier) {
    Box(modifier.size(34.dp).shadow(3.dp, CircleShape).background(Brush.radialGradient(listOf(Color(0xFFC0392B), Color(0xFF7A1F16))), CircleShape), contentAlignment = Alignment.Center) {
        BasicText("❦", style = TextStyle(fontSize = 15.sp, color = Color(0xFFE8A99A)))
    }
}

@Composable
fun SheetTitle(t: String, sub: String? = null) {
    BasicText(t, style = heading)
    sub?.let { BasicText(it, style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.ink2, lineHeight = 17.sp)) }
    Spacer(Modifier.height(6.dp))
}

@Composable
fun FieldLabel(t: String, extra: String? = null) {
    Column(Modifier.padding(top = 20.dp, bottom = 6.dp)) {
        BasicText(t.uppercase(), style = label)
        extra?.let { BasicText(it, style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = C.ink2, lineHeight = 15.sp)) }
    }
}

@Composable
fun Line(value: String, hint: String, icon: Int?, onChange: (String) -> Unit, size: Int = 18) = LineRow(value.isEmpty(), hint, icon, size) { style ->
    BasicTextField(value, onChange, Modifier.fillMaxWidth(), textStyle = style, cursorBrush = SolidColor(C.leather), singleLine = true)
}

/** A ruled line with an icon and a hint; [field] is what one writes in. */
@Composable
private fun LineRow(empty: Boolean, hint: String, icon: Int?, size: Int, field: @Composable (TextStyle) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        icon?.let { Image(painterResource(it), null, Modifier.size(26.dp).padding(end = 6.dp)) }
        Box(Modifier.weight(1f)) {
            if (empty) BasicText(hint, style = TextStyle(fontFamily = Serif, fontSize = size.sp, color = C.ink2.copy(alpha = .55f)))
            field(TextStyle(fontFamily = Serif, fontSize = size.sp, color = C.ink))
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x737A5028)))
}

/** What is typed as index words, split at the commas. */
fun tagsOf(typed: String): List<String> = typed.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()

/** The field keeps the text as typed: put together again from the words, it would lose the comma just typed. */
@Composable
fun TagsLine(tags: List<String>, onChange: (List<String>) -> Unit) {
    fun atEnd(words: List<String>) = words.joinToString(", ").let { TextFieldValue(it, TextRange(it.length)) }
    var typed by remember { mutableStateOf(atEnd(tags)) }
    // the words were changed from outside (a suggestion tapped, the draft thrown away): the pen goes to the end
    val shown = if (tagsOf(typed.text) == tags.distinct()) typed else atEnd(tags)
    LineRow(shown.text.isEmpty(), L("через запятую", "comma separated"), Art.tool[10], 18) { style ->
        BasicTextField(shown, { typed = it; onChange(tagsOf(it.text)) }, Modifier.fillMaxWidth(), textStyle = style, cursorBrush = SolidColor(C.leather), singleLine = true)
    }
}

@Composable
fun BigButton(t: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(Modifier.padding(top = 14.dp).fillMaxWidth().height(52.dp).alpha(if (enabled) 1f else .5f).shadow(4.dp, RoundedCornerShape(4.dp))
        .background(Brush.verticalGradient(listOf(Color(0xFF8E3A2E), Color(0xFF6A2018))), RoundedCornerShape(4.dp))
        .border(1.dp, Color(0xFFC99A2E), RoundedCornerShape(4.dp)).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        BasicText(t, Modifier.padding(horizontal = 12.dp), style = TextStyle(fontFamily = Serif, fontSize = 19.sp, color = Color(0xFFF6DDA0), textAlign = TextAlign.Center), maxLines = 1,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(12.sp, 19.sp))
    }
}

/* ============ writing a page ============ */

private fun saveBitmap(c: Context, uri: Uri, dir: File): String? = runCatching {
    val bmp = ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.contentResolver, uri)) { d, info, _ ->
        val s = maxOf(info.size.width, info.size.height); if (s > 1600) d.setTargetSampleSize(s / 1600)
        d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
    val f = File(dir, "${UUID.randomUUID()}.jpg")
    f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
    f.path
}.getOrNull()

private fun copyFile(c: Context, uri: Uri, dir: File, ext: String): String? = runCatching {
    val f = File(dir, "${UUID.randomUUID()}.$ext")
    c.contentResolver.openInputStream(uri)!!.use { i -> f.outputStream().use { i.copyTo(it) } }
    if (f.length() > 4_000_000) { f.delete(); null } else f.path
}.getOrNull()

const val MAX_FILE_MB = 25

/** Copies a picked file into media as <8 chars>-<its own name>; null if it is too big or can't be read. */
private fun keepFile(c: Context, uri: Uri, dir: File): String? = runCatching {
    val name = c.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { q -> if (q.moveToFirst()) q.getString(0) else null }
    val safe = (name ?: "file").replace(Regex("[\\\\/:*?\"<>|\\n\\r]"), "_").takeLast(80)
    val f = File(dir, UUID.randomUUID().toString().take(8) + "-" + safe)
    c.contentResolver.openInputStream(uri)!!.use { i -> f.outputStream().use { i.copyTo(it) } }
    if (f.length() > MAX_FILE_MB * 1_000_000L) { f.delete(); null } else f.path
}.getOrNull()

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WriteSheet(app: App, start: Draft, openDrawer: String? = null, restored: Boolean = false) {
    var d by remember(start) { mutableStateOf(start) }
    var pick by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(start.track != null || start.music.isNotEmpty() || (start.edit != null && (start.place.isNotEmpty() || start.hasPoint || start.people.isNotEmpty() || start.tags.isNotEmpty()))) }
    var drawer by remember { mutableStateOf(openDrawer?.substringBefore(':')) }
    var drawing by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf(false) }
    var stickerSet by remember { mutableIntStateOf(openDrawer?.substringAfter(':', "0")?.toIntOrNull() ?: 0) }
    var ownStickers by remember { mutableStateOf(Stickers.own(app.lib.media)) }
    var rec by remember { mutableStateOf<MediaRecorder?>(null) }
    var recStart by remember { mutableStateOf(0L) }
    // the text without its signs, and the marks beside it; the draft keeps both as one string
    val page = remember(start) { PageText(start.text) }
    var pens by remember { mutableStateOf(false) }
    fun penned() { d = d.copy(text = page.raw) }
    val live = remember(page.inks, C.dark) { marksLive(page.inks) }
    val ctx = LocalContext.current
    val kind = app.shelf.kind(d.book)
    val look = bookLook(app.shelf.book(d.book), kind)
    var full by remember { mutableStateOf(false) }
    var threads by remember { mutableStateOf(false) }
    var fresh by remember { mutableStateOf(restored) }
    // every change is kept, so nothing is lost if the sheet is closed by mistake
    LaunchedEffect(d) { delay(300); app.lib.saveDraft(d) }
    fun addShot(path: String) {
        if (d.shots.size < MAX_PHOTOS) d = d.withShots(d.shots + Shot(path))
        else app.toast(L("На странице уже пять фотографий", "The page already has five photos"), Art.tool[2])
    }
    val photoPick = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_PHOTOS)) { us ->
        val room = MAX_PHOTOS - d.shots.size
        us.take(room).forEach { u -> saveBitmap(ctx, u, app.lib.media)?.let { addShot(it) } }
        if (us.size > room) app.toast(L("На странице помещается пять фотографий, лишние не вклеены", "A page holds five photos; the rest were left out"), Art.tool[2])
    }
    val stickerPick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u ->
        u?.let { Stickers.make(ctx, it, app.lib.media) }?.let { d = d.copy(sticker = it); ownStickers = Stickers.own(app.lib.media); drawer = null }
    }
    // a song: copied into the book's own folder, its name used for the ticket if none was written
    val trackPick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        u ?: return@rememberLauncherForActivityResult
        val name = runCatching { ctx.contentResolver.query(u, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null } }.getOrNull()
        val ext = name?.substringAfterLast('.', "mp3")?.take(5) ?: "mp3"
        val f = runCatching { File(app.lib.media, "${UUID.randomUUID()}.$ext").also { out -> ctx.contentResolver.openInputStream(u)!!.use { i -> out.outputStream().use { i.copyTo(it) } } } }.getOrNull()
        if (f == null || f.length() > 40_000_000) { f?.delete(); app.toast(L("Песня не поместилась – файл больше 40 МБ", "The song is too big – over 40 MB"), null) }
        else d = d.copy(track = f.path, music = d.music.ifBlank { name?.substringBeforeLast('.').orEmpty() })
    }
    // a ticket, a PDF, any document: copied in under its own name, opened later from the page
    val filePick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { us ->
        us.forEach { u ->
            when (val f = keepFile(ctx, u, app.lib.media)) {
                null -> app.toast(L("Файл не поместился – больше ${MAX_FILE_MB} МБ", "The file is too big – over ${MAX_FILE_MB} MB"), null)
                else -> d = d.copy(files = d.files + f)
            }
        }
    }
    val gifPick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u -> u?.let { copyFile(ctx, it, app.lib.media, "gif") }?.let { d = d.copy(gif = it); drawer = null } }
    fun startRec() {
        val f = File(app.lib.media, "${UUID.randomUUID()}.m4a")
        runCatching {
            @Suppress("DEPRECATION") val r = MediaRecorder()
            r.setAudioSource(MediaRecorder.AudioSource.MIC); r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4); r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setOutputFile(f.path); r.prepare(); r.start(); rec = r; recStart = System.currentTimeMillis(); d = d.copy(audio = f.path)
        }
    }
    val micAsk = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) startRec() }
    fun stopRec() { rec?.let { runCatching { it.stop() }; it.release() }; rec = null; d = d.copy(voiceSec = ((System.currentTimeMillis() - recStart) / 1000).toInt().coerceAtLeast(1)) }
    fun feedNow() {
        if (rec != null) stopRec()
        val dd = d.copy(qday = d.edit == null && app.profile.qDone != today())
        full = false
        app.sheet(null)
        app.run { val f = feed(dd); if (dd.edit == null) app.fed(f) else app.toast(L("Страница исправлена", "Page saved"), Art.tool[0]) }
    }
    val footer = LocalFooter.current
    val feedLabel = if (d.edit != null) L("Сохранить", "Save") else L("Скормить ", "Feed it to ") + (app.shelf.book(d.book)?.name?.let { L("книге «$it»", "«$it»") } ?: kind.dative)
    androidx.compose.runtime.SideEffect { footer.value = {
        Column {
            // the pens stand above the keyboard as soon as some words are chosen
            if (pens || !page.value.selection.collapsed) Box(Modifier.padding(top = 8.dp)) { PenTray(page, ::penned) }
            BigButton(feedLabel, enabled = !d.empty && rec == null) { feedNow() }
        }
    } }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { footer.value = null } }

    WriterColumns(page = {
    SheetTitle(if (d.edit != null) L("Правка страницы", "Editing a page") else L("Новая страница", "A new page"))
    if (fresh) Row(Modifier.padding(bottom = 6.dp).fillMaxWidth().background(Color(0x22C99A2E), RoundedCornerShape(6.dp)).padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicText(L("Черновик сохранился – продолжаем с того же места.", "Your draft was kept – carry on."), Modifier.weight(1f), style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.ink))
        BasicText(L("начать заново", "start over"), Modifier.clickable { app.lib.saveDraft(null); d = Draft(d.book, d.chapter); page.put(""); fresh = false }.padding(start = 8.dp),
            style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.leather, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline))
    }
    // which book and chapter: one line, the shelf opens on tap
    Row(Modifier.clip(RoundedCornerShape(20.dp)).background(Color(0x1A785028)).clickable { pick = !pick }.padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        BookArt(kind, 1, app.shelf.book(d.book)?.cover, Modifier.size(34.dp))
        BasicText(app.shelf.name(d.book) + if (pick) " ▴" else " ▾", style = TextStyle(fontFamily = Hand, fontSize = 18.sp, color = C.leather))
    }
    ChapterControls(app, d.book, d.chapter) { d = d.copy(chapter = it) }
    if (pick) Column {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            app.shelf.books.forEach { b ->
                Column(Modifier.width(64.dp).alpha(if (b.id == d.book) 1f else .55f).clickable {
                    d = d.copy(book = b.id, chapter = app.shelf.chaptersOf(b.id).firstOrNull()?.id ?: 0); pick = false
                }, horizontalAlignment = Alignment.CenterHorizontally) {
                    BookArt(Kind.of(b.kind), if (b.id == d.book) 1 else 0, b.cover, Modifier.height(56.dp))
                    BasicText(app.shelf.name(b.id), style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = C.ink), maxLines = 1)
                }
            }
        }
        BasicText(L("${app.shelf.name(d.book)} любит ${kind.likes} – за это двойные капли", "${app.shelf.name(d.book)} likes ${kind.likes} – that earns double drops"), style = hand)
    }
    // the page itself, on the book's own paper
    Box(Modifier.padding(top = 16.dp).fillMaxWidth().heightIn(min = 250.dp).shadow(3.dp, RoundedCornerShape(2.dp)).clip(RoundedCornerShape(2.dp))) {
        Image(painterResource(paperOf(app.shelf.book(d.book), kind)), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        Veil()
        Column(Modifier.padding(start = 30.dp, end = 26.dp, top = 24.dp, bottom = 20.dp)) {
            Box {
                if (d.title.isEmpty()) BasicText(L("Заголовок", "Title"), style = TextStyle(fontFamily = look.title, fontSize = 22.sp, color = C.ink2.copy(alpha = .6f)))
                BasicTextField(d.title, { d = d.copy(title = it) }, Modifier.fillMaxWidth().padding(end = if (d.sticker != null) 50.dp else 0.dp), textStyle = TextStyle(fontFamily = look.title, fontSize = 22.sp, color = C.ink), cursorBrush = SolidColor(C.leather), keyboardOptions = Sentences)
            }
            // a pencil rule between the title and the text
            Box(Modifier.padding(top = 8.dp, bottom = 10.dp).fillMaxWidth(.5f).height(1.dp).background(Color(0x337A5028)))
            Box {
                if (page.value.text.isEmpty()) BasicText(kind.question, style = TextStyle(fontFamily = look.body, fontSize = 16.sp, color = C.ink2.copy(alpha = .6f)))
                BasicTextField(page.value, { page.type(it); penned() }, Modifier.fillMaxWidth().heightIn(min = if (LocalSplitWriter.current) 240.dp else 140.dp), textStyle = TextStyle(fontFamily = look.body, fontSize = 17.sp, color = C.ink, lineHeight = 24.sp), cursorBrush = SolidColor(C.leather),
                    visualTransformation = live, keyboardOptions = Sentences)
            }
            // what is glued in, shown as it will sit on the page; ✕ takes it off
            val shots = d.shots
            if (shots.isNotEmpty()) FlowRow(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val wide = if (shots.size == 1) 150.dp else 118.dp
                shots.forEachIndexed { i, shot -> picture(shot.path)?.let { painter -> androidx.compose.runtime.key(shot.path, i) {
                    Box {
                        Column(Modifier.padding(6.dp).rotate(if (i % 2 == 0) -2f else 1.6f).shadow(4.dp).background(Color(0xFFFBF6EA)).padding(6.dp).padding(bottom = 3.dp)) {
                            Image(painter, null, Modifier.width(wide).aspectRatio(1.15f), contentScale = ContentScale.Crop)
                            Box(Modifier.width(wide).padding(top = 3.dp)) {
                                val cap = TextStyle(fontFamily = Hand, fontSize = 13.sp, color = C.ink2Fix, textAlign = TextAlign.Center)
                                if (shot.caption.isEmpty()) BasicText(L("✎ подпись под фото", "✎ caption"), Modifier.fillMaxWidth(), style = cap.copy(color = C.ink2Fix.copy(alpha = .55f)), maxLines = 1)
                                BasicTextField(shot.caption, { v -> d = d.withShots(d.shots.mapIndexed { k, s -> if (k == i) s.copy(caption = v.replace("\n", " ").take(80)) else s }) }, Modifier.fillMaxWidth(), textStyle = cap,
                                    cursorBrush = SolidColor(C.leather), keyboardOptions = Sentences, maxLines = 2)
                            }
                        }
                        Box(Modifier.align(Alignment.TopEnd)) { Off { d = d.dropShot(i) } }
                    }
                } } }
            }
            d.drawing?.let { dr -> picture(dr)?.let { painter ->
                Box(Modifier.padding(top = 8.dp).align(Alignment.CenterHorizontally)) {
                    Image(painter, null, Modifier.size(150.dp))
                    Box(Modifier.align(Alignment.TopEnd)) { Off { d = d.copy(drawing = null) } }
                }
            } }
            d.gif?.let { g ->
                Box(Modifier.padding(top = 8.dp).align(Alignment.CenterHorizontally)) {
                    Gif(g, Modifier.padding(4.dp).size(150.dp, 116.dp).clip(RoundedCornerShape(50)).border(3.dp, Color(0xFFC99A2E), RoundedCornerShape(50)))
                    Box(Modifier.align(Alignment.TopEnd)) { Off { d = d.copy(gif = null) } }
                }
            }
            if (d.audio != null && rec == null) Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(Art.tool[4]), null, Modifier.size(30.dp))
                BasicText(L(" голос, ${d.voiceSec} с  ", " voice, ${d.voiceSec} s  "), style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.ink2))
                Off { d = d.copy(audio = null, voiceSec = 0) }
            }
            d.track?.let { t -> Box(Modifier.padding(top = 8.dp)) { MusicTicket(d.music.ifBlank { File(t).nameWithoutExtension }, t, look) } }
            d.files.forEach { f -> Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f, fill = false)) { FileTag(f, look) }
                Spacer(Modifier.width(6.dp))
                Off { d = d.copy(files = d.files - f) }
            } }
            if (rec != null) BasicText(L("● идёт запись… нажмите «стоп»", "● recording… tap «stop»"), Modifier.padding(top = 8.dp), style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = Color(0xFFB5403A)))
            ThreadHints(app, page.value.text, d.edit) { page.type(TextFieldValue(it, TextRange(it.length))); penned() }
            // threads picked from the list: the ones there already, plus new, minus cut
            val tied = ((d.edit?.let { app.shelf.linksOf(it) } ?: emptyList()) + d.links - d.cut.toSet()).toSet()
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(Art.ui[2]), null, Modifier.size(24.dp))
                BasicText(if (tied.isEmpty()) L(" провести нить к другой странице", " tie a thread to another page")
                    else " " + tied.mapNotNull { app.shelf.page(it)?.title }.joinToString(", ") { "«$it»" } + L("  · изменить", "  · change"),
                    Modifier.weight(1f).clickable { threads = true }.padding(vertical = 4.dp), style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = Color(0xFFA8322A)), maxLines = 2)
            }
            if (threads) ThreadDialog(app, d.edit, tied, { id, on ->
                d = if (on) d.copy(links = (d.links + id).distinct(), cut = d.cut - id) else d.copy(links = d.links - id, cut = (d.cut + id).distinct())
            }) { threads = false }
        }
        // the sticker sits on the corner of the page, as it will in the book
        d.sticker?.let { st -> sticker(app.lib.media, st)?.let { painter ->
            Box(Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp)) {
                Image(painter, null, Modifier.size(64.dp).rotate(8f))
                Box(Modifier.align(Alignment.TopEnd)) { Off { d = d.copy(sticker = null) } }
            }
        } }
    }
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicText(L("⤢ во весь экран", "⤢ full screen"), Modifier.clickable { full = true }.padding(vertical = 4.dp), style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.leather))
        Spacer(Modifier.weight(1f))
        BasicText(if (d.hasPicture || d.sticker != null) L("👁 как в книге · двигать", "👁 in the book · move") else L("👁 как будет в книге", "👁 see it in the book"), Modifier.clickable { preview = true }.padding(vertical = 4.dp),
            style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.leather))
    }
    if (preview) {
        val row = PageRow(id = -1, book = d.book, chapter = d.chapter, day = today(), title = d.title.ifBlank { L("Без названия", "Untitled") }, text = d.text,
            mood = (d.mood ?: Mood.MUSE).id, music = d.music.ifBlank { null }, place = d.place.ifBlank { null }, people = d.people.joinToString("\n"), tags = d.tags.joinToString("\n"),
            photo = d.photo, gif = d.gif, audio = d.audio, voiceSec = d.voiceSec, drawing = d.drawing, sticker = d.sticker, linkUrl = d.linkUrl, linkTitle = d.linkTitle,
            vignette = pickVignette(d.title + " " + d.text + " " + d.tags.joinToString(" "), app.shelf.pages.size), extra = d.extra.ifBlank { null }, layout = d.layout.ifBlank { null }, track = d.track,
            caption = d.caption.trim().ifEmpty { null }, files = d.files.joinToString("\n").ifEmpty { null }, more = Shot.json(d.more), lat = d.lat, lon = d.lon)
        ArrangeDialog(app, Leaf.Note(row, app.shelf.chaptersOf(d.book).firstOrNull { it.id == d.chapter }, false), look, app.shelf.pagesOf(d.book).size + 1,
            { preview = false }) { lay -> d = d.copy(layout = lay.orEmpty()); preview = false }
    }
    }, tools = {
    if (LocalSplitWriter.current) SheetTitle(L("Вклейки и поля", "Keepsakes and fields"))
    Row(Modifier.fillMaxWidth().padding(top = 12.dp).background(Color(0x12785028), RoundedCornerShape(10.dp)).padding(vertical = 10.dp)) {
        Tool(Art.marker, L("маркер", "marker"), pens) { pens = !pens }
        Tool(Art.tool[2], L("фото", "photo"), d.photo != null) { drawer = if (drawer == "photo") null else "photo" }
        Tool(Art.tool[1], L("рисунок", "drawing"), d.drawing != null) { drawer = null; drawing = true }
        Tool(Art.tool[4], if (rec != null) L("стоп", "stop") else L("голос", "voice"), rec != null || d.audio != null) {
            if (rec != null) stopRec()
            else if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startRec()
            else micAsk.launch(Manifest.permission.RECORD_AUDIO)
        }
        Tool(Art.ui[9], L("гифка", "gif"), d.gif != null) { drawer = if (drawer == "gif") null else "gif" }
        Tool(Art.tool[6], L("наклейка", "sticker"), d.sticker != null) { drawer = if (drawer == "sticker") null else "sticker" }
    }
    Row(Modifier.fillMaxWidth().clickable { filePick.launch(arrayOf("*/*")) }.padding(top = 10.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicText("📎", style = TextStyle(fontSize = 18.sp))
        BasicText(L(" приложить файл – билет, PDF, документ", " attach a file – a ticket, PDF, document"),
            style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.leather, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline))
    }
    when (drawer) {
        "photo" -> Drawer {
            DrawerBtn(L("из галереи", "from gallery")) { photoPick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)); drawer = null }
            Art.photo.forEachIndexed { i, r -> Image(painterResource(r), null, Modifier.size(56.dp).clip(RoundedCornerShape(3.dp)).clickable { addShot("res:$i"); drawer = null }, contentScale = ContentScale.Crop) }
        }
        "gif" -> Drawer {
            (0..2).forEach { i -> Gif("asset:gif/g_$i.gif", Modifier.size(56.dp).clip(RoundedCornerShape(3.dp)).clickable { d = d.copy(gif = "asset:gif/g_$i.gif"); drawer = null }) }
            DrawerBtn(L("из файла", "from file")) { gifPick.launch("image/gif") }
        }
        "sticker" -> Column(Modifier.fillMaxWidth().background(Color(0x14785028), RoundedCornerShape(6.dp)).padding(8.dp)) {
            val sets = Stickers.sets + (L("Мои", "Mine") to -1)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                sets.forEachIndexed { k, (t, f) ->
                    val shut = Stickers.locked(f, app.profile.owned)
                    val on = stickerSet == k
                    Row(Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) C.leather else Color.Transparent)
                        .border(1.dp, if (on) C.leather else Color(0x447A5028), RoundedCornerShape(14.dp))
                        .clickable { stickerSet = k }.padding(start = if (shut) 8.dp else 12.dp, end = 12.dp, top = 3.dp, bottom = 3.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        if (shut) Image(painterResource(Art.tool[11]), null, Modifier.padding(end = 4.dp).size(15.dp).alpha(if (on) 1f else .6f), colorFilter = if (on) androidx.compose.ui.graphics.ColorFilter.tint(C.cream) else null)
                        BasicText(t, style = TextStyle(fontFamily = Hand, fontSize = 16.sp, color = if (on) C.cream else if (shut) C.ink2.copy(alpha = .7f) else C.ink2))
                    }
                }
            }
            val (_, from) = sets[stickerSet.coerceIn(0, sets.lastIndex)]
            val locked = Stickers.locked(from, app.profile.owned)
            val items = if (from < 0) ownStickers else (from until minOf(from + 12, Art.sticker.size)).toList()
            FlowRow(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), maxItemsInEachRow = 6) {
                items.forEach { i ->
                    sticker(app.lib.media, i)?.let { painter ->
                        if (locked) Image(painter, null, Modifier.size(50.dp).alpha(.45f).padding(3.dp)) else Image(painter, null, Modifier.size(50.dp).background(if (d.sticker == i) Color(0x33785028) else Color.Transparent, RoundedCornerShape(6.dp))
                            .combinedClickable(onLongClick = if (i >= Stickers.OWN) ({ Stickers.file(app.lib.media, i).delete(); ownStickers = Stickers.own(app.lib.media); if (d.sticker == i) d = d.copy(sticker = null) }) else null) { d = d.copy(sticker = i); drawer = null }
                            .padding(3.dp))
                    }
                }
                if (from < 0) Box(Modifier.size(50.dp).border(1.5.dp, Color(0x887A5028), RoundedCornerShape(6.dp)).clickable { stickerPick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    contentAlignment = Alignment.Center) { BasicText("+", style = TextStyle(fontFamily = Serif, fontSize = 26.sp, color = C.leather)) }
            }
            if (locked) {
                BigButton(L("Открыть набор · ${Stickers.PRICE} капель", "Unlock · ${Stickers.PRICE} drops"), enabled = app.profile.ink >= Stickers.PRICE) {
                    app.run { if (buy("st:$from", Stickers.PRICE)) app.toast(L("Набор наклеек ваш!", "The sticker set is yours!"), Art.tool[6]) }
                }
                BasicText(if (app.profile.ink >= Stickers.PRICE) L("у вас ${app.profile.ink} ${plural(app.profile.ink, "капля", "капли", "капель")}", "you have ${app.profile.ink} drops")
                    else L("не хватает ${Stickers.PRICE - app.profile.ink} – покормите книги", "${Stickers.PRICE - app.profile.ink} short – feed the books"),
                    Modifier.fillMaxWidth().padding(top = 4.dp), style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = C.ink2, textAlign = TextAlign.Center))
            }
            if (from < 0) BasicText(if (ownStickers.isEmpty()) L("Любая картинка из галереи станет наклейкой с белой каймой. PNG с прозрачным фоном – по контуру.", "Any picture becomes a sticker with a white edge. A transparent PNG is cut along its outline.")
                else L("долгое нажатие – отклеить навсегда", "long press – remove for good"), Modifier.padding(top = 6.dp), style = TextStyle(fontFamily = Hand, fontSize = 13.sp, color = C.ink2))
        }
    }
    val fields = app.shelf.fields(d.book)
    var inks by remember { mutableStateOf(false) }
    val extraName = app.shelf.book(d.book)?.extra
    if (Fields.MOOD in fields) {
        FieldLabel(L("Настроение", "Mood"), L("страница напишется чернилами этого цвета", "the page is written in this ink"))
        Spacer(Modifier.height(4.dp))
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Mood.entries.forEach { m -> InkPill(m, d.mood == m) { d = d.copy(mood = if (d.mood == m) null else m) } }
            BasicText(L("+ своё", "+ own"), Modifier.clip(RoundedCornerShape(16.dp)).border(1.dp, Color(0x557A5028), RoundedCornerShape(16.dp))
                .clickable { inks = true }.padding(horizontal = 14.dp, vertical = 6.dp), style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.leather))
        }
        if (inks) MoodDialog(app) { inks = false; d.mood?.let { m -> d = d.copy(mood = Mood.entries.firstOrNull { it == m }) } }
    }
    val moreNames = listOfNotNull(
        L("где", "where").takeIf { Fields.PLACE in fields }, L("что звучало", "what was playing").takeIf { Fields.MUSIC in fields },
        L("с кем", "who with").takeIf { Fields.PEOPLE in fields }, extraName, L("слова для указателя", "index words").takeIf { Fields.TAGS in fields })
    if (moreNames.isNotEmpty() && !more) BasicText("+ " + moreNames.joinToString(", "),
        Modifier.fillMaxWidth().padding(top = 18.dp).border(1.dp, Color(0x557A5028), RoundedCornerShape(6.dp)).clickable { more = true }.padding(12.dp),
        style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.ink2, textAlign = TextAlign.Center))
    else if (moreNames.isNotEmpty()) {
        FieldLabel(L("Поля страницы", "Margins"))
        if (Fields.PLACE in fields) {
            Line(d.place, L("где это было", "where it was"), Art.tool[15], { d = d.copy(place = it) })
            PointRow(app, d) { d = it }
        }
        if (Fields.MUSIC in fields) {
            Line(d.music, L("что звучало", "what was playing"), Art.tool[4], { d = d.copy(music = it) })
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (d.track == null) BasicText(L("♫ прикрепить песню из файла", "♫ attach a song file"), Modifier.clickable { trackPick.launch(arrayOf("audio/*")) },
                    style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.leather, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline))
                else {
                    BasicText(L("♫ песня прикреплена – играет с билетика на странице  ", "♫ song attached – plays from the page's ticket  "), Modifier.weight(1f, fill = false),
                        style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.ink2))
                    Off { if (Player.now == d.track) Player.stop(); d = d.copy(track = null) }
                }
            }
        }
        if (extraName != null) Line(d.extra, extraName, Art.ui[9], { d = d.copy(extra = it) })
        if (Fields.PEOPLE in fields) {
        FieldLabel(L("С кем", "Who with"))
        val people = (app.shelf.pages.flatMap { it.peopleList } + d.people).distinct()
        var newPerson by remember { mutableStateOf("") }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            people.forEach { p -> Chip(p, p in d.people) { d = d.copy(people = if (p in d.people) d.people - p else d.people + p) } }
        }
        Line(newPerson, L("+ кто-то ещё (Enter)", "+ someone else"), null, { v -> if (v.endsWith("\n") || v.endsWith(",")) { val n = v.trim(',', '\n', ' '); if (n.isNotEmpty()) d = d.copy(people = d.people + n); newPerson = "" } else newPerson = v })
        if (newPerson.isNotBlank()) BasicText(L("добавить «$newPerson»", "add «$newPerson»"), Modifier.clickable { d = d.copy(people = d.people + newPerson.trim()); newPerson = "" }, style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.leather))
        }
        if (Fields.TAGS in fields) {
        FieldLabel(L("Слова для указателя", "Index words"))
        TagsLine(d.tags) { d = d.copy(tags = it) }
        val sugg = app.shelf.learned.entries.sortedByDescending { it.value }.map { it.key }.filter { it !in d.tags }.take(12)
        FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) { sugg.forEach { t -> Chip(t, false) { d = d.copy(tags = d.tags + t) } } }
        }
    }
    BasicText(L("⚙ какие поля у этой книги", "⚙ this book's fields"), Modifier.padding(top = 8.dp).clickable { app.sheet(Sheet.Fields(d.book)) },
        style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = C.ink2))
    if (d.edit == null && !d.empty) BasicText(L("выбросить черновик", "throw the draft away"), Modifier.padding(top = 6.dp).clickable { app.lib.saveDraft(null); d = Draft(d.book, d.chapter); page.put(""); app.sheet(null) },
        style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = C.ink2, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline))
    })
    if (drawing) androidx.compose.ui.window.Dialog({ drawing = false }, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        DrawPad(app.lib.media, { drawing = false }) { path -> d = d.copy(drawing = path); drawing = false }
    }
    if (full) androidx.compose.ui.window.Dialog({ full = false }, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // only the page and the pen: a long entry, the keyboard never hides the button
        Column(Modifier.widthIn(max = 740.dp).fillMaxSize().background(C.wood).statusBarsPadding().imePadding().navigationBarsPadding().padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText(L("‹ свернуть", "‹ back"), Modifier.clickable { full = false }.padding(8.dp), style = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = Color(0xFFE9DCC0)))
                Spacer(Modifier.weight(1f))
                BasicText(app.shelf.name(d.book), style = TextStyle(fontFamily = look.title, fontSize = 18.sp, color = Color(0xFFE9DCC0)))
            }
            Box(Modifier.fillMaxWidth().weight(1f).shadow(6.dp).clip(RoundedCornerShape(2.dp))) {
                Image(painterResource(paperOf(app.shelf.book(d.book), kind)), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                Veil()
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 30.dp, end = 26.dp, top = 24.dp, bottom = 16.dp)) {
                    Box {
                        if (d.title.isEmpty()) BasicText(L("Заголовок", "Title"), style = TextStyle(fontFamily = look.title, fontSize = 24.sp, color = C.ink2.copy(alpha = .6f)))
                        BasicTextField(d.title, { d = d.copy(title = it) }, Modifier.fillMaxWidth(), textStyle = TextStyle(fontFamily = look.title, fontSize = 24.sp, color = C.ink), cursorBrush = SolidColor(C.leather), keyboardOptions = Sentences)
                    }
                    Box(Modifier.padding(top = 8.dp)) {
                        if (page.value.text.isEmpty()) BasicText(kind.question, style = TextStyle(fontFamily = look.body, fontSize = 18.sp, color = C.ink2.copy(alpha = .6f)))
                        BasicTextField(page.value, { page.type(it); penned() }, Modifier.fillMaxWidth().heightIn(min = 300.dp), textStyle = TextStyle(fontFamily = look.body, fontSize = 18.sp, color = C.ink, lineHeight = 26.sp),
                            cursorBrush = SolidColor(C.leather), visualTransformation = live, keyboardOptions = Sentences)
                    }
                }
            }
            Box(Modifier.padding(top = 8.dp)) { PenTray(page, ::penned) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText(L("${page.value.text.split(Regex("\\s+")).count { it.isNotBlank() }} слов", "${page.value.text.split(Regex("\\s+")).count { it.isNotBlank() }} words"), Modifier.padding(end = 12.dp),
                    style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = Color(0xFFE9DCC0)))
                Box(Modifier.weight(1f)) { BigButton(feedLabel, enabled = !d.empty && rec == null) { feedNow() } }
            }
        }
    }
}


/** Page text: each sentence starts with a capital letter, as in a handwritten diary. */
private val Sentences = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)

@Composable
private fun Off(onClick: () -> Unit) = Box(Modifier.size(22.dp).shadow(2.dp, CircleShape).background(C.leather, CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
    BasicText("✕", style = TextStyle(fontSize = 11.sp, color = C.cream))
}

@Composable
private fun RowScope.Tool(img: Int, t: String, on: Boolean, onClick: () -> Unit) {
    Column(Modifier.weight(1f).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painterResource(img), null, Modifier.size(34.dp).graphicsLayer { if (on) { scaleX = 1.1f; scaleY = 1.1f } })
        BasicText(t, style = TextStyle(fontFamily = Hand, fontSize = 13.sp, textAlign = TextAlign.Center, color = if (on) C.leather else C.ink2))
    }
}

@Composable
private fun Drawer(content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).background(Color(0x14785028), RoundedCornerShape(6.dp)).padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { content() }
}

@Composable
private fun DrawerBtn(t: String, onClick: () -> Unit) {
    BasicText(t, Modifier.border(1.dp, Color(0x777A5028), RoundedCornerShape(6.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 16.dp), style = hand)
}

@Composable
fun Chip(t: String, on: Boolean, onClick: () -> Unit) {
    BasicText(t, Modifier.clickable(onClick = onClick).padding(vertical = 3.dp), style = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = if (on) C.leather else C.ink,
        textDecoration = if (on) androidx.compose.ui.text.style.TextDecoration.Underline else null))
}

/* ============ the book eats the page ============ */

@Composable
fun FeedScene(app: App, f: Fed, close: () -> Unit) {
    val p = app.shelf.page(f.page) ?: run { close(); return }
    val kind = app.shelf.kind(p.book)
    val b = app.shelf.book(p.book)
    var frame by remember { mutableIntStateOf(2) }
    LaunchedEffect(f) { delay(1400); frame = 1 }
    val fem = kind.fem
    Box(Modifier.fillMaxSize().background(Color(0xE6140E0A)).tapAway {}, contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 600.dp).verticalScroll(rememberScrollState()).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BookArt(kind, frame, b?.cover, Modifier.size(220.dp))
            BasicText(app.shelf.name(p.book) + (if (f.woke) L(" проснулся и", " woke up and") else "") + L(if (fem) " съела страницу" else " съел страницу", " ate the page"),
                Modifier.padding(top = 10.dp), style = TextStyle(fontFamily = Serif, fontSize = 26.sp, color = C.cream, textAlign = TextAlign.Center))
            BasicText(L("«${p.title}». На полях проросла виньетка.", "«${p.title}». A vignette sprouted in the margin."),
                style = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = Color(0xFFD9C8A8), textAlign = TextAlign.Center))
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(Art.tool[7]), null, Modifier.size(34.dp))
                BasicText("+${f.drops}", style = TextStyle(fontFamily = Serif, fontSize = 26.sp, color = Color(0xFFFFD98A)))
                if (f.why.isNotEmpty()) BasicText("  (${f.why.joinToString()})", style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = Color(0xFFE9DCC0)))
            }
            f.levelUp?.let { BasicText(L("Книга подросла: теперь это $it!", "The book grew: it's now a $it!"), Modifier.padding(top = 8.dp), style = TextStyle(fontFamily = Serif, fontSize = 19.sp, color = Color(0xFFFFE2A0))) }
            if (f.newWords.isNotEmpty()) BasicText(L("Выучено слово: ", "Learned: ") + f.newWords.joinToString { "«$it»" } + L(" – из него теперь можно сложить заклинание", " – it can go into a spell now"),
                Modifier.padding(top = 6.dp), style = TextStyle(fontFamily = Hand, fontSize = 16.sp, color = C.cream, textAlign = TextAlign.Center))
            BasicText(L("открыть страницу", "open the page"), Modifier.padding(top = 20.dp).clickable { close(); app.go(Screen.Book(p.book, p.id)) },
                style = TextStyle(fontFamily = Hand, fontSize = 20.sp, color = Color(0xFFFFD98A), textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline))
            BasicText(L("на полку", "back to the shelf"), Modifier.padding(top = 10.dp).clickable { close() }, style = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = C.cream))
            BasicText(L("дальше – без этой сцены, коротко", "from now on – briefly, without the scene"), Modifier.padding(top = 18.dp).clickable { app.run { setProfile { it.copy(quick = true) } }; close() },
                style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = Color(0xFFA89878), textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline))
        }
    }
}

/* ============ the bindery: a new book ============ */

private val COVERS = listOf(0xFF5A221D, 0xFF8A5A32, 0xFF2F4A3A, 0xFF5A3550, 0xFF2A2624, 0xFF9A4A3A, 0xFF1F3550, 0xFF6B5A2A, 0xFF3D2A4A, 0xFF4A5A5A)

@Composable
fun BindSheet(app: App, pre: String?) {
    var kind by remember { mutableStateOf(Kind.of(pre ?: "elder")) }
    val count = app.shelf.books.count { it.kind == kind.id }
    var name by remember(kind) { mutableStateOf(if (count > 0) "${kind.title} ${ROMAN[count.coerceAtMost(ROMAN.lastIndex)]}" else kind.title) }
    var chapter by remember { mutableStateOf(L("Первая глава", "Chapter one")) }
    var cover by remember(kind) { mutableStateOf<Long?>(null) }
    val ink = app.profile.ink
    val full = app.shelf.books.size >= Library.MAX_BOOKS
    Row(verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) { SheetTitle(L("Переплётная", "The bindery"), L("новая живая книга встанет на полку", "a new living book for the shelf")) }
        Row(Modifier.padding(top = 6.dp).background(Color(0x1A785028), RoundedCornerShape(16.dp)).padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(Art.tool[7]), null, Modifier.size(22.dp)); BasicText("$ink", style = TextStyle(fontFamily = Plate, fontSize = 16.sp, color = C.leather))
        }
    }
    // the stage: the book on the desk introduces itself
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))) {
        Image(painterResource(Art.desk), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x59190F0A), Color(0xBF190F0A)))))
        Column {
            if (count > 0) BasicText(L("такая уже стоит на полке – у новой будут своё имя и свои главы", "one like it is already on the shelf – this one gets its own name and chapters"),
                Modifier.fillMaxWidth().background(Color(0xD95A221D)).padding(4.dp), style = TextStyle(fontFamily = Hand, fontSize = 13.sp, color = Color(0xFFF6DDA0), textAlign = TextAlign.Center))
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                BookArt(kind, 1, cover, Modifier.size(110.dp, 140.dp))
                Column(Modifier.padding(start = 10.dp)) {
                    BasicText(kind.sort.uppercase(), style = TextStyle(fontFamily = Plate, fontSize = 11.sp, letterSpacing = 1.5.sp, color = Color(0xFFD9B86C)))
                    BasicText(name.ifBlank { kind.title }, style = TextStyle(fontFamily = BookLook.of(kind).title, fontSize = 26.sp, color = Color(0xFFFFE2A0)))
                    BasicText(kind.intro(name.ifBlank { kind.title }), Modifier.padding(top = 6.dp).background(Color(0xFFF6ECD6), RoundedCornerShape(10.dp, 10.dp, 10.dp, 2.dp)).padding(8.dp),
                        style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = Color(0xFF3A2A20), lineHeight = 16.sp))
                    BasicText("★ ×2 " + L("за ", "for ") + kind.like.stamp, Modifier.padding(top = 6.dp).border(1.dp, Color(0x99D9B86C), RoundedCornerShape(12.dp)).padding(horizontal = 8.dp, vertical = 1.dp),
                        style = TextStyle(fontFamily = Hand, fontSize = 13.sp, color = Color(0xFFF6DDA0)))
                }
            }
            Box(Modifier.fillMaxWidth().height(14.dp).background(Color(0xFF4A2F1E)))
        }
    }
    Row(Modifier.horizontalScroll(rememberScrollState()).background(Color(0x33C9B88F)).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Kind.entries.forEach { k ->
            Column(Modifier.width(70.dp).background(if (k == kind) Color(0x24785028) else Color.Transparent, RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp)).clickable { kind = k }.padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                BookArt(k, if (k == kind) 1 else 0, null, Modifier.height(58.dp).alpha(if (k == kind) 1f else .75f))
                BasicText(k.title, style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = if (k == kind) C.leather else C.ink2))
                BasicText(k.short, style = TextStyle(fontFamily = Hand, fontSize = 11.sp, color = C.ink2))
            }
        }
    }
    FieldLabel(L("Имя на корешке", "Name on the spine"))
    Line(name, kind.title, null, { name = it.take(24) })
    FieldLabel(L("Первая глава", "First chapter"))
    Line(chapter, L("Первая глава", "Chapter one"), null, { chapter = it.take(30) })
    FieldLabel(L("Переплёт", "Binding"))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (listOf(kind.cover) + COVERS.filter { it != kind.cover }).take(9).forEach { c ->
            Box(Modifier.size(26.dp).background(Color(c), CircleShape).border(if ((cover ?: kind.cover) == c) 3.dp else 0.dp, C.gold2, CircleShape).clickable { cover = if (c == kind.cover) null else c })
        }
    }
    BigButton(L("Переплести · 120 капель", "Bind · 120 drops"), enabled = ink >= Library.PRICE_BOOK && !full) {
        app.sheet(null)
        app.run {
            val id = bind(kind, name.trim(), cover, chapter.trim())
            if (id != null) app.toast(L("«${name.ifBlank { kind.title }}» переплетена и встала на полку", "«${name.ifBlank { kind.title }}» is bound and on the shelf"), Art.book.getValue(kind.id)[1])
        }
    }
    BasicText(when { full -> L("Шкаф полон: ${Library.MAX_BOOKS} книг", "The bookcase is full"); ink < Library.PRICE_BOOK -> L("Не хватает ${Library.PRICE_BOOK - ink} капель – покормите книги", "${Library.PRICE_BOOK - ink} drops short – feed your books")
        else -> L("в шкафу ${app.shelf.books.size} из ${Library.MAX_BOOKS} · по шесть на полке", "${app.shelf.books.size} of ${Library.MAX_BOOKS} in the bookcase · six to a shelf") },
        Modifier.fillMaxWidth().padding(top = 6.dp), style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = C.ink2, textAlign = TextAlign.Center))
}

/* ============ the book's card ============ */

@Composable
fun ProfileSheet(app: App, id: String) {
    val b = app.shelf.book(id) ?: return
    val kind = Kind.of(b.kind)
    val look = BookLook.of(kind)
    val pages = app.shelf.pagesOf(id)
    val n = pages.size
    val lvl = Levels.of(n)
    val next = Levels.next(n)
    val mien = app.shelf.mien(b, app.fedNow, app.profile.memDone)
    var naming by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(app.shelf.name(id)) }
    val threads = pages.sumOf { p -> app.shelf.linksOf(p.id).size }
    val words = pages.sumOf { p -> Marks.plain(p.text).split(Regex("\\s+")).count { it.isNotBlank() } }
    val fmt = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yy")
    val stampInk = Color(0xFF5B4A8A)
    val typed = TextStyle(fontFamily = PtMono, fontSize = 14.sp, color = Color(0xFF2B2A33))
    val tiny = TextStyle(fontFamily = Plate, fontSize = 10.sp, letterSpacing = 1.5.sp, color = Color(0xFF8A6E50))

    // a library card: ruled, punched, typed on, stamped
    Box(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Column(Modifier.fillMaxWidth().rotate(-.6f).shadow(4.dp).background(Color(0xFFF8F0DC)).drawBehind {
            val top = 64.dp.toPx(); var y = top + 30.dp.toPx()
            drawLine(Color(0xFFB5403A), Offset(0f, top), Offset(size.width, top), 1.5.dp.toPx())
            while (y < size.height - 10) { drawLine(Color(0x2E3B6EA5), Offset(0f, y), Offset(size.width, y), 1f); y += 30.dp.toPx() }
            drawLine(Color(0x55B5403A), Offset(92.dp.toPx(), top), Offset(92.dp.toPx(), size.height), 1f)
            drawCircle(Color(0xFF2A1D14), 7.dp.toPx(), Offset(size.width / 2, 14.dp.toPx()))
        }.padding(start = 14.dp, end = 14.dp, top = 28.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                BasicText(L("ФОРМУЛЯР", "BOOK CARD"), style = TextStyle(fontFamily = Plate, fontSize = 20.sp, letterSpacing = 4.sp, color = Color(0xFFB5403A)))
                Spacer(Modifier.weight(1f))
                BasicText("№ %04d".format(app.shelf.books.indexOf(b) + 1), style = typed.copy(fontSize = 16.sp, color = Color(0xFFB5403A)))
            }
            Spacer(Modifier.height(16.dp))
            @Composable fun Field(k: String, v: String, style: TextStyle = typed, end: Int = 0, lines: Int = 1, icon: Int? = null, onClick: (() -> Unit)? = null) =
                Row(Modifier.height(30.dp * lines).padding(end = end.dp).let { if (onClick != null) it.clickable(onClick = onClick) else it }, verticalAlignment = Alignment.Bottom) {
                    Row(Modifier.width(80.dp).padding(bottom = (3 + 30 * (lines - 1)).dp), verticalAlignment = Alignment.CenterVertically) {
                        icon?.let { Image(painterResource(it), null, Modifier.size(20.dp).padding(end = 3.dp)) }
                        BasicText(k.uppercase(), style = tiny.copy(fontSize = 9.sp, letterSpacing = 1.sp), maxLines = 1)
                    }
                    BasicText(v, Modifier.weight(1f).padding(bottom = 4.dp), style = if (lines > 1) style.copy(lineHeight = 30.sp) else style, maxLines = lines, softWrap = lines > 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, autoSize = if (lines == 1) androidx.compose.foundation.text.TextAutoSize.StepBased(10.sp, style.fontSize) else null)
                }
            Field(L("имя", "name"), app.shelf.name(id) + " ✎", TextStyle(fontFamily = look.title, fontSize = 22.sp, color = look.accent), end = 96, icon = Art.card[5]) { naming = !naming }
            Field(L("вид", "kind"), kind.sort, end = 96, icon = Art.card[6])
            Field(L("переплёт", "bound"), if (b.bound > 0) java.time.LocalDate.ofEpochDay(b.bound).format(fmt) else "—", end = 96, icon = Art.card[9])
            Field(L("нрав", "nature"), kind.character, TextStyle(fontFamily = Hand, fontSize = 17.sp, color = Color(0xFF2E3E5C)), icon = Art.card[7])
            Field(L("любит", "likes"), kind.likes, TextStyle(fontFamily = Hand, fontSize = 17.sp, color = Color(0xFF2E3E5C)), lines = 2, icon = Art.card[8])
            Field(L("сейчас", "now"), mien.word, TextStyle(fontFamily = Hand, fontSize = 17.sp, color = Color(0xFF2E3E5C)), icon = Art.card[10])
            Row(Modifier.height(30.dp), verticalAlignment = Alignment.Bottom) {
                Row(Modifier.width(80.dp).padding(bottom = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(Art.card[11]), null, Modifier.size(20.dp).padding(end = 3.dp))
                    BasicText(L("ВНУТРИ", "HOLDS"), style = tiny.copy(fontSize = 9.sp, letterSpacing = 1.sp))
                }
                listOf(n to L("стр.", if (n == 1) "page" else "pages"), threads to L(plural(threads, "нить", "нити", "нитей"), if (threads == 1) "thread" else "threads"), words to L(plural(words, "слово", "слова", "слов"), if (words == 1) "word" else "words")).forEach { (v, u) ->
                    BasicText("$v ", Modifier.padding(bottom = 3.dp), style = typed.copy(fontSize = 17.sp))
                    BasicText(u, Modifier.padding(bottom = 5.dp, end = 12.dp), style = typed.copy(fontSize = 12.sp, color = C.ink2))
                }
            }
            // the date-due column: one stamp per page it ate
            BasicText(L("ВЫДАНО СТРАНИЦ", "PAGES TAKEN IN"), Modifier.padding(top = 10.dp), style = tiny)
            FlowRow(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val days = pages.map { it.day }.sortedDescending().take(10)
                days.forEachIndexed { k, d ->
                    BasicText(java.time.LocalDate.ofEpochDay(d).format(fmt), Modifier.rotate(listOf(-4f, 3f, -1f, 5f, -3f)[k % 5]).alpha(.62f + (k % 3) * .1f)
                        .border(1.5.dp, stampInk, RoundedCornerShape(3.dp)).padding(horizontal = 5.dp, vertical = 1.dp), style = typed.copy(fontSize = 12.sp, color = stampInk))
                }
                if (days.isEmpty()) BasicText(L("ещё ни одной – покормите", "none yet – feed it"), style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.ink2))
            }
            // ranks: a seal for each one reached
            BasicText(L("ЗВАНИЯ", "RANKS"), Modifier.padding(top = 14.dp), style = tiny)
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                (0..5).forEach { l ->
                    val got = l <= lvl
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(50.dp)) {
                        Box(Modifier.size(36.dp).alpha(if (got) 1f else .35f).let {
                            if (got) it.shadow(2.dp, CircleShape).background(if (l == lvl) look.accent else Color(0xFF8C3A30), CircleShape).border(2.dp, Color(0x55000000), CircleShape)
                            else it.border(1.5.dp, Color(0xFF8A6E50), CircleShape)
                        }, contentAlignment = Alignment.Center) {
                            BasicText(ROMAN[l], style = TextStyle(fontFamily = Plate, fontSize = 13.sp, color = if (got) C.goldText else Color(0xFF8A6E50)))
                        }
                        BasicText(Levels.title(l), style = TextStyle(fontFamily = Hand, fontSize = 11.sp, color = if (l == lvl) look.accent else C.ink2, textAlign = TextAlign.Center), maxLines = 1)
                    }
                }
            }
            BasicText(next?.let { L("до «${Levels.title(lvl + 1)}» – ещё ${it - n} ${plural(it - n, "страница", "страницы", "страниц")}", "${it - n} more pages to «${Levels.title(lvl + 1)}»") } ?: L("выше некуда – это реликвия", "as high as it goes"),
                Modifier.padding(top = 4.dp).fillMaxWidth(), style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = C.ink2, textAlign = TextAlign.Center))
            // a note in the book's own voice, clipped to the card
            Box(Modifier.align(Alignment.End).padding(top = 8.dp).rotate(2.5f).widthIn(max = 250.dp)) {
                BasicText("«${kind.saying}»", Modifier.padding(top = 8.dp).shadow(2.dp).background(Color(0xFFFFF4B8)).padding(horizontal = 10.dp, vertical = 8.dp),
                    style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = Color(0xFF3B3226), lineHeight = 17.sp))
                Image(painterResource(Art.deco[4]), null, Modifier.align(Alignment.TopStart).offset(x = 12.dp, y = (-4).dp).size(12.dp, 26.dp))
            }
        }
        // its portrait, slipped in with a photo corner
        Box(Modifier.align(Alignment.TopEnd).offset(x = (-10).dp, y = 74.dp).rotate(5f).shadow(3.dp).background(Color(0xFFFFFBF2)).padding(5.dp)) {
            Box(Modifier.size(76.dp, 84.dp).background(Color(0xFFEFE3C8)), contentAlignment = Alignment.Center) {
                BookArt(kind, if (mien.frame == 3) 3 else 1, b.cover, Modifier.size(72.dp))
            }
        }
    }
    if (naming) {
        FieldLabel(L("Новое имя", "New name"))
        Line(name, kind.title, Art.card[5], { name = it.take(24) })
        BigButton(L("Сохранить имя", "Save the name")) { naming = false; app.run { saveBook(b.copy(name = name.trim().takeIf { it.isNotEmpty() && it != kind.title })) } }
        return
    }
    // feeding: the main thing, a quill on a leather button
    Row(Modifier.padding(top = 14.dp).fillMaxWidth().height(56.dp).shadow(4.dp, RoundedCornerShape(4.dp))
        .background(Brush.verticalGradient(listOf(Color(0xFF8E3A2E), Color(0xFF6A2018))), RoundedCornerShape(4.dp))
        .border(1.dp, Color(0xFFC99A2E), RoundedCornerShape(4.dp)).clickable { app.write(book = id) }.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(Art.card[4]), null, Modifier.size(40.dp))
        Column(Modifier.padding(start = 10.dp).weight(1f)) {
            BasicText(L("Покормить ", "Feed ") + if (kind.fem) L("её", "her") else L("его", "him"), style = TextStyle(fontFamily = Serif, fontSize = 19.sp, color = Color(0xFFF6DDA0)))
            BasicText(L("новая страница в книге «${app.shelf.name(id)}»", "a new page in «${app.shelf.name(id)}»"), style = TextStyle(fontFamily = Hand, fontSize = 13.sp, color = Color(0xCCF6DDA0)), maxLines = 1)
        }
        BasicText("›", style = TextStyle(fontFamily = Serif, fontSize = 30.sp, color = Color(0xFFF6DDA0)))
    }
    // the rest: index-card tabs, each with its own picture
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            Triple(Art.card[0], L("открыть", "open")) { app.sheet(null); app.go(Screen.Book(id)) },
            Triple(Art.card[1], L("открытка", "postcard")) { app.sheet(Sheet.Card(id)) },
            Triple(Art.card[2], L("поля", "fields")) { app.sheet(Sheet.Fields(id)) },
            Triple(Art.card[3], L("оформление", "dress")) { app.sheet(Sheet.Style(id)) },
        ).forEach { (img, t, go) ->
            Column(Modifier.weight(1f).shadow(2.dp, RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                .background(Color(0xFFF8F0DC), RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                .border(1.dp, Color(0x557A5028), RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                .clickable(onClick = go).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(painterResource(img), null, Modifier.size(40.dp))
                BasicText(t, Modifier.padding(top = 2.dp, start = 2.dp, end = 2.dp), style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = C.leather), maxLines = 1,
                    autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(10.sp, 14.sp))
            }
        }
    }
}

@Composable
fun LinkText(t: String, onClick: () -> Unit) {
    BasicText(t, Modifier.clickable(onClick = onClick).padding(6.dp), style = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = C.leather, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline))
}

/* ============ settings ============ */

@Composable
fun SettingsSheet(app: App) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // three index tabs so each part fits one screen
    var tab by remember { mutableStateOf("shelf") }
    SheetTitle(L("Настройки", "Settings"))
    Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("shelf" to L("Полка", "Shelf"), "diary" to L("Дневник", "Diary"), "about" to L("Язык и связь", "About")).forEach { (k, t) ->
            val on = tab == k
            BasicText(t, Modifier.weight(1f).clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp)).background(if (on) C.leather else Color(0x1A785028))
                .clickable { tab = k }.padding(vertical = 9.dp),
                style = TextStyle(fontFamily = Hand, fontSize = 16.sp, color = if (on) C.cream else C.ink2, textAlign = TextAlign.Center), maxLines = 1)
        }
    }
    Box(Modifier.fillMaxWidth().height(2.dp).background(C.leather))
    when (tab) {
        "shelf" -> {
            FieldLabel(L("Анимации", "Animation"))
            Seg(listOf("full" to L("полные", "full"), "calm" to L("спокойные", "calm"), "off" to L("без анимаций", "none")), app.profile.anim) { v -> app.run { setProfile { it.copy(anim = v) } } }
            FieldLabel(L("Книги на полке разговаривают", "Books on the shelf talk"))
            Seg(listOf("often" to L("часто", "often"), "rare" to L("изредка", "now and then"), "off" to L("молчат", "never")), app.profile.chat) { v -> app.run { setProfile { it.copy(chat = v) } } }
            FieldLabel(L("Красные нити между книгами", "Red threads between books"))
            Seg(listOf("on" to L("показывать", "show"), "off" to L("спрятать", "hide")), if (app.profile.threads) "on" else "off") { v -> app.run { setProfile { it.copy(threads = v == "on") } } }
            DiarySettings(app, "shelf")
            FieldLabel(L("Книги", "Books"))
            LinkText(L("Переплести новую книгу", "Bind a new book")) { app.sheet(Sheet.Bind()) }
        }
        "diary" -> DiarySettings(app, "diary")
        else -> {
            FieldLabel(L("Язык", "Language"))
            val lang = androidx.appcompat.app.AppCompatDelegate.getApplicationLocales().toLanguageTags().substringBefore('-')
            Seg(listOf("" to L("как в телефоне", "as the phone"), "ru" to "Русский", "en" to "English"), lang) { v -> if (v != lang) setLanguage(v) }
            // StillCraft: the same corner as in the other apps – bugs, ideas, news, the chat and support
            FieldLabel("StillCraft", L("Фолиант – маленькое приложение одного автора", "Folio is a small app made by one person"))
            fun open(url: String) = runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
            Community.links().forEach { (icon, t, url) ->
                Row(Modifier.fillMaxWidth().clickable { open(url) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(icon), null, Modifier.size(28.dp))
                    BasicText(t, Modifier.padding(start = 12.dp), style = TextStyle(fontFamily = Serif, fontSize = 18.sp, color = C.ink))
                }
            }
            BasicText(L("Фолиант ", "Folio ") + BuildConfig.VERSION_NAME + L(" · бесплатно, без рекламы, всё на телефоне", " · free, no ads, everything on your phone"),
                Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp), style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = C.ink2, textAlign = TextAlign.Center))
        }
    }
}

/** The StillCraft bot and site: deep links file a bug or an idea for this app or follow its releases. */
object Community {
    private const val BOT = "https://t.me/ArcaneWhisperBot?start="
    const val SLUG = "folio"
    fun links() = listOf(
        Triple(Art.tool[10], L("Сообщить об ошибке", "Report a bug"), "${BOT}bug_$SLUG"),
        Triple(Art.tool[0], L("Предложить идею", "Suggest an idea"), "${BOT}wish_$SLUG"),
        Triple(Art.tool[12], L("Следить за обновлениями", "Follow updates"), "${BOT}f_$SLUG"),
        Triple(Art.ui[2], L("Чат StillCraft в Telegram", "StillCraft chat on Telegram"), "https://t.me/+Q4gFEDk8O842OGVi"),
        Triple(Art.tool[7], L("Поддержать Фолиант", "Support Folio"), "https://bigdevwhale.github.io/stillcraft/support/"),
    )
}

@Composable
fun Seg(opts: List<Pair<String, String>>, cur: String, onPick: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        opts.forEach { (v, t) ->
            BasicText(t.uppercase(), Modifier.background(if (v == cur) C.leather else Color(0xFFD8C8A2), RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp)).clickable { onPick(v) }.padding(horizontal = 10.dp, vertical = 6.dp),
                style = TextStyle(fontFamily = Plate, fontSize = 13.sp, letterSpacing = .8.sp, color = if (v == cur) Color(0xFFF3DCA0) else Color(0xFF3A2A20)))
        }
    }
}

/** What the inkwell on the shelf is: drops the books pay for pages, spent on new books. */
@Composable
fun InkSheet(app: App) {
    val n = app.profile.ink
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(Art.tool[7]), null, Modifier.size(72.dp))
        Column(Modifier.padding(start = 12.dp)) {
            SheetTitle(L("Чернильница", "The inkwell"))
            BasicText(L("у вас ${plural(n, "капля", "капли", "капель").let { "$n $it" }} чернил", "you have $n drops of ink"), style = TextStyle(fontFamily = Hand, fontSize = 19.sp, color = C.leather))
        }
    }
    BasicText(L("Книги платят каплями за каждую страницу, которую им скормили. На капли переплетают новые книги.", "Books pay drops for every page you feed them. Drops bind new books."),
        Modifier.padding(top = 8.dp), style = body)
    FieldLabel(L("Как заработать", "How to earn"))
    listOf(
        "3" to L("любая страница", "any page"),
        "+2" to L("любимое книги – у каждой своё: места, нити, списки, настроения…", "the book's favourite – places, threads, lists, moods…"),
        "+2" to L("нить к другой странице [[…]]", "a thread to another page [[…]]"),
        "+2" to L("ответ на вопрос дня", "answering the question of the day"),
        "+2" to L("разбудить заскучавшую книгу", "waking a bored book"),
        "+1" to L("фото, рисунок, голос или гифка", "a photo, drawing, voice or gif"),
        "+1" to L("слова под маркером", "words under the marker"),
    ).forEach { (k, t) ->
        Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicText(k, Modifier.width(40.dp), style = TextStyle(fontFamily = Plate, fontSize = 18.sp, color = C.leather))
            BasicText(t, style = TextStyle(fontFamily = Text, fontSize = 15.sp, color = C.ink))
        }
    }
    FieldLabel(L("На что тратить", "What to spend on"))
    @Composable fun Spend(price: String, t: String, sub: String, img: Int, onClick: (() -> Unit)?) =
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(img), null, Modifier.size(38.dp))
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                BasicText(t, style = TextStyle(fontFamily = Serif, fontSize = 17.sp, color = C.ink))
                BasicText(sub, style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = C.ink2, lineHeight = 15.sp))
            }
            BasicText(price, style = TextStyle(fontFamily = Plate, fontSize = 18.sp, color = C.leather))
        }
    val firstBook = app.profile.lastBook?.takeIf { app.shelf.book(it) != null } ?: app.shelf.books.first().id
    Spend("120", L("Новая живая книга", "A new living book"), L("в Переплётной – со своим характером и любимым", "at the bindery – with its own nature"), Art.tool[13]) { app.sheet(Sheet.Bind()) }
    Spend("${Stickers.PRICE}", L("Набор наклеек", "A sticker set"), L("Еда, В дороге, Небо, Праздник – по 12 штук; открываются в окне записи", "Food, Travel, Sky, Fest – 12 each; unlock while writing"), Art.tool[6], null)
    Spend("$PRICE_FONT", L("Почерк для книги", "Lettering for a book"), L("шрифт другой книги – например, курсив Мечты для Старины", "another book's type – e.g. Dream's italic for Elder"), Art.tool[0]) { app.sheet(Sheet.Style(firstBook)) }
    Spend("$PRICE_PAPER", L("Бумага для книги", "Paper for a book"), L("клетка, карта, нотная, бархатная…", "grid, map, velvet…"), Art.ui[10]) { app.sheet(Sheet.Style(firstBook)) }
    Spend("${Library.SEAL}", L("Сургучная печать", "A wax seal"), L("запечатать страницу до дня в будущем – письмо самому себе; в меню страницы", "seal a page till a future day – a letter to yourself; from the page"), Art.tool[10], null)
    BigButton(L("В Переплётную", "To the bindery"), enabled = true) { app.sheet(Sheet.Bind()) }
}

/** Which keepsakes a book's pages carry, and the book's own field. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FieldsSheet(app: App, id: String) {
    val b = app.shelf.book(id) ?: return
    val on = app.shelf.fields(id)
    var extra by remember(id) { mutableStateOf(b.extra.orEmpty()) }
    fun save(f: Set<String>, ex: String? = b.extra) = app.run { saveBook(b.copy(fields = Fields.ALL.filter { it in f }.joinToString(","), extra = ex?.trim()?.ifEmpty { null })) }
    SheetTitle(L("Поля страниц", "Page fields"))
    BasicText(L("что вклеивать под текстом у «${app.shelf.name(id)}» – и что спрашивать при записи", "what «${app.shelf.name(id)}» pastes under the text – and asks for when you write"), style = hand)
    val items = listOf(
        Triple(Fields.MOOD, L("Настроение", "Mood"), L("клякса цвета чернил", "an ink blot")),
        Triple(Fields.PLACE, L("Где", "Where"), L("почтовый штемпель", "a postmark")),
        Triple(Fields.MUSIC, L("Звучало", "Playing"), L("билетик с песней", "a ticket with a song")),
        Triple(Fields.PEOPLE, L("С кем", "Who with"), L("записка под скрепкой", "a clipped note")),
        Triple(Fields.THREAD, L("Нити", "Threads"), L("катушка и ссылки", "a spool and links")),
        Triple(Fields.TAGS, L("Слова", "Words"), L("бирки для указателя", "tags for the index")),
    )
    FlowRow(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 3) {
        items.forEach { (k, t, d) ->
            val o = k in on
            Column(Modifier.weight(1f).alpha(if (o) 1f else .45f).background(if (o) Color(0x1A785028) else Color.Transparent, RoundedCornerShape(6.dp))
                .border(if (o) 1.5.dp else 1.dp, if (o) C.leather else Color(0x557A5028), RoundedCornerShape(6.dp))
                .clickable { save(if (o) on - k else on + k) }.padding(vertical = 8.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    when (k) {
                        Fields.MOOD -> Blot(Color(Mood.TENDER.color), Modifier.size(36.dp, 30.dp), 2)
                        Fields.PLACE -> Box(Modifier.size(34.dp).border(2.dp, C.leather.copy(alpha = .6f), CircleShape), contentAlignment = Alignment.Center) { BasicText("12.06", style = TextStyle(fontFamily = Plate, fontSize = 8.sp, color = C.leather)) }
                        Fields.MUSIC -> Image(painterResource(Art.tool[3]), null, Modifier.size(38.dp))
                        Fields.PEOPLE -> Image(painterResource(Art.deco[4]), null, Modifier.size(34.dp))
                        Fields.THREAD -> Image(painterResource(Art.ui[2]), null, Modifier.size(36.dp))
                        else -> Image(painterResource(Art.tool[9]), null, Modifier.size(34.dp))
                    }
                }
                BasicText(t, style = TextStyle(fontFamily = Serif, fontSize = 15.sp, color = C.ink))
                BasicText(d, style = TextStyle(fontFamily = Hand, fontSize = 12.sp, color = C.ink2, textAlign = TextAlign.Center, lineHeight = 13.sp))
                BasicText(if (o) L("✓ вклеивать", "✓ on") else L("выключено", "off"), Modifier.padding(top = 2.dp), style = TextStyle(fontFamily = Hand, fontSize = 13.sp, color = if (o) C.green else C.ink2))
            }
        }
    }
    FieldLabel(L("Своё поле", "Your own field"))
    BasicText(L("книга будет спрашивать о нём на каждой странице", "the book will ask for it on every page"), style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = C.ink2))
    Line(extra, L("название, например «погода»", "a name, e.g. «weather»"), Art.ui[9], { extra = it })
    FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(L("погода", "weather"), L("прочитано", "read"), L("выучил", "learnt"), L("благодарен за", "thankful for"), L("сколько спал", "slept"), L("съедено", "eaten")).forEach { t -> Chip(t, extra == t) { extra = t } }
    }
    if (extra.trim() != b.extra.orEmpty()) BigButton(if (extra.isBlank()) L("Убрать своё поле", "Remove the field") else L("Сохранить «${extra.trim()}»", "Save «${extra.trim()}»"), enabled = true) { save(on, extra) ; app.toast(L("Поля книги обновлены", "The book's fields are updated"), Art.ui[9]) }
    if (b.kind == "pocket") {
        FieldLabel(L("Черновая книжка", "Rough book"), L("её страницы в Описи помечены «в черновой книжке», пока их не переложат в другую книгу", "its pages are stamped «in the rough book» until moved"))
        Seg(listOf("rough" to L("разбирать потом", "sort later"), "keep" to L("пишу здесь насовсем", "I write here for good")), if (id in app.profile.keep) "keep" else "rough") { v -> app.run { keep(id, v == "keep") } }
    }
    BasicText(L("Выключенное поле не пропадает: то, что уже записано, вернётся, если включить его снова.", "A field switched off isn't lost: what was written comes back when you switch it on."),
        Modifier.padding(top = 10.dp), style = TextStyle(fontFamily = Hand, fontSize = 13.sp, color = C.ink2))
}
