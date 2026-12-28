package app.folio.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.withTransaction
import app.folio.domain.Kind
import app.folio.domain.L
import app.folio.domain.Levels
import app.folio.domain.Like
import app.folio.domain.Marks
import app.folio.domain.Mood
import app.folio.domain.pickVignette
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

private val Context.prefs by preferencesDataStore("folio")
private val KEY = stringPreferencesKey("profile")

fun today() = LocalDate.now().toEpochDay()
fun isNight() = LocalTime.now().let { it.hour >= 23 || it.hour < 6 }

/** What the app remembers besides the books: drops of ink, purchases and settings. */
data class Profile(
    val ink: Int = 20,
    val coached: Boolean = false,
    val memDone: Long = 0,
    val qDone: Long = 0,
    /** "full", "calm" or "off" */
    val anim: String = "full",
    /** "often", "rare" or "off" */
    val chat: String = "rare",
    val big: Boolean = false,
    val owned: Set<String> = emptySet(),
    /** red threads between linked books on the shelf */
    val threads: Boolean = true,
    /** saved spells: a name and its runes as "kind:value" */
    val spells: List<Pair<String, List<String>>> = emptyList(),
    /** screens whose first-visit hint was already read */
    val seen: Set<String> = emptySet(),
    /** the evening reminder, minutes after midnight; -1 – off */
    val remind: Int = -1,
    /** SHA-256 of the lock PIN, or null – no lock */
    val pin: String? = null,
    /** the fingerprint may open the lock too */
    val bio: Boolean = false,
    /** skip the book eating the page – a short toast instead */
    val quick: Boolean = false,
    /** where the last page went: the writing sheet opens there */
    val lastBook: String? = null,
    val lastChapter: Long = 0,
    /** the shelf's backdrop: "shelf", "desk" or "night" (the last two are bought) */
    val room: String = "shelf",
    /** rough notebooks the owner writes in for good: their pages need no sorting */
    val keep: Set<String> = emptySet(),
    /** the owner's moods: new inks and changes to the eight built-in ones */
    val moods: List<app.folio.domain.MoodSpec> = emptyList(),
    /** books whose ruled paper goes without the red margins */
    val clean: Set<String> = emptySet(),
    /** books whose long entries are scrolled up and down instead of turned like pages */
    val scroll: Set<String> = emptySet(),
    /** "light", "dark" or "system" */
    val theme: String = "light",
) {
    fun json(): String = JSONObject().put("ink", ink).put("coached", coached).put("memDone", memDone).put("qDone", qDone)
        .put("anim", anim).put("chat", chat).put("big", big).put("owned", JSONArray(owned.toList())).put("threads", threads)
        .put("spells", JSONArray(spells.map { (n, r) -> JSONObject().put("n", n).put("r", JSONArray(r)) })).put("seen", JSONArray(seen.toList()))
        .put("remind", remind).put("pin", pin ?: "").put("bio", bio).put("quick", quick).put("lastBook", lastBook ?: "").put("lastChapter", lastChapter).put("room", room).put("keep", JSONArray(keep.toList()))
        .put("moods", JSONArray(moods.map { JSONObject().put("id", it.id).put("n", it.name).put("c", it.color).put("h", it.hidden) })).put("clean", JSONArray(clean.toList())).put("scroll", JSONArray(scroll.toList())).put("theme", theme).toString()

    companion object {
        fun of(s: String?): Profile {
            if (s.isNullOrEmpty()) return Profile()
            val o = JSONObject(s)
            fun strs(k: String) = o.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
            return Profile(
                ink = o.optInt("ink", 20), coached = o.optBoolean("coached"), memDone = o.optLong("memDone"), qDone = o.optLong("qDone"),
                anim = o.optString("anim", "full"), chat = o.optString("chat", "rare"), big = o.optBoolean("big"), owned = strs("owned").toSet(),
                threads = o.optBoolean("threads", true),
                spells = o.optJSONArray("spells")?.let { a -> (0 until a.length()).map { i -> a.getJSONObject(i).let { x -> x.getString("n") to x.getJSONArray("r").let { r -> (0 until r.length()).map { r.getString(it) } } } } } ?: emptyList(),
                seen = strs("seen").toSet(), remind = o.optInt("remind", -1), pin = o.optString("pin").ifEmpty { null }, bio = o.optBoolean("bio"),
                quick = o.optBoolean("quick"), lastBook = o.optString("lastBook").ifEmpty { null }, lastChapter = o.optLong("lastChapter"), room = o.optString("room", "shelf"), keep = strs("keep").toSet(),
                moods = o.optJSONArray("moods")?.let { a -> (0 until a.length()).map { i -> a.getJSONObject(i).let { x -> app.folio.domain.MoodSpec(x.getString("id"), x.optString("n"), x.getLong("c"), x.optBoolean("h")) } } } ?: emptyList(),
                clean = strs("clean").toSet(), scroll = strs("scroll").toSet(), theme = o.optString("theme", "light"),
            )
        }
    }
}

