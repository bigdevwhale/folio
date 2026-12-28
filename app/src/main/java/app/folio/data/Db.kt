package app.folio.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** A living book on the shelf. [id] is the kind ("elder") or kind_N ("wander_2") for a second one of the same kind. */
@Entity(tableName = "books")
data class BookRow(
    @PrimaryKey val id: String,
    val kind: String,
    val name: String? = null,
    val ord: Int = 0,
    /** Epoch day it last ate a page. */
    val fed: Long = 0,
    val bound: Long = 0,
    /** A cover colour of the owner's choice (ARGB), or null for the kind's own. */
    val cover: Long? = null,
    /** Page number it was left open at. */
    val last: Int = 0,
    /** Which keepsakes its pages carry, comma separated (see [Fields]); null – all of them. */
    val fields: String? = null,
    /** The name of the book's own field ("weather", "read"), or null for none. */
    val extra: String? = null,
    /** Another kind whose lettering the book writes in (bought in the shop), or null for its own. */
    val font: String? = null,
    /** Another kind whose paper the book is printed on, or null for its own. */
    val paper: String? = null,
)

@Entity(tableName = "chapters")
data class ChapterRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val book: String,
    val title: String,
    val ord: Int = 0,
)

/** A page – one note. Lists are stored as lines. Media paths are files under filesDir/media, or "res:<n>" for bundled pictures. */
@Entity(tableName = "pages")
data class PageRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val book: String,
    val chapter: Long,
    val day: Long,
    val title: String,
    val text: String = "",
    val mood: String = "muse",
    val music: String? = null,
    val place: String? = null,
    val people: String = "",
    val tags: String = "",
    val photo: String? = null,
    val gif: String? = null,
    val audio: String? = null,
    val voiceSec: Int = 0,
    val drawing: String? = null,
    val sticker: Int? = null,
    val linkUrl: String? = null,
    val linkTitle: String? = null,
    val vignette: Int = 0,
    val inbox: Boolean = false,
    val created: Long = 0,
    /** The value of the book's own field. */
    val extra: String? = null,
    /** Sealed with wax until this epoch day: the text stays hidden till then. */
    val sealed: Long? = null,
    /** Where pictures were moved by hand: JSON {"photo":[x,y,scale,turn],…} in dp from the text's top left. */
    val layout: String? = null,
    /** A song file attached to the page (media/…), played from its ticket. */
    val track: String? = null,
    /** The owner's own words under the photo; null – the title or the place stands there. */
    val caption: String? = null,
    /** Files kept with the page (tickets, PDFs, documents): media paths, one per line. */
    val files: String? = null,
    /** Photos after the first one, up to [MAX_PHOTOS] in all: JSON [{"p":path,"c":caption},…]. */
    val more: String? = null,
    /** The point on the map the owner put for this page. */
    val lat: Double? = null,
    val lon: Double? = null,
) {
    fun isSealed(day: Long = today()) = sealed != null && sealed > day
    val peopleList get() = people.lines().filter { it.isNotBlank() }
    val tagList get() = tags.lines().filter { it.isNotBlank() }
    val fileList get() = files.orEmpty().lines().filter { it.isNotBlank() }
    /** Every photo on the page, the first one included. */
    val shots: List<Shot> get() = listOfNotNull(photo?.let { Shot(it, caption.orEmpty()) }) + Shot.parse(more)
    val hasPoint get() = lat != null && lon != null
}

const val MAX_PHOTOS = 5

/** A photo on a page and the words written under it. */
data class Shot(val path: String, val caption: String = "") {
    companion object {
        fun parse(j: String?): List<Shot> = runCatching { array(org.json.JSONArray(j ?: return emptyList())) }.getOrDefault(emptyList())
        fun array(a: org.json.JSONArray) = (0 until a.length()).map { i -> a.getJSONObject(i).let { Shot(it.getString("p"), it.optString("c")) } }
        fun array(l: List<Shot>) = org.json.JSONArray(l.map { org.json.JSONObject().put("p", it.path).put("c", it.caption) })
        fun json(l: List<Shot>): String? = if (l.isEmpty()) null else array(l.map { it.copy(caption = it.caption.trim()) }).toString()
        /** The name a photo goes by in the page's layout: photo, photo2 … photo5. */
        fun key(i: Int) = if (i == 0) "photo" else "photo${i + 1}"
    }
}

/** 2: per-book fields and the book's own field. */
val M1_2 = object : androidx.room.migration.Migration(1, 2) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE books ADD COLUMN fields TEXT")
        db.execSQL("ALTER TABLE books ADD COLUMN extra TEXT")
        db.execSQL("ALTER TABLE pages ADD COLUMN extra TEXT")
    }
}

/** 3: lettering and paper per book, sealed pages. */
val M2_3 = object : androidx.room.migration.Migration(2, 3) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE books ADD COLUMN font TEXT")
        db.execSQL("ALTER TABLE books ADD COLUMN paper TEXT")
        db.execSQL("ALTER TABLE pages ADD COLUMN sealed INTEGER")
    }
}

