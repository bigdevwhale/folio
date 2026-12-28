package app.folio.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Point
import android.graphics.RectF
import android.graphics.Typeface
import android.location.Location
import android.location.LocationManager
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import app.folio.BuildConfig
import app.folio.R
import app.folio.data.Draft
import app.folio.data.PageRow
import app.folio.domain.Kind
import app.folio.domain.L
import app.folio.domain.Mood
import app.folio.domain.plural
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay
import java.io.File
import kotlin.coroutines.resume

/** The map is the only thing here that needs the network, so its first unfolding is asked about. */
private const val ASKED = "mapnet"

/** Tiles come from openstreetmap.org, whose rules ask for a user agent of the app's own; they are kept for a while in the cache. */
private fun readyMap(c: Context) = Configuration.getInstance().apply {
    userAgentValue = "Folio/${BuildConfig.VERSION_NAME} (${BuildConfig.APPLICATION_ID})"
    osmdroidBasePath = File(c.cacheDir, "osmdroid")
    osmdroidTileCache = File(c.cacheDir, "osmdroid/tiles")
    tileFileSystemCacheMaxBytes = 80L * 1024 * 1024
    tileFileSystemCacheTrimBytes = 60L * 1024 * 1024
}

/** Old paper instead of bright tiles; at night – a dusky one. */
private fun paperTiles(dark: Boolean): ColorMatrixColorFilter {
    val m = ColorMatrix().apply { setSaturation(.35f) }
    m.postConcat(if (dark) ColorMatrix(floatArrayOf(-.52f, 0f, 0f, 0f, 176f, 0f, -.50f, 0f, 0f, 164f, 0f, 0f, -.46f, 0f, 146f, 0f, 0f, 0f, 1f, 0f))
        else ColorMatrix(floatArrayOf(.96f, 0f, 0f, 0f, 2f, 0f, .91f, 0f, 0f, 0f, 0f, 0f, .78f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))
    return ColorMatrixColorFilter(m)
}

@Composable
private fun rememberMap(start: GeoPoint, zoom: Double): MapView {
    val c = LocalContext.current
    val map = remember {
        readyMap(c.applicationContext)
        MapView(c).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            isTilesScaledToDpi = true
            minZoomLevel = 3.0; maxZoomLevel = 19.0
            isVerticalMapRepetitionEnabled = false
            setScrollableAreaLimitLatitude(MapView.getTileSystem().maxLatitude, MapView.getTileSystem().minLatitude, 0)
            controller.setZoom(zoom); controller.setCenter(start)
        }
    }
    val dark = C.dark
    LaunchedEffect(dark) {
        map.overlayManager.tilesOverlay.setColorFilter(paperTiles(dark))
        map.overlayManager.tilesOverlay.loadingBackgroundColor = C.paper2.toArgb()
        map.overlayManager.tilesOverlay.loadingLineColor = C.paper.toArgb()
        map.invalidate()
    }
    DisposableEffect(Unit) { map.onResume(); onDispose { map.onPause(); map.onDetach() } }
    return map
}

@Composable
private fun Gate(app: App, then: () -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        BasicText(L("Развернуть карту?", "Unfold the map?"), style = heading)
        BasicText(L("Карту рисует OpenStreetMap, и её кусочки загружаются из интернета. Сервер карты увидит, какие места вы рассматриваете.",
            "The map is drawn by OpenStreetMap and loaded from the internet piece by piece. The map server sees which places you look at."), Modifier.padding(top = 10.dp), style = body.copy(textAlign = TextAlign.Center))
        BasicText(L("Записи, фотографии и сами точки никуда не отправляются: они остаются в телефоне.", "Your pages, photos and the points themselves are not sent anywhere: they stay on the phone."), Modifier.padding(top = 8.dp), style = body.copy(textAlign = TextAlign.Center))
        BigButton(L("Развернуть", "Unfold")) { app.run { setProfile { it.copy(seen = it.seen + ASKED) } }; then() }
    }
}