/** How a book feels today: which art frame to show and a word for its name tag. */
data class Mien(val frame: Int, val word: String)

/** Everything on the shelves, loaded at once (a commonplace book stays small enough for memory). */
data class Shelf(val books: List<BookRow>, val chapters: List<ChapterRow>, val pages: List<PageRow>, val threads: List<ThreadRow>) {
    fun book(id: String) = books.firstOrNull { it.id == id }
    fun kind(id: String) = Kind.of(book(id)?.kind ?: id.substringBefore('_'))
    fun name(id: String) = book(id)?.name ?: kind(id).title
    fun pagesOf(id: String) = pages.filter { it.book == id }
    fun chaptersOf(id: String) = chapters.filter { it.book == id }
    fun page(id: Long) = pages.firstOrNull { it.id == id }
    fun linksOf(id: Long) = threads.mapNotNull { if (it.a == id) it.b else if (it.b == id) it.a else null }
    fun level(id: String) = Levels.of(pagesOf(id).size)
    fun fields(id: String) = Fields.of(book(id))

    /** Words used on two pages or more are "learned": they become runes for spells. */
    val learned: Map<String, Int> by lazy { pages.flatMap { it.tagList }.groupingBy { it }.eachCount() }

    /** The page from about a year ago that the old tome wants to show, if any. */
    fun memory(): PageRow? = pages.filter { today() - it.day >= 300 }.minByOrNull { kotlin.math.abs(today() - it.day - 365) }

    fun mien(b: BookRow, fedNow: String?, memDone: Long): Mien {
        val fem = Kind.of(b.kind).fem
        if (fedNow == b.id) return Mien(1, L(if (fem) "довольна" else "доволен", "pleased"))
        if (isNight()) return Mien(3, L("спит", "asleep"))
        val d = today() - b.fed
        if (b.kind == "elder" && memDone != today() && memory() != null) return Mien(4, L("вспоминает", "remembering"))
        if (d >= 8) return Mien(3, L("дремлет", "dozing"))
        if (d >= 4) return Mien(5, L("скучает", "misses you"))
        if (d == 0L) return Mien(1, L("сыт", "fed"))
        return Mien(0, L("ждёт", "waiting"))
    }
}

