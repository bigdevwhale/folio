package app.folio.data

import android.content.Context
import android.net.Uri
import app.folio.domain.Kind
import app.folio.domain.L
import app.folio.domain.Mood
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** The whole library in one file, and back; and a plain Markdown copy to read anywhere. */
object Backup {
    private fun JSONObject.str(k: String) = if (isNull(k) || !has(k)) null else getString(k)
    private fun JSONObject.lng(k: String) = if (isNull(k) || !has(k)) null else getLong(k)
    private fun JSONObject.int(k: String) = if (isNull(k) || !has(k)) null else getInt(k)

    /** A media path as it is stored inside the archive: media/<name>; bundled "res:"/"asset:" stay as they are. */
    private fun rel(path: String?) = path?.let { if (it.startsWith("res:") || it.startsWith("asset:")) it else "media/" + File(it).name }
    private fun abs(path: String?, media: File) = path?.let { if (it.startsWith("media/")) File(media, it.removePrefix("media/")).path else it }

    /** The name a kept file was attached under: media/<8 chars>-<name>. */
    fun fileName(path: String) = File(path).name.let { n -> if (n.length > 9 && n[8] == '-') n.substring(9) else n }

    /** Writes books, chapters, pages, threads, the profile and every media file into a zip. */
    suspend fun save(c: Context, lib: Library, dao: FolioDao, to: Uri, profile: Profile) {
        val o = JSONObject().put("v", 4).put("profile", profile.json())
        o.put("books", JSONArray(dao.allBooks().map { b ->
            JSONObject().put("id", b.id).put("kind", b.kind).put("name", b.name).put("ord", b.ord).put("fed", b.fed).put("bound", b.bound)
                .put("cover", b.cover).put("last", b.last).put("fields", b.fields).put("extra", b.extra).put("font", b.font).put("paper", b.paper)
        }))
        o.put("chapters", JSONArray(dao.allChapters().map { JSONObject().put("id", it.id).put("book", it.book).put("title", it.title).put("ord", it.ord) }))
        o.put("pages", JSONArray(dao.allPages().map { p ->
            JSONObject().put("id", p.id).put("book", p.book).put("chapter", p.chapter).put("day", p.day).put("title", p.title).put("text", p.text)
                .put("mood", p.mood).put("music", p.music).put("place", p.place).put("people", p.people).put("tags", p.tags).put("photo", rel(p.photo))
                .put("gif", rel(p.gif)).put("audio", rel(p.audio)).put("voiceSec", p.voiceSec).put("drawing", rel(p.drawing)).put("sticker", p.sticker)
                .put("linkUrl", p.linkUrl).put("linkTitle", p.linkTitle).put("vignette", p.vignette).put("inbox", p.inbox).put("created", p.created)
                .put("extra", p.extra).put("sealed", p.sealed).put("layout", p.layout).put("track", rel(p.track))
                .put("caption", p.caption).put("files", p.fileList.takeIf { it.isNotEmpty() }?.let { fs -> JSONArray(fs.map { rel(it) }) })
                .put("more", Shot.parse(p.more).takeIf { it.isNotEmpty() }?.let { l -> Shot.array(l.map { it.copy(path = rel(it.path)!!) }) }).put("lat", p.lat).put("lon", p.lon)
        }))
        o.put("threads", JSONArray(dao.allThreads().map { JSONObject().put("a", it.a).put("b", it.b) }))
        c.contentResolver.openOutputStream(to)!!.use { os ->
            ZipOutputStream(os).use { z ->
                z.putNextEntry(ZipEntry("folio.json")); z.write(o.toString().toByteArray()); z.closeEntry()
                lib.media.listFiles()?.forEach { f -> z.putNextEntry(ZipEntry("media/" + f.name)); f.inputStream().use { it.copyTo(z) }; z.closeEntry() }
            }
        }
    }