/** 4: pictures placed by hand. */
val M3_4 = object : androidx.room.migration.Migration(3, 4) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) { db.execSQL("ALTER TABLE pages ADD COLUMN layout TEXT") }
}

/** 5: a song file per page. */
val M4_5 = object : androidx.room.migration.Migration(4, 5) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) { db.execSQL("ALTER TABLE pages ADD COLUMN track TEXT") }
}

/** 6: a caption under the photo, files kept with the page. */
val M5_6 = object : androidx.room.migration.Migration(5, 6) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE pages ADD COLUMN caption TEXT")
        db.execSQL("ALTER TABLE pages ADD COLUMN files TEXT")
    }
}

/** 7: several photos on a page, a point on the map. */
val M6_7 = object : androidx.room.migration.Migration(6, 7) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE pages ADD COLUMN more TEXT")
        db.execSQL("ALTER TABLE pages ADD COLUMN lat REAL")
        db.execSQL("ALTER TABLE pages ADD COLUMN lon REAL")
    }
}

/** The keepsakes a page may carry under its text. */
object Fields {
    const val MOOD = "mood"; const val PLACE = "place"; const val MUSIC = "music"; const val PEOPLE = "people"; const val THREAD = "thread"; const val TAGS = "tags"
    val ALL = listOf(MOOD, PLACE, MUSIC, PEOPLE, THREAD, TAGS)
    fun of(b: BookRow?): Set<String> = b?.fields?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: ALL.toSet()
}

/** A red thread between two pages ([a] < [b]). */
@Entity(tableName = "threads", primaryKeys = ["a", "b"])
data class ThreadRow(val a: Long, val b: Long)

@Dao
interface FolioDao {
    @Query("SELECT * FROM books ORDER BY ord") fun books(): Flow<List<BookRow>>
    @Query("SELECT * FROM chapters ORDER BY book, ord") fun chapters(): Flow<List<ChapterRow>>
    @Query("SELECT * FROM pages ORDER BY day, created") fun pages(): Flow<List<PageRow>>
    @Query("SELECT * FROM threads") fun threads(): Flow<List<ThreadRow>>

    @Query("SELECT COUNT(*) FROM books") suspend fun bookCount(): Int
    @Upsert suspend fun book(b: BookRow)
    @Query("DELETE FROM books WHERE id = :id") suspend fun deleteBook(id: String)
    @Insert suspend fun chapter(c: ChapterRow): Long
    @Update suspend fun updateChapter(c: ChapterRow)
    @Query("UPDATE pages SET chapter = :target WHERE book = :book AND chapter = :source")
    suspend fun moveChapterPages(book: String, source: Long, target: Long)
    @Query("DELETE FROM chapters WHERE id = :id") suspend fun deleteChapter(id: Long)
    @Insert suspend fun page(p: PageRow): Long
    @Update suspend fun updatePage(p: PageRow)
    @Query("DELETE FROM pages WHERE id = :id") suspend fun deletePage(id: Long)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun thread(t: ThreadRow)
    @Query("DELETE FROM threads WHERE a = :id OR b = :id") suspend fun dropThreads(id: Long)
    @Query("DELETE FROM threads WHERE a = :a AND b = :b") suspend fun unthread(a: Long, b: Long)

    @Query("UPDATE pages SET inbox = 0 WHERE book = :book") suspend fun unbox(book: String)
    @Query("SELECT * FROM books") suspend fun allBooks(): List<BookRow>
    @Query("SELECT * FROM chapters") suspend fun allChapters(): List<ChapterRow>
    @Query("SELECT * FROM pages ORDER BY day, created") suspend fun allPages(): List<PageRow>
    @Query("SELECT * FROM threads") suspend fun allThreads(): List<ThreadRow>
    @Query("DELETE FROM books") suspend fun clearBooks()
    @Query("DELETE FROM chapters") suspend fun clearChapters()
    @Query("DELETE FROM pages") suspend fun clearPages()
    @Query("DELETE FROM threads") suspend fun clearThreads()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putChapters(c: List<ChapterRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putPages(p: List<PageRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putBooks(b: List<BookRow>)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun putThreads(t: List<ThreadRow>)
}

@Database(entities = [BookRow::class, ChapterRow::class, PageRow::class, ThreadRow::class], version = 7, exportSchema = true)
abstract class FolioDb : RoomDatabase() {
    abstract fun dao(): FolioDao

    companion object {
        @Volatile private var one: FolioDb? = null
        fun get(c: Context) = one ?: synchronized(this) {
            one ?: Room.databaseBuilder(c.applicationContext, FolioDb::class.java, "folio.db").addMigrations(M1_2, M2_3, M3_4, M4_5, M5_6, M6_7).build().also { one = it }
        }
        /** Tests get a fresh database for every fresh application. */
        internal fun forget() { one = null }
    }
}