/** A page being written (or edited when [edit] is set). */
data class Draft(
    val book: String,
    val chapter: Long,
    val title: String = "",
    val text: String = "",
    val mood: Mood? = null,
    val music: String = "",
    val place: String = "",
    val people: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val photo: String? = null,
    val gif: String? = null,
    val audio: String? = null,
    val voiceSec: Int = 0,
    val drawing: String? = null,
    val sticker: Int? = null,
    val linkUrl: String? = null,
    val linkTitle: String? = null,
    val edit: Long? = null,
    val qday: Boolean = false,
    val extra: String = "",
    val layout: String = "",
    val track: String? = null,
    val caption: String = "",
    /** files kept with the page: media paths */
    val files: List<String> = emptyList(),
    /** threads to draw on saving, and ones to cut (page ids) */
    val links: List<Long> = emptyList(),
    val cut: List<Long> = emptyList(),
    /** photos after the first one */
    val more: List<Shot> = emptyList(),
    val lat: Double? = null,
    val lon: Double? = null,
) {
    val empty get() = title.isBlank() && text.isBlank() && photo == null && gif == null && drawing == null && audio == null && files.isEmpty()
    val hasPicture get() = photo != null || gif != null || drawing != null
    val hasPoint get() = lat != null && lon != null
    val shots: List<Shot> get() = listOfNotNull(photo?.let { Shot(it, caption) }) + more
    fun withShots(l: List<Shot>) = copy(photo = l.firstOrNull()?.path, caption = l.firstOrNull()?.caption.orEmpty(), more = l.drop(1).take(MAX_PHOTOS - 1))

    /** Takes the [i]th photo off; the ones after it keep the places they were moved to by hand. */
    fun dropShot(i: Int): Draft {
        val n = shots.size
        val moved = runCatching { JSONObject(layout) }.getOrNull()?.let { o ->
            for (k in i until n) o.remove(Shot.key(k)).also { _ -> if (k + 1 < n) o.opt(Shot.key(k + 1))?.let { o.put(Shot.key(k), it) } }
            if (o.length() == 0) "" else o.toString()
        } ?: layout
        return withShots(shots.filterIndexed { k, _ -> k != i }).copy(layout = moved)
    }

    fun json(): String = JSONObject().put("book", book).put("chapter", chapter).put("title", title).put("text", text).put("mood", mood?.id ?: "")
        .put("music", music).put("place", place).put("people", JSONArray(people)).put("tags", JSONArray(tags)).put("photo", photo ?: "").put("gif", gif ?: "")
        .put("audio", audio ?: "").put("voiceSec", voiceSec).put("drawing", drawing ?: "").put("sticker", sticker ?: -1).put("linkUrl", linkUrl ?: "")
        .put("linkTitle", linkTitle ?: "").put("extra", extra).put("layout", layout).put("track", track ?: "").put("caption", caption).put("files", JSONArray(files)).put("links", JSONArray(links)).put("cut", JSONArray(cut))
        .put("more", Shot.array(more)).put("lat", lat).put("lon", lon).toString()

    companion object {
        fun of(s: String): Draft? = runCatching {
            val o = JSONObject(s)
            fun str(k: String) = o.optString(k).ifEmpty { null }
            fun list(k: String) = o.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
            Draft(o.getString("book"), o.getLong("chapter"), o.optString("title"), o.optString("text"), str("mood")?.let { Mood.of(it) }, o.optString("music"),
                o.optString("place"), list("people"), list("tags"), str("photo"), str("gif"), str("audio"), o.optInt("voiceSec"), str("drawing"),
                o.optInt("sticker", -1).takeIf { it >= 0 }, str("linkUrl"), str("linkTitle"), extra = o.optString("extra"), layout = o.optString("layout"), track = str("track"),
                caption = o.optString("caption"), files = list("files"),
                links = o.optJSONArray("links")?.let { a -> (0 until a.length()).map { a.getLong(it) } } ?: emptyList(),
                cut = o.optJSONArray("cut")?.let { a -> (0 until a.length()).map { a.getLong(it) } } ?: emptyList(),
                more = o.optJSONArray("more")?.let { Shot.array(it) } ?: emptyList(),
                lat = o.optDouble("lat").takeIf { !it.isNaN() }, lon = o.optDouble("lon").takeIf { !it.isNaN() })
        }.getOrNull()
    }
}

/** What happened when a book ate a page. */
data class Fed(val page: Long, val drops: Int, val why: List<String>, val woke: Boolean, val levelUp: String?, val newWords: List<String>, val links: Int)

class Library(private val c: Context) {
    private val db = FolioDb.get(c)
    private val dao = db.dao()
    val media get() = c.filesDir.resolve("media").also { it.mkdirs() }

    val shelf: Flow<Shelf> = combine(dao.books(), dao.chapters(), dao.pages(), dao.threads()) { b, ch, p, t -> Shelf(b, ch, p, t) }
    val profile: Flow<Profile> = c.prefs.data.map { Profile.of(it[KEY]) }

    suspend fun setProfile(f: (Profile) -> Profile) { c.prefs.edit { it[KEY] = f(Profile.of(it[KEY])).json() } }

    /** The unfinished new page: kept in a file on every change, so a sheet closed by mistake loses nothing. */
    private val draftFile get() = c.filesDir.resolve("draft.json")
    fun saveDraft(d: Draft?) = runCatching { if (d == null || d.empty || d.edit != null) draftFile.delete() else draftFile.writeText(d.json()) }
    fun draft(): Draft? = runCatching { draftFile.takeIf { it.exists() }?.readText()?.let { Draft.of(it) } }.getOrNull()

    /** A few plain values the reminder reads outside the app. */
    val bg get() = c.getSharedPreferences("folio_bg", Context.MODE_PRIVATE)

    /** Spends drops on something from the shop; false if there aren't enough. */
    suspend fun buy(item: String, price: Int): Boolean {
        if (profile.first().ink < price) return false
        setProfile { it.copy(ink = it.ink - price, owned = it.owned + item) }
        return true
    }

