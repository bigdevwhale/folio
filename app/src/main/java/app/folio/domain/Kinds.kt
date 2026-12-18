package app.folio.domain

/** The app speaks Russian or English; set once from the activity's locale. */
object Lang { var ru = true }

fun L(ru: String, en: String) = if (Lang.ru) ru else en

fun plural(n: Int, one: String, few: String, many: String): String {
    val a = n % 100; val b = n % 10
    return when { a in 11..14 -> many; b == 1 -> one; b in 2..4 -> few; else -> many }
}

/** What a book likes to eat: pages with this get double drops. */
enum class Like { LINKS, PLACE, LIST, MOOD, QUICK, FOOD, PHOTO;
    val stamp get() = when (this) {
        LINKS -> L("нити", "threads"); PLACE -> L("места", "places"); LIST -> L("списки", "lists"); MOOD -> L("настроения", "moods")
        QUICK -> L("записки на бегу", "quick notes"); FOOD -> L("рецепты", "recipes"); PHOTO -> L("картинки", "pictures")
    }
}

/**
 * One of the six living books. [id] is also the art key (book_<id>_<frame>) and the paper (paper_<id>).
 * Fonts and page looks live in [BookLook].
 */
enum class Kind(val id: String, val fem: Boolean, val cover: Long, val like: Like) {
    ELDER("elder", false, 0xFF5A221D, Like.LINKS),
    WANDER("wander", true, 0xFF8A5A32, Like.PLACE),
    LEDGER("ledger", false, 0xFF2F4A3A, Like.LIST),
    DREAM("dream", true, 0xFF5A3550, Like.MOOD),
    POCKET("pocket", false, 0xFF2A2624, Like.QUICK),
    COOK("cook", true, 0xFF9A4A3A, Like.FOOD);