@Composable
private fun Credit(modifier: Modifier) = BasicText("© OpenStreetMap", modifier.background(Color(0xCCF3E9D2), RoundedCornerShape(topStart = 6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
    style = TextStyle(fontFamily = Hand, fontSize = 12.sp, color = C.ink2Fix))

@Composable
private fun ZoomButtons(map: MapView, modifier: Modifier) = Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
    listOf(Triple("+", L("ближе", "zoom in")) { map.controller.zoomIn(); Unit }, Triple("–", L("дальше", "zoom out")) { map.controller.zoomOut(); Unit }).forEach { (t, d, f) ->
        Box(Modifier.size(42.dp).shadow(3.dp, CircleShape).background(C.paper, CircleShape).border(1.dp, Color(0x887A5028), CircleShape).semantics { contentDescription = d }.clickable(onClick = f), contentAlignment = Alignment.Center) {
            BasicText(t, style = TextStyle(fontFamily = Serif, fontSize = 22.sp, color = C.leather))
        }
    }
}

/* ---- the map with every mark ---- */

private class Mark(val pages: List<PageRow>, val color: Int, val name: String?)

/** Wax drops in the books' colours; near ones melt into one with a number on it. */
private class Marks4Map(c: Context, private val tap: (List<PageRow>) -> Unit) : Overlay() {
    var pages: List<PageRow> = emptyList()
    var colorOf: (PageRow) -> Int = { 0 }
    var picked: Set<Long> = emptySet()
    var dark = false
    private val d = c.resources.displayMetrics.density
    private val sp = d * c.resources.configuration.fontScale
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.6f * d; color = 0xFFE9D3A0.toInt() }
    private val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x44000000 }
    private val num = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF6E7C4.toInt(); textAlign = Paint.Align.CENTER; textSize = 14 * sp; typeface = font(c, R.font.forum) }
    private val name = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; textSize = 15 * sp; typeface = font(c, R.font.neucha) }
    private val halo = Paint(name).apply { style = Paint.Style.STROKE; strokeWidth = 4 * d; strokeJoin = Paint.Join.ROUND }
    private var drawn: List<Pair<RectF, Mark>> = emptyList()
    private fun font(c: Context, id: Int) = runCatching { ResourcesCompat.getFont(c, id) }.getOrNull() ?: Typeface.DEFAULT

    override fun draw(g: Canvas, map: MapView, shadow: Boolean) {
        if (shadow) return
        val at = pages.map { p -> p to map.projection.toPixels(GeoPoint(p.lat!!, p.lon!!), Point()) }
        val near = 34 * d
        val heaps = mutableListOf<Pair<Point, MutableList<PageRow>>>()
        at.forEach { (p, xy) ->
            val h = heaps.firstOrNull { Math.hypot((it.first.x - xy.x).toDouble(), (it.first.y - xy.y).toDouble()) < near }
            if (h != null) h.second += p else heaps += xy to mutableListOf(p)
        }
        val out = mutableListOf<Pair<RectF, Mark>>()
        val taken = mutableListOf<RectF>()
        // the text and marks stay upright
        heaps.sortedBy { it.first.y }.forEach { (xy, ps) ->
            val m = Mark(ps, colorOf(ps.maxBy { it.day }), ps.mapNotNull { it.place }.distinct().singleOrNull() ?: ps.singleOrNull()?.title)
            val on = ps.any { it.id in picked }
            val r = (if (on) 17 else 14) * d; val x = xy.x.toFloat(); val tip = xy.y.toFloat(); val cy = tip - r * 1.55f
            g.drawOval(x - r * .5f, tip - r * .14f, x + r * .5f, tip + r * .14f, shade)
            val drop = Path().apply {
                moveTo(x, tip); cubicTo(x - r * .35f, tip - r * .5f, x - r, cy + r * .75f, x - r, cy)
                arcTo(RectF(x - r, cy - r, x + r, cy + r), 180f, 180f); cubicTo(x + r, cy + r * .75f, x + r * .35f, tip - r * .5f, x, tip); close()
            }
            fill.color = m.color; g.drawPath(drop, fill); g.drawPath(drop, rim)
            if (ps.size > 1) g.drawText("${ps.size}", x, cy - (num.ascent() + num.descent()) / 2, num)
            else { fill.color = 0xFFF6E7C4.toInt(); g.drawCircle(x, cy, r * .3f, fill) }
            out += RectF(x - r, cy - r, x + r, tip) .apply { inset(-8 * d, -8 * d) } to m
            taken += RectF(x - r, cy - r, x + r, tip)
        }
        name.color = if (dark) 0xFFEADDC4.toInt() else 0xFF2E241C.toInt(); halo.color = if (dark) 0xDD2B231D.toInt() else 0xDDF3E9D2.toInt()
        out.forEach { (box, m) ->
            val t = m.name?.let { if (it.length > 26) it.take(25).trim() + "…" else it } ?: return@forEach
            val w = name.measureText(t) / 2; val x = box.centerX(); val y = box.bottom - 8 * d + 15 * sp
            val room = RectF(x - w, y - 13 * sp, x + w, y + 4 * sp)
            if (taken.any { RectF.intersects(it, room) }) return@forEach
            taken += room
            g.drawText(t, x, y, halo); g.drawText(t, x, y, name)
        }
        drawn = out
    }

    override fun onSingleTapConfirmed(e: MotionEvent, map: MapView): Boolean {
        val hit = drawn.filter { it.first.contains(e.x, e.y) }.minByOrNull { Math.hypot((it.first.centerX() - e.x).toDouble(), (it.first.centerY() - e.y).toDouble()) }
        tap(hit?.second?.pages.orEmpty())
        return hit != null
    }
}