    /** Seals a page with wax until [until] for [SEAL] drops. */
    suspend fun seal(p: PageRow, until: Long): Boolean {
        if (profile.first().ink < SEAL) return false
        dao.updatePage(p.copy(sealed = until))
        setProfile { it.copy(ink = it.ink - SEAL) }
        return true
    }

    suspend fun backup(to: android.net.Uri) = Backup.save(c, this, dao, to, profile.first())
    suspend fun restore(from: android.net.Uri) = Backup.load(c, this, dao, from)
    suspend fun markdown(to: android.net.Uri) = Backup.markdown(c, this, dao, to)

    suspend fun seedIfEmpty(demo: Boolean) { if (dao.bookCount() == 0) Seed.plant(dao, demo, this) }

    /** Titles in [[double brackets]] become threads to those pages. */
    private suspend fun threadsFor(id: Long, text: String, s: Shelf): Int {
        var n = 0
        Regex("\\[\\[(.+?)]]").findAll(Marks.plain(text)).forEach { m ->
            val t = m.groupValues[1].trim().lowercase()
            s.pages.firstOrNull { it.id != id && it.title.lowercase() == t }?.let { dao.thread(ThreadRow(minOf(id, it.id), maxOf(id, it.id))); n++ }
        }
        return n
    }

    suspend fun feed(d: Draft): Fed {
        val s = shelf.first()
        val b = s.book(d.book)!!
        val k = s.kind(d.book)
        val row = PageRow(
            book = d.book, chapter = d.chapter, day = today(), title = d.title.trim().ifEmpty { L("Без названия", "Untitled") }, text = d.text,
            mood = (d.mood ?: Mood.MUSE).id, music = d.music.ifBlank { null }, place = d.place.ifBlank { null },
            people = d.people.joinToString("\n"), tags = d.tags.joinToString("\n"), photo = d.photo, gif = d.gif, audio = d.audio, voiceSec = d.voiceSec,
            drawing = d.drawing, sticker = d.sticker, linkUrl = d.linkUrl, linkTitle = d.linkTitle, extra = d.extra.trim().ifEmpty { null }, layout = d.layout.ifEmpty { null }, track = d.track,
            caption = d.caption.trim().ifEmpty { null }, files = d.files.joinToString("\n").ifEmpty { null },
            more = Shot.json(d.more), lat = d.lat, lon = d.lon,
            vignette = pickVignette(d.title + " " + d.text + " " + d.tags.joinToString(" "), s.pages.size), inbox = k == Kind.POCKET && d.book !in profile.first().keep, created = System.currentTimeMillis(),
        )
        if (d.edit != null) {
            val old = s.page(d.edit)!!
            dao.updatePage(row.copy(id = old.id, day = old.day, created = old.created, vignette = old.vignette, inbox = old.inbox && d.book == old.book && k == Kind.POCKET && d.book !in profile.first().keep))
            threadsFor(old.id, d.text, s)
            d.cut.forEach { unlink(old.id, it) }; d.links.forEach { link(old.id, it) }
            return Fed(old.id, 0, emptyList(), false, null, emptyList(), 0)
        }
        val id = dao.page(row)
        d.links.forEach { link(id, it) }
        val links = threadsFor(id, d.text, s) + d.links.size
        var drops = 3
        val why = mutableListOf<String>()
        if (d.qday) { drops += 2; why += L("вопрос дня", "question of the day") }
        if (links > 0) { drops += 2; why += L("нить", "a thread") }
        if (d.hasPicture || d.audio != null || d.track != null || d.linkUrl != null || d.files.isNotEmpty()) { drops += 1; why += L("вклейка", "a keepsake") }
        if (Marks.parse(d.text).inks.isNotEmpty()) { drops += 1; why += L("маркер", "a highlight") }
        when (k.like) {
            Like.PLACE -> if (d.place.isNotBlank() || d.hasPoint) { drops += 3; why += L("любимое – штемпель", "favourite: a postmark") }
            Like.MOOD -> if (d.mood != null) { drops += 2; why += L("любимое – настроение", "favourite: a mood") }
            Like.LIST -> if (Regex("(^|\\n)\\s*[-—–•]").containsMatchIn(d.text)) { drops += 2; why += L("любимое – список", "favourite: a list") }
            Like.LINKS -> if (links > 0) { drops += 2; why += L("любимое – нить", "favourite: a thread") }
            Like.PHOTO -> if (d.hasPicture) { drops += 2; why += L("любимое – картинка", "favourite: a picture") }
            Like.FOOD -> if (Regex("рецепт|ели|пирог|суп|обед|ужин|recipe|dinner|cake|soup", RegexOption.IGNORE_CASE).containsMatchIn(d.title + d.text)) { drops += 2; why += L("любимое – рецепт", "favourite: a recipe") }
            Like.QUICK -> {}
        }
        val woke = today() - b.fed >= 4
        if (woke) { drops += 2; why += L("разбудили", "woke it up") }
        dao.book(b.copy(fed = today()))
        setProfile { it.copy(ink = it.ink + drops, qDone = if (d.qday) today() else it.qDone, lastBook = d.book, lastChapter = d.chapter) }
        bg.edit().putLong("fed", today()).putString("book", d.book).apply()
        saveDraft(null)
        val before = s.pagesOf(d.book).size
        val lb = Levels.of(before); val la = Levels.of(before + 1)
        val learned = s.learned
        val fresh = d.tags.distinct().filter { (learned[it] ?: 0) == 1 }
        return Fed(id, drops, why, woke, if (la > lb) Levels.title(la) else null, fresh, links)
    }