    val title get() = when (this) {
        ELDER -> L("Старина", "Old Tome"); WANDER -> L("Бродяжка", "Rover"); LEDGER -> L("Счетовод", "Ledger")
        DREAM -> L("Мечта", "Dreamy"); POCKET -> L("Крошка", "Pip"); COOK -> L("Пышка", "Bun")
    }
    /** «Скормить …» */
    val dative get() = when (this) {
        ELDER -> L("Старине", "Old Tome"); WANDER -> L("Бродяжке", "Rover"); LEDGER -> L("Счетоводу", "Ledger")
        DREAM -> L("Мечте", "Dreamy"); POCKET -> L("Крошке", "Pip"); COOK -> L("Пышке", "Bun")
    }
    val sort get() = when (this) {
        ELDER -> L("старый фолиант", "old tome"); WANDER -> L("путевой альбом", "travel album"); LEDGER -> L("конторская книга", "ledger")
        DREAM -> L("альбом стихов", "verse album"); POCKET -> L("карманный блокнот", "pocket notebook"); COOK -> L("книга рецептов", "recipe book")
    }
    val short get() = when (this) {
        ELDER -> L("фолиант", "tome"); WANDER -> L("альбом", "album"); LEDGER -> L("конторская", "ledger")
        DREAM -> L("тетрадь стихов", "verses"); POCKET -> L("блокнот", "notebook"); COOK -> L("рецепты", "recipes")
    }
    val character get() = when (this) {
        ELDER -> L("мудрый и неторопливый", "wise and unhurried"); WANDER -> L("непоседа и выдумщица", "restless and inventive")
        LEDGER -> L("ворчун, пунктуален, втайне заботлив", "grumpy, punctual, secretly caring"); DREAM -> L("застенчивая и нежная", "shy and tender")
        POCKET -> L("шустрый и дерзкий, младший", "quick and cheeky, the youngest"); COOK -> L("хлебосольная и тёплая", "warm and generous")
    }
    val likes get() = when (this) {
        ELDER -> L("старые воспоминания и нити между страницами", "old memories and threads between pages")
        WANDER -> L("места: за штемпель – двойные капли", "places: a postmark earns double drops")
        LEDGER -> L("дела, итоги и списки", "tasks, totals and lists"); DREAM -> L("стихи, сны и настроения", "verses, dreams and moods")
        POCKET -> L("быстрые записки на бегу", "quick notes on the run"); COOK -> L("рецепты, застолья, запахи", "recipes, feasts and smells")
    }
    /** The question of the day, the text field's hint. */
    val question get() = when (this) {
        ELDER -> L("Что сегодня было тёплого?", "What was warm today?"); WANDER -> L("Где ты была сегодня, куда бы сбежала?", "Where were you today, where would you run off to?")
        LEDGER -> L("Что сделано сегодня? Хоть одна строчка.", "What got done today? Even one line."); DREAM -> L("Что тебе снилось? Хоть обрывок.", "What did you dream? Even a scrap.")
        POCKET -> L("Быстро! Что заметил?", "Quick! What did you notice?"); COOK -> L("Что ели? С кем сидели за столом?", "What did you eat? Who was at the table?")
    }
    val saying get() = when (this) {
        ELDER -> L("Не спеши. Хорошая страница вызревает, как варенье.", "No hurry. A good page ripens like jam.")
        WANDER -> L("Я пахну поездами. Принеси мне новый город!", "I smell of trains. Bring me a new town!")
        LEDGER -> L("Четыре дня без единой строки. Я не жалуюсь. Я фиксирую.", "Four days without a line. I'm not complaining. I'm noting it.")
        DREAM -> L("…ой, я задремала. Мне снились твои строчки.", "…oh, I dozed off. I dreamt of your lines.")
        POCKET -> L("Я всё ношу в кармане. Три записки ещё не разобраны!", "I carry it all in my pocket. Three notes still unsorted!")
        COOK -> L("Садись, я как раз всё записала.", "Sit down, I've just written it all up.")
    }
    /** How a newly bound book introduces itself; [n] is its name. */
    fun intro(n: String) = when (this) {
        ELDER -> L("Позвольте представиться – $n. Я никуда не тороплюсь: хорошая страница вызревает, как варенье. А если свяжете две страницы нитью – отплачу вдвойне.",
            "Allow me – $n. I am never in a hurry: a good page ripens like jam. Tie two pages with a thread and I'll pay you double.")
        WANDER -> L("Я $n! На полке сидеть – тоска зелёная. Тащи мне города, дворы, вокзалы: за каждый штемпель – двойные капли. Ну что, куда сегодня сбежим?",
            "I'm $n! Sitting on a shelf is dreadfully dull. Bring me towns, yards, stations: every postmark earns double drops. So, where shall we run off to today?")
        LEDGER -> L("$n. К вашим услугам. Дела, итоги, списки – всё учту до последней запятой. За аккуратный список плачу вдвойне. Опозданий не терплю. Почти.",
            "$n. At your service. Tasks, totals, lists – I'll account for every comma. A tidy list pays double. I don't tolerate lateness. Mostly.")
        DREAM -> L("Ой… здравствуй. Я $n. Пиши в меня разными чернилами – грустными, нежными, сонными. Когда настроения меняются, я расцветаю.",
            "Oh… hello. I'm $n. Write in me with all sorts of inks – sad, tender, sleepy. When moods change, I bloom.")
        POCKET -> L("$n на связи! Кидай в меня всё на бегу: мысль, фразу, адрес из лифта. Разберём потом. Чем быстрее – тем вкуснее!",
            "$n here! Throw everything in on the run: a thought, a phrase, an address from the lift. We'll sort it later. The faster, the tastier!")
        COOK -> L("Заходи-заходи, $n уже чайник поставила! Неси рецепты и застолья: кто был, чем пахло, что не доели. За рецепт – двойная порция капель.",
            "Come in, come in, $n has the kettle on! Bring recipes and feasts: who came, what it smelled like, what was left. A recipe earns a double helping of drops.")
    }
    val chatter get() = when (this) {
        ELDER -> listOf(L("Хм… помню, как ты меня впервые открыл.", "Hm… I remember when you first opened me."), L("Не торопись. Страницы подождут.", "Don't rush. The pages will wait."), L("В мои годы каждая нитка – на вес золота.", "At my age every thread is worth its weight in gold."))
        WANDER -> listOf(L("Пахнет дождём… поехали куда-нибудь?", "Smells like rain… shall we go somewhere?"), L("Ещё один штемпель – и я лопну от счастья.", "One more postmark and I'll burst with joy."), L("У меня в кармашке билет. Куда – не скажу.", "I've a ticket in my pocket. Where to – I won't say."))
        LEDGER -> listOf(L("Я всё записываю. Даже то, чего вы не пишете.", "I note everything. Even what you don't write."), L("Бродяжка, не прыгай по полке.", "Rover, stop bouncing on the shelf."), L("Порядок – это когда всё на своей странице.", "Order is everything on its own page."))
        DREAM -> listOf(L("…мне снились облака из бумаги.", "…I dreamt of paper clouds."), L("Тише… я сочиняю.", "Hush… I'm composing."), L("Как красиво сегодня за окном.", "How lovely it is outside today."))
        POCKET -> listOf(L("Эй! Я тут!", "Hey! Over here!"), L("Быстрее, быстрее, пиши!", "Quick, quick, write!"), L("Я маленький, но вмещаю всё.", "I'm small, but I hold everything."))
        COOK -> listOf(L("Кто голодный? Я – всегда.", "Who's hungry? Me, always."), L("Пахнет корицей…", "Smells of cinnamon…"), L("Записала бы кто рецепт пирога!", "Someone write down that pie recipe!"))
    }

    companion object { fun of(id: String) = entries.firstOrNull { it.id == id } ?: ELDER }
}

/**
 * A mood is the colour of ink the page is written in. Eight come with the app; the owner may
 * recolour or rename them and mix inks of their own (kept in the profile as [MoodSpec]).
 * Moods are equal by id, so a page keeps its mood when its colour changes.
 */