    /** Replaces everything with what the archive holds. Returns the number of pages, or null if the file isn't a Folio copy. */
    suspend fun load(c: Context, lib: Library, dao: FolioDao, from: Uri): Int? {
        var json: String? = null
        val media = lib.media
        c.contentResolver.openInputStream(from)!!.use { ins ->
            ZipInputStream(ins).use { z ->
                var e = z.nextEntry
                while (e != null) {
                    if (e.name == "folio.json") json = z.readBytes().decodeToString()
                    else if (e.name.startsWith("media/") && !e.isDirectory) {
                        val name = File(e.name).name
                        if (!name.contains("..")) File(media, name).outputStream().use { z.copyTo(it) }
                    }
                    e = z.nextEntry
                }
            }
        }
        val o = JSONObject(json ?: return null)
        val books = o.getJSONArray("books").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.map { b ->
            BookRow(b.getString("id"), b.getString("kind"), b.str("name"), b.optInt("ord"), b.optLong("fed"), b.optLong("bound"), b.lng("cover"), b.optInt("last"),
                b.str("fields"), b.str("extra"), b.str("font"), b.str("paper"))
        }
        val chapters = o.getJSONArray("chapters").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.map { ChapterRow(it.getLong("id"), it.getString("book"), it.getString("title"), it.optInt("ord")) }
        val pages = o.getJSONArray("pages").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.map { p ->
            PageRow(p.getLong("id"), p.getString("book"), p.getLong("chapter"), p.getLong("day"), p.getString("title"), p.optString("text"), p.optString("mood", "muse"),
                p.str("music"), p.str("place"), p.optString("people"), p.optString("tags"), abs(p.str("photo"), media), abs(p.str("gif"), media), abs(p.str("audio"), media),
                p.optInt("voiceSec"), abs(p.str("drawing"), media), p.int("sticker"), p.str("linkUrl"), p.str("linkTitle"), p.optInt("vignette"), p.optBoolean("inbox"),
                p.optLong("created"), p.str("extra"), p.lng("sealed"), p.str("layout"), abs(p.str("track"), media),
                caption = p.str("caption"), files = p.optJSONArray("files")?.let { a -> (0 until a.length()).mapNotNull { abs(a.getString(it), media) } }?.joinToString("\n")?.ifEmpty { null },
                more = p.optJSONArray("more")?.let { a -> Shot.json(Shot.array(a).map { it.copy(path = abs(it.path, media)!!) }) },
                lat = p.optDouble("lat").takeIf { !it.isNaN() }, lon = p.optDouble("lon").takeIf { !it.isNaN() })
        }
        val threads = o.getJSONArray("threads").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.map { ThreadRow(it.getLong("a"), it.getLong("b")) }
        dao.clearThreads(); dao.clearPages(); dao.clearChapters(); dao.clearBooks()
        dao.putBooks(books); dao.putChapters(chapters); dao.putPages(pages); dao.putThreads(threads)
        o.optString("profile").takeIf { it.isNotEmpty() }?.let { saved -> val pr = Profile.of(saved); lib.setProfile { pr } }
        return pages.size
    }

    /** One Markdown file per book, pictures beside them – readable in any notes app. */
    suspend fun markdown(c: Context, lib: Library, dao: FolioDao, to: Uri) {
        val books = dao.allBooks(); val chapters = dao.allChapters(); val pages = dao.allPages()
        c.contentResolver.openOutputStream(to)!!.use { os ->
            ZipOutputStream(os).use { z ->
                val used = mutableSetOf<String>()
                books.sortedBy { it.ord }.forEach { b ->
                    val name = b.name ?: Kind.of(b.kind).title
                    val sb = StringBuilder("# $name\n\n")
                    chapters.filter { it.book == b.id }.sortedBy { it.ord }.forEach { ch ->
                        val ps = pages.filter { it.chapter == ch.id && it.book == b.id }
                        if (ps.isEmpty()) return@forEach
                        sb.append("## ${ch.title}\n\n")
                        ps.forEach { p ->
                            sb.append("### ${p.title}\n\n_${LocalDate.ofEpochDay(p.day)}").append(p.place?.let { " · $it" } ?: "")
                                .append(" · ${Mood.of(p.mood).title}_\n\n")
                            sb.append(app.folio.domain.Marks.markdown(p.text)).append("\n\n")
                            p.track?.let { f -> used += f; sb.append("[♫ ${p.music ?: File(f).name}](media/${File(f).name})\n\n") }
                            (p.shots + listOfNotNull(p.drawing?.let { Shot(it) })).filter { !it.path.startsWith("res:") }.forEach { (f, words) ->
                                val n = File(f).name; used += f; sb.append("![${words.replace("]", ")")}](media/$n)\n\n")
                            }
                            p.fileList.forEach { f -> used += f; sb.append("[📎 ${fileName(f)}](media/${File(f).name})\n\n") }
                            val meta = listOfNotNull(p.music?.let { "♫ $it" }, p.peopleList.takeIf { it.isNotEmpty() }?.let { L("с кем: ", "with: ") + it.joinToString() },
                                p.tagList.takeIf { it.isNotEmpty() }?.joinToString(" ") { "#" + it.replace(' ', '_') }, p.extra,
                                if (p.hasPoint) "geo:%.5f,%.5f".format(java.util.Locale.US, p.lat, p.lon) else null)
                            if (meta.isNotEmpty()) sb.append(meta.joinToString(" · ")).append("\n\n")
                            sb.append("---\n\n")
                        }
                    }
                    z.putNextEntry(ZipEntry(name.replace(Regex("[\\\\/:*?\"<>|]"), "_") + ".md")); z.write(sb.toString().toByteArray()); z.closeEntry()
                }
                used.forEach { f -> File(f).takeIf { it.exists() }?.let { file -> z.putNextEntry(ZipEntry("media/" + file.name)); file.inputStream().use { it.copyTo(z) }; z.closeEntry() } }
            }
        }
    }
}