    suspend fun delete(p: PageRow) { dao.deletePage(p.id); dao.dropThreads(p.id) }
    suspend fun restore(p: PageRow) { dao.page(p) }
    /** Moves pages into another book's chapter; they are no longer unsorted. */
    suspend fun move(ps: List<PageRow>, book: String, chapter: Long) { ps.forEach { dao.updatePage(it.copy(book = book, chapter = chapter, inbox = false)) } }
    suspend fun saveBook(b: BookRow) = dao.book(b)
    suspend fun savePage(p: PageRow) = dao.updatePage(p)
    /** A rough notebook kept for good: its pages lose the «to sort» stamp, new ones never get it. */
    suspend fun keep(book: String, on: Boolean) {
        setProfile { it.copy(keep = if (on) it.keep + book else it.keep - book) }
        if (on) dao.unbox(book)
    }
    suspend fun addChapter(book: String, title: String): Long = db.withTransaction {
        require(title.isNotBlank())
        val last = dao.allChapters().filter { it.book == book }.maxOfOrNull { it.ord } ?: -1
        dao.chapter(ChapterRow(book = book, title = title.trim(), ord = last + 1))
    }

    suspend fun renameChapter(c: ChapterRow, title: String) {
        require(title.isNotBlank())
        dao.updateChapter(c.copy(title = title.trim()))
    }

    /** Keep page ids, threads, seals and inbox flags intact. A book always retains a chapter. */
    suspend fun removeChapter(c: ChapterRow, target: Long): Boolean {
        val removed = db.withTransaction {
            val chapters = dao.allChapters().filter { it.book == c.book }
            if (target == c.id || chapters.none { it.id == target } || chapters.none { it.id == c.id }) return@withTransaction false
            dao.moveChapterPages(c.book, c.id, target)
            dao.deleteChapter(c.id)
            true
        }
        if (removed) {
            draft()?.takeIf { it.book == c.book && it.chapter == c.id }?.let { saveDraft(it.copy(chapter = target)) }
            setProfile { if (it.lastBook == c.book && it.lastChapter == c.id) it.copy(lastChapter = target) else it }
        }
        return removed
    }
    suspend fun link(a: Long, b: Long) { if (a != b) dao.thread(ThreadRow(minOf(a, b), maxOf(a, b))) }
    suspend fun unlink(a: Long, b: Long) = dao.unthread(minOf(a, b), maxOf(a, b))

    /** Binds a new book for 120 drops; returns its id. */
    suspend fun bind(kind: Kind, name: String?, cover: Long?, chapter: String): String? {
        val s = shelf.first()
        val p = profile.first()
        if (p.ink < PRICE_BOOK || s.books.size >= MAX_BOOKS) return null
        var id = kind.id
        if (s.book(id) != null) { var i = 2; while (s.book("${kind.id}_$i") != null) i++; id = "${kind.id}_$i" }
        dao.book(BookRow(id, kind.id, name?.takeIf { it.isNotBlank() && it != kind.title }, (s.books.maxOfOrNull { it.ord } ?: 0) + 1, today(), today(), cover))
        dao.chapter(ChapterRow(book = id, title = chapter.ifBlank { L("Первая глава", "Chapter one") }))
        setProfile { it.copy(ink = it.ink - PRICE_BOOK) }
        return id
    }

    companion object {
        const val PRICE_BOOK = 120
        const val SEAL = 10
        const val MAX_BOOKS = 30
    }
}