@Composable
fun MapScreen(app: App, start: String?, page: Long?) {
    var book by remember { mutableStateOf(start) }
    val all = app.shelf.pages.filter { it.hasPoint }
    val shown = all.filter { book == null || it.book == book }
    var picked by remember { mutableStateOf(listOfNotNull(page)) }
    Box(Modifier.fillMaxSize().background(C.wood), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 1000.dp).fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 10.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                val back = androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
                Column(Modifier.clickable { back?.onBackPressed() }.padding(end = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    BasicText("☚", style = TextStyle(fontSize = 22.sp, color = C.goldText))
                    BasicText(L("назад", "back"), style = TextStyle(fontFamily = Hand, fontSize = 12.sp, color = C.cream))
                }
                Column {
                    BasicText(L("Карта мест", "The map of places"), style = TextStyle(fontFamily = Serif, fontSize = 23.sp, color = C.cream))
                    BasicText(L("${shown.size} ${plural(shown.size, "страница", "страницы", "страниц")} с точкой на карте", "${shown.size} ${if (shown.size == 1) "page" else "pages"} with a point"), style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = Color(0xFFD9C8A8)))
                }
            }
            val books = app.shelf.books.filter { b -> b.id == start || all.any { it.book == b.id } }
            if (books.size > 1) Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                @Composable fun Pick(t: String, id: String?, color: Color?) = Row(Modifier.background(if (book == id) C.leather else Color(0xFFD9C89F), RoundedCornerShape(6.dp)).clickable { book = id; picked = emptyList() }.padding(horizontal = 11.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (color != null) Box(Modifier.padding(end = 6.dp).size(10.dp).background(color, CircleShape).border(1.dp, Color(0xFFE9D3A0), CircleShape))
                    BasicText(t, style = TextStyle(fontFamily = Plate, fontSize = 14.sp, color = if (book == id) C.goldText else Color(0xFF3A2A20)))
                }
                Pick(L("Все книги", "All books"), null, null)
                books.forEach { b -> Pick(app.shelf.name(b.id), b.id, Color(b.cover ?: Kind.of(b.kind).cover)) }
            }
            Box(Modifier.fillMaxWidth().weight(1f).padding(bottom = 10.dp).shadow(8.dp, RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp)).background(C.paper).border(3.dp, C.paper2, RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) {
                if (ASKED !in app.profile.seen) Gate(app) {}
                else {
                    val focus = all.firstOrNull { it.id == page }
                    val map = rememberMap(GeoPoint(focus?.lat ?: 52.0, focus?.lon ?: 30.0), if (focus != null) 13.0 else 4.0)
                    val ctx = LocalContext.current
                    val marks = remember { Marks4Map(ctx) { ps -> picked = ps.map { it.id } }.also { map.overlays.add(it) } }
                    marks.colorOf = { p -> (app.shelf.book(p.book)?.cover ?: app.shelf.kind(p.book).cover).toInt() }
                    marks.dark = C.dark
                    LaunchedEffect(shown, picked, C.dark) { marks.pages = shown; marks.picked = picked.toSet(); map.invalidate() }
                    // unfolded so that every mark is in sight
                    var framed by remember { mutableStateOf<String?>("") }
                    LaunchedEffect(book, shown.isEmpty()) {
                        if (shown.isEmpty() || (framed == "" && focus != null)) { framed = book; return@LaunchedEffect }
                        framed = book
                        fun fit() {
                            if (shown.size == 1 || shown.all { it.lat == shown[0].lat && it.lon == shown[0].lon }) { map.controller.setZoom(12.0); map.controller.setCenter(GeoPoint(shown[0].lat!!, shown[0].lon!!)) }
                            else map.zoomToBoundingBox(BoundingBox.fromGeoPoints(shown.map { GeoPoint(it.lat!!, it.lon!!) }), false, (64 * ctx.resources.displayMetrics.density).toInt(), 14.0, null)
                        }
                        if (map.height > 0) fit() else map.addOnFirstLayoutListener { _, _, _, _, _ -> fit() }
                    }
                    AndroidView({ map }, Modifier.fillMaxSize())
                    ZoomButtons(map, Modifier.align(Alignment.TopEnd).padding(10.dp))
                    Credit(Modifier.align(Alignment.BottomEnd))
                    if (shown.isEmpty()) Column(Modifier.padding(28.dp).shadow(6.dp, RoundedCornerShape(4.dp)).background(C.paper, RoundedCornerShape(4.dp)).padding(18.dp)) {
                        BasicText(L("На карте пока пусто", "Nothing on the map yet"), style = heading.copy(fontSize = 21.sp))
                        BasicText(L("Когда пишете страницу, поставьте точку под строкой «где это было» – и она появится здесь.", "While writing a page, put a point under the line «where it was» – it will show up here."), Modifier.padding(top = 4.dp), style = body)
                    }
                    val opened = picked.mapNotNull { id -> shown.firstOrNull { it.id == id } }.sortedByDescending { it.day }
                    if (opened.isNotEmpty()) Column(Modifier.align(Alignment.BottomCenter).padding(start = 12.dp, end = 12.dp, bottom = 26.dp).widthIn(max = 520.dp).fillMaxWidth().shadow(8.dp, RoundedCornerShape(4.dp)).background(C.paper, RoundedCornerShape(4.dp))
                        .heightIn(max = 210.dp).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp)) {
                        opened.forEach { p ->
                            Row(Modifier.fillMaxWidth().clickable { app.go(Screen.Book(p.book, p.id)) }.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                Blot(Color(Mood.of(p.mood).color), Modifier.size(20.dp), p.id.toInt())
                                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                    BasicText(p.title, style = TextStyle(fontFamily = Serif, fontSize = 18.sp, color = C.ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    BasicText(listOfNotNull(dayText(p.day), app.shelf.name(p.book), p.place).joinToString(" · "), style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = C.ink2), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                BasicText(L("открыть ›", "open ›"), Modifier.padding(start = 8.dp), style = TextStyle(fontFamily = Hand, fontSize = 16.sp, color = C.leather))
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ---- putting a point ---- */

/** Asks for the place just once, when told to; nothing follows the phone afterwards. */
@SuppressLint("MissingPermission")
private suspend fun whereAmI(c: Context): Location? {
    val lm = c.getSystemService(LocationManager::class.java) ?: return null
    val on = lm.getProviders(true).filter { it != LocationManager.PASSIVE_PROVIDER }
    on.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.filter { System.currentTimeMillis() - it.time < 120_000 && it.accuracy < 200 }.minByOrNull { it.accuracy }?.let { return it }
    return withTimeoutOrNull(25_000) {
        suspendCancellableCoroutine { k ->
            val stop = CancellationSignal()
            var left = on.size
            if (left == 0) { k.resume(null); return@suspendCancellableCoroutine }
            on.forEach { p ->
                runCatching { LocationManagerCompat.getCurrentLocation(lm, p, stop, ContextCompat.getMainExecutor(c)) { l ->
                    left--
                    if (k.isActive && (l != null || left == 0)) { k.resume(l); stop.cancel() }
                } }.onFailure { left--; if (left == 0 && k.isActive) k.resume(null) }
            }
            k.invokeOnCancellation { stop.cancel() }
        }
    }
}

private fun allowed(c: Context) = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION).any { ContextCompat.checkSelfPermission(c, it) == PackageManager.PERMISSION_GRANTED }

/** «I'm here»: a function to call on a tap, and what to tell the owner meanwhile. */
@Composable
private fun rememberHere(found: (Double, Double) -> Unit): Pair<String?, () -> Unit> {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var say by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun look() {
        if (busy) return
        if (c.getSystemService(LocationManager::class.java)?.let { LocationManagerCompat.isLocationEnabled(it) } != true) { say = L("в телефоне выключена геолокация", "location is switched off on the phone"); return }
        busy = true; say = L("ищу, где вы…", "looking for you…")
        scope.launch {
            val l = whereAmI(c); busy = false
            if (l == null) say = L("место не нашлось – поставьте точку на карте сами", "couldn't find the place – put the point yourself") else { say = null; found(l.latitude, l.longitude) }
        }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.any { it }) look() else say = L("без разрешения место не узнать – точку можно поставить на карте", "no permission – you can still put the point on the map")
    }
    return say to { if (allowed(c)) look() else ask.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) }
}

/** Under the line «where it was»: a point on the map, or the place the owner is at now. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PointRow(app: App, d: Draft, change: (Draft) -> Unit) {
    var map by remember { mutableStateOf(false) }
    val now by androidx.compose.runtime.rememberUpdatedState(d)
    fun put(lat: Double, lon: Double) {
        // the nearest place already written about lends its name
        val known = app.shelf.pages.filter { it.hasPoint && !it.place.isNullOrBlank() }.map { it to metres(lat, lon, it.lat!!, it.lon!!) }.filter { it.second < 150 }.minByOrNull { it.second }?.first?.place
        change(now.copy(lat = lat, lon = lon, place = now.place.ifBlank { known.orEmpty() }))
    }
    val (say, here) = rememberHere(::put)
    val link = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = C.leather, textDecoration = TextDecoration.Underline)
    FlowRow(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (d.hasPoint) {
            BasicText(L("✓ точка на карте стоит", "✓ the point is on the map"), Modifier.padding(vertical = 4.dp), style = link.copy(color = C.green.takeIf { !C.dark } ?: C.ink2, textDecoration = null))
            BasicText(L("посмотреть", "see it"), Modifier.clickable { map = true }.padding(vertical = 4.dp), style = link)
            BasicText(L("убрать", "remove"), Modifier.clickable { change(d.copy(lat = null, lon = null)) }.padding(vertical = 4.dp), style = link)
        } else {
            BasicText(L("точка на карте", "a point on the map"), Modifier.clickable { map = true }.padding(vertical = 4.dp), style = link)
            BasicText(L("я сейчас здесь", "I'm here now"), Modifier.clickable(onClick = here).padding(vertical = 4.dp), style = link)
            // the same place as before: its point is known already
            app.shelf.pages.lastOrNull { it.hasPoint && d.place.isNotBlank() && it.place.equals(d.place.trim(), true) }?.let { p ->
                BasicText(L("как в прошлый раз", "same as last time"), Modifier.clickable { change(d.copy(lat = p.lat, lon = p.lon)) }.padding(vertical = 4.dp), style = link)
            }
        }
    }
    say?.let { BasicText(it, style = TextStyle(fontFamily = Hand, fontSize = 14.sp, color = C.ink2)) }
    if (map) PointDialog(app, d, { map = false }) { la, lo -> put(la, lo); map = false }
}

fun metres(a: Double, b: Double, c: Double, d: Double): Double {
    val r = Math.PI / 180
    val h = Math.sin((c - a) * r / 2).let { it * it } + Math.cos(a * r) * Math.cos(c * r) * Math.sin((d - b) * r / 2).let { it * it }
    return 2 * 6_371_000.0 * Math.asin(Math.sqrt(h.coerceIn(0.0, 1.0)))
}

/** The map moves under a wax drop in the middle; where it stands, the point is put. */
@Composable
private fun PointDialog(app: App, d: Draft, close: () -> Unit, done: (Double, Double) -> Unit) {
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.widthIn(max = 760.dp).fillMaxSize().background(C.wood).statusBarsPadding().navigationBarsPadding().padding(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BasicText(L("‹ отмена", "‹ cancel"), Modifier.clickable(onClick = close).padding(8.dp), style = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = Color(0xFFE9DCC0)))
                BasicText(d.place.ifBlank { L("Где это было?", "Where was it?") }, Modifier.weight(1f).padding(end = 8.dp), style = TextStyle(fontFamily = Serif, fontSize = 20.sp, color = C.cream, textAlign = TextAlign.End), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (ASKED !in app.profile.seen) Box(Modifier.fillMaxWidth().weight(1f).background(C.paper, RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) { Gate(app) {} }
            else {
                val last = app.shelf.pages.filter { it.hasPoint }.maxByOrNull { it.created }
                val map = rememberMap(GeoPoint(d.lat ?: last?.lat ?: 52.0, d.lon ?: last?.lon ?: 30.0), if (d.hasPoint) 15.0 else if (last != null) 10.0 else 4.0)
                val (say, here) = rememberHere { la, lo -> map.controller.setZoom(16.0); map.controller.setCenter(GeoPoint(la, lo)) }
                // a tap brings that spot under the drop
                remember { object : Overlay() {
                    override fun onSingleTapConfirmed(e: MotionEvent, m: MapView): Boolean { m.controller.animateTo(m.projection.fromPixels(e.x.toInt(), e.y.toInt())); return true }
                }.also { map.overlays.add(it) } }
                Box(Modifier.fillMaxWidth().weight(1f).shadow(6.dp).clip(RoundedCornerShape(4.dp)).background(C.paper2).border(3.dp, C.paper2, RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) {
                    AndroidView({ map }, Modifier.fillMaxSize())
                    Drop(Modifier.offset(y = (-25).dp).size(36.dp, 50.dp))
                    ZoomButtons(map, Modifier.align(Alignment.TopEnd).padding(10.dp))
                    Credit(Modifier.align(Alignment.BottomEnd))
                }
                BasicText(say ?: L("двигайте карту, чтобы место оказалось под сургучной каплей", "move the map until the place is under the wax drop"), Modifier.fillMaxWidth().padding(top = 8.dp), style = TextStyle(fontFamily = Hand, fontSize = 15.sp, color = Color(0xFFD9C8A8), textAlign = TextAlign.Center))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicText(L("я сейчас здесь", "I'm here now"), Modifier.padding(top = 14.dp).clickable(onClick = here).padding(horizontal = 10.dp, vertical = 8.dp), style = TextStyle(fontFamily = Hand, fontSize = 17.sp, color = C.goldText, textDecoration = TextDecoration.Underline))
                    Box(Modifier.weight(1f)) { BigButton(L("Поставить точку", "Put the point")) { map.mapCenter.let { done(it.latitude, it.longitude) } } }
                }
            }
        }
    }
}

/** A drop of red wax with its tip at the bottom centre. */
@Composable
private fun Drop(modifier: Modifier) = androidx.compose.foundation.Canvas(modifier) {
    val r = size.width / 2 - 1.dp.toPx(); val x = size.width / 2; val cy = r + 1.dp.toPx(); val tip = size.height
    val p = androidx.compose.ui.graphics.Path().apply {
        moveTo(x, tip); cubicTo(x - r * .35f, tip - r * .6f, x - r, cy + r * .75f, x - r, cy)
        arcTo(androidx.compose.ui.geometry.Rect(x - r, cy - r, x + r, cy + r), 180f, 180f, false); cubicTo(x + r, cy + r * .75f, x + r * .35f, tip - r * .6f, x, tip); close()
    }
    drawPath(p, androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color(0xFFC0392B), Color(0xFF7A1F16)), androidx.compose.ui.geometry.Offset(x - r * .3f, cy - r * .3f), r * 1.8f))
    drawPath(p, Color(0xFFE9D3A0), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
    drawCircle(Color(0xFFF6E7C4), r * .3f, androidx.compose.ui.geometry.Offset(x, cy))
}