class Mood(val id: String, val color: Long, private val name: String? = null) {
    val own get() = id.startsWith("own_")
    val title: String get() = name ?: when (id) {
        "joy" -> L("радость", "joy"); "calm" -> L("покой", "calm"); "sad" -> L("грусть", "sadness"); "tender" -> L("нежность", "tenderness")
        "worry" -> L("тревога", "worry"); "tired" -> L("усталость", "weariness"); "awe" -> L("восторг", "awe"); "muse" -> L("раздумье", "musing")
        else -> id
    }
    override fun equals(other: Any?) = other is Mood && other.id == id
    override fun hashCode() = id.hashCode()

    companion object {
        val JOY = Mood("joy", 0xFFC99A2E); val CALM = Mood("calm", 0xFF3F6B52); val SAD = Mood("sad", 0xFF4B6584); val TENDER = Mood("tender", 0xFFB0707A)
        val WORRY = Mood("worry", 0xFF6B4A6E); val TIRED = Mood("tired", 0xFF7D766C); val AWE = Mood("awe", 0xFF8E2F2A); val MUSE = Mood("muse", 0xFF8A6A45)
        val base = listOf(JOY, CALM, SAD, TENDER, WORRY, TIRED, AWE, MUSE)
        /** The moods to choose from, the owner's changes applied; kept as Compose state so every screen follows. */
        private val state = androidx.compose.runtime.mutableStateOf(base)
        val entries: List<Mood> get() = state.value
        /** Moods taken away: their pages keep the ink they were written in. */
        private var gone: Map<String, Mood> = emptyMap()
        fun use(specs: List<MoodSpec>) {
            val by = specs.associateBy { it.id }
            val mine = base.map { b -> by[b.id]?.let { Mood(b.id, it.color, it.name.ifBlank { null }) } ?: b }.filter { by[it.id]?.hidden != true } +
                specs.filter { it.id.startsWith("own_") && !it.hidden }.map { Mood(it.id, it.color, it.name) }
            gone = specs.filter { it.hidden }.associate { it.id to Mood(it.id, it.color, it.name.ifBlank { null }) }
            if (mine != entries || mine.zip(entries).any { (a, b) -> a.color != b.color || a.title != b.title }) state.value = mine
        }
        fun of(id: String?) = entries.firstOrNull { it.id == id } ?: gone[id] ?: base.firstOrNull { it.id == id } ?: MUSE
    }
}

/** The owner's word about one mood: a new name or colour for a built-in one, or a whole new ink. */
data class MoodSpec(val id: String, val name: String, val color: Long, val hidden: Boolean = false)

/** Book levels by page count. */
object Levels {
    private val at = intArrayOf(0, 5, 12, 30, 80, 200)
    fun of(pages: Int) = at.indexOfLast { pages >= it }.coerceAtLeast(0)
    fun title(l: Int) = when (l) {
        0 -> L("Тетрадка", "Jotter"); 1 -> L("Книжица", "Booklet"); 2 -> L("Том", "Volume")
        3 -> L("Фолиант", "Folio"); 4 -> L("Манускрипт", "Manuscript"); else -> L("Реликвия", "Relic")
    }
    fun next(pages: Int): Int? = at.firstOrNull { it > pages }
    fun start(l: Int) = at[l.coerceIn(0, at.lastIndex)]
}

val ROMAN = listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII")

/** A margin vignette for a page, chosen by what the page is about. */
fun pickVignette(text: String, seed: Int): Int {
    val t = text.lowercase()
    val m = listOf("чай|кофе|какао|tea|coffee" to 0, "дожд|rain" to 1, "велосипед|bike" to 2, "кот|кош|cat" to 3, "гор|поход|hike|mountain" to 4,
        "трамва|метро|поезд|train|tram" to 5, "вдвоём|свидан|кафе|date|cafe" to 6, "зонт|umbrella" to 7, "цвет|сирен|весна|flower|spring" to 8,
        "свеч|вечер|candle|evening" to 9, "лодк|ручей|boat" to 10, "ночь|луна|сон|night|moon|dream" to 11, "дом|семь|home|family" to 12,
        "книг|чита|book|read" to 13, "фото|снимок|photo" to 14, "музык|гитар|песн|music|song" to 15, "суп|пирог|рецепт|обед|soup|pie|recipe|dinner" to 16,
        "лес|ёлк|сосн|forest" to 17, "письм|идея|letter|idea" to 18, "море|пирс|парус|sea" to 19, "ключ|секрет|key|secret" to 20,
        "шар|мечт|полёт|balloon|fly" to 21, "прогулк|шли|ботин|walk" to 22, "вишн|лето|ягод|summer|berry" to 23)
    for ((re, i) in m) if (Regex(re).containsMatchIn(t)) return i
    return ((seed * 7919) % 24 + 24) % 24
}
