package app.folio.data

import app.folio.domain.L

/** The first shelf. A real install gets four books and a letter from the old tome; the demo build gets pages to look at. */
object Seed {
    private class P(val book: String, val ch: Int, val ago: Long, val title: String, val text: String, val mood: String, val place: String? = null,
                    val people: List<String> = emptyList(), val tags: List<String> = emptyList(), val photo: Int? = null, val music: String? = null,
                    val vign: Int = 0, val sticker: Int? = null, val gif: String? = null, val inbox: Boolean = false, val voice: Int = 0,
                    val at: Pair<Double, Double>? = null, val more: List<Shot> = emptyList(), val sealed: Long? = null)

    suspend fun plant(dao: FolioDao, demo: Boolean, lib: Library) {
        val t = today()
        val books = listOf(
            "elder" to listOf(L("Зима", "Winter"), L("Люди", "People"), L("Мысли", "Thoughts")),
            "wander" to if (demo) listOf(L("Грузия", "Georgia"), L("Карелия", "Karelia"), L("Хочу туда", "Someday"))
                else listOf(L("Первая глава", "Chapter one")),
            "ledger" to listOf(L("Дела", "Tasks"), L("Идеи для работы", "Work ideas")),
            "dream" to listOf(L("Стихи", "Verses"), L("Сны", "Dreams")),
            "pocket" to listOf(L("Всякое", "Odds and ends")),
        ).filter { demo || it.first != "ledger" }
        val ch = mutableMapOf<String, List<Long>>()
        books.forEachIndexed { i, (id, chapters) ->
            dao.book(BookRow(id, id, null, i, if (demo) t - listOf(1, 2, 5, 9, 0)[i] else t, t - 400))
            ch[id] = chapters.mapIndexed { j, c -> dao.chapter(ChapterRow(book = id, title = c, ord = j)) }
        }
        if (!demo) {
            dao.page(PageRow(book = "elder", chapter = ch["elder"]!![2], day = t, title = L("Письмо от Старины", "A letter from the Old Tome"),
                text = L("Здравствуйте. Мы – живые книги, и мы едим ваши записи.\n\nПишите в нас всё, что хочется сохранить: ==фразу, место, рецепт, сон==. Каждая страница – это капли чернил, а из капель переплетаются новые книги.\n\nЗа уголок страницу можно перелистнуть. Слова в [[двойных скобках]] сшивают страницы нитью.",
                    "Hello. We are living books, and we eat your notes.\n\nWrite in us whatever you want to keep: ==a phrase, a place, a recipe, a dream==. Every page earns drops of ink, and drops bind new books.\n\nPull a page by its corner to turn it. Words in [[double brackets]] sew pages together with a thread."),
                mood = "tender", vignette = 13, created = System.currentTimeMillis()))
            lib.setProfile { it.copy(ink = 20) }
            return
        }
        val ps = listOf(
            P("elder", 0, 4, L("Первый снег", "First snow"), L("Проснулись, а за окном всё белое. Маша сказала, что ==снег – это когда город на минуту забывает, какой он серый==. Пили какао у окна и никуда не торопились.\n\nХочу запомнить этот звук – когда шаги во дворе становятся мягкими.",
                "We woke up and everything outside was white. Masha said ==snow is when the city forgets for a minute how grey it is==. We drank cocoa by the window and hurried nowhere."),
                "tender", L("Петербург, Литейный", "St Petersburg, Liteyny"), listOf(L("Маша", "Masha")), listOf(L("снег", "snow"), L("утро", "morning"), L("Маша", "Masha")), 0, L("Земфира – Хочешь?", "Nina Simone – Feeling Good"), 0, at = 59.9440 to 30.3490),
            P("elder", 0, 365, L("Каток", "The rink"), L("Лёва впервые сам отпустил бортик. Проехал метра три и ==гордо упал, как взрослый==. Маша смеялась так, что пришлось сесть на лавку.\n\nГлинтвейн был ужасный, но горячий.",
                "Lyova let go of the rail on his own for the first time. He skated three metres and ==fell proudly, like a grown-up==. Masha laughed so hard she had to sit down."),
                "joy", L("Парк Горького", "Gorky Park"), listOf(L("Маша", "Masha"), L("Лёва", "Lyova")), listOf(L("снег", "snow"), L("коньки", "skates"), L("Лёва", "Lyova")), vign = 6, at = 55.7298 to 37.6010),
            P("elder", 1, 40, L("Бабушкины руки", "Grandmother's hands"), L("Мама чистила яблоки так же, как бабушка: одной длинной лентой. Я вдруг увидел, что у неё ==бабушкины руки==. Не сказал ей – испугался, что заплачем обе.",
                "Mum peeled apples just like Grandma did: in one long ribbon. Suddenly I saw she has ==Grandma's hands==. I didn't tell her."),
                "muse", L("Дача", "The dacha"), listOf(L("мама", "Mum")), listOf(L("семья", "family"), L("дача", "dacha"), L("яблоки", "apples")), vign = 12),
            P("elder", 2, 12, L("Чай с дождём", "Tea with rain"), L("Дождь стучал по навесу ровно, как метроном. Я никуда не спешил, впервые за месяц. ==Оказывается, покой – это когда не ждёшь следующей минуты.==",
                "Rain drummed on the awning, even as a metronome. For the first time in a month I wasn't rushing. ==Calm, it turns out, is not waiting for the next minute.=="),
                "calm", L("Кафе «Ласточка»", "The Swallow café"), tags = listOf(L("дождь", "rain"), L("чай", "tea")), photo = 1, music = "Ludovico Einaudi – Nuvole Bianche", vign = 1),
            P("wander", 0, 80, L("Тбилиси, серные бани", "Tbilisi, sulphur baths"), L("Петя торговался за веник так, будто покупал дом. Пар пахнет яйцами и ==чем-то очень древним==. Вышли на улицу – и город звенел.",
                "Petya haggled over a birch broom as if buying a house. The steam smells of eggs and ==something very old==. We stepped outside and the city was ringing."),
                "joy", L("Тбилиси", "Tbilisi"), listOf(L("Петя", "Petya")), listOf(L("Грузия", "Georgia"), L("баня", "bathhouse")), vign = 7, sticker = 0, at = 41.6880 to 44.8110),
            P("wander", 0, 76, L("Закат на пирсе", "Sunset on the pier"), L("Солнце садилось в море так медленно, что мы успели поспорить, движется ли оно вообще. ==Самые длинные полчаса в году.==",
                "The sun set into the sea so slowly we argued whether it was moving at all. ==The longest half hour of the year.=="),
                "calm", L("Батуми", "Batumi"), tags = listOf(L("море", "sea"), L("закат", "sunset"), L("Грузия", "Georgia")), photo = 2, vign = 19, at = 41.6520 to 41.6330),
            P("wander", 1, 130, L("Тропа на Воттоваару", "The trail to Vottovaara"), L("Вышли затемно, пока роса не поднялась. Сначала тропа идёт через ельник, <u>мягкая и тёмная</u>, потом мох редеет, и из-под него всё чаще смотрит камень. Петя нёс термос и молчал – верный знак, что ему нравится.\n\nНаверху камни стоят на трёх маленьких камушках, как на ножках. ==Тишина там другая – плотная.== Мы обошли три таких валуна и к четвёртому уже здоровались.\n\nОзёр сверху столько, что карта кажется <s>неточной</s> приблизительной: на ней их пять, а мы насчитали двенадцать. В самом маленьком вода <m3>чёрная и тёплая, как чай</m3>.\n\nНа обратном пути накрыл дождь. Спрятались под выворотнем, доели хлеб с солью и решили, что вернёмся <m2>осенью, когда мох станет рыжим</m2>. Петя записал это на билете от электрички, чтобы не отпереться.\n\nДо станции дошли в сумерках. Ноги гудели, рюкзаки пахли костром, и никто не полез за телефоном: сидели на ступеньках и слушали, как остывают рельсы.",
                "We left in the dark, before the dew lifted. First the trail runs through spruce, <u>soft and dim</u>, then the moss thins and stone looks out from under it more and more. Petya carried the thermos and said nothing – a sure sign he was happy.\n\nAt the top, boulders stand on three small pebbles like legs. ==The silence there is different – dense.== We walked round three of them and were greeting the fourth.\n\nFrom above there are so many lakes that the map looks <s>wrong</s> approximate: it shows five, and we counted twelve. In the smallest one the water is <m3>black and warm as tea</m3>.\n\nThe rain caught us on the way back. We hid under a fallen tree, finished the bread and salt and agreed to return <m2>in autumn, when the moss turns red</m2>. Petya wrote it down on his train ticket so that we couldn't back out.\n\nWe reached the station at dusk. Our legs hummed, the packs smelled of smoke, and nobody reached for a phone: we sat on the steps and listened to the rails cooling."),
                "awe", L("Карелия", "Karelia"), listOf(L("Петя", "Petya")), listOf(L("горы", "mountains"), L("поход", "hike")), photo = 3, vign = 4, at = 63.0750 to 32.6230,
                more = listOf(Shot("res:2", L("закат над озером", "sunset over the lake")), Shot("res:4", L("пирог на станции", "the pie at the station")))),
            P("wander", 2, 3, L("Себе через год", "To myself in a year"), L("Съездил?", "Did you go?"), "muse", vign = 8, sealed = 362),
            P("ledger", 0, 5, L("Итоги ноября", "November in sum"), L("— сдал отчёт (наконец)\n— 3 тренировки из 8\n— прочитал «Стоунера»\n— ==не ругался на себя за остальное==",
                "— handed in the report (at last)\n— 3 workouts of 8\n— read «Stoner»\n— ==didn't scold myself for the rest=="), "tired", tags = listOf(L("итоги", "totals"), L("работа", "work")), vign = 13),
            P("dream", 1, 9, L("Сон про поезд", "A dream about a train"), L("Поезд шёл по крышам, и на каждой станции продавали ==чужие воспоминания== в бумажных кульках.",
                "The train ran over the rooftops, and at every station they sold ==other people's memories== in paper cones."), "muse", tags = listOf(L("сны", "dreams"), L("поезд", "train")), vign = 5),
            P("dream", 0, 15, L("Строчки на ходу", "Lines on the go"), L("Фонарь качнулся – и тень\nпошла по снегу,\nкак будто ==кто-то ищет ключ==\nв моём кармане.",
                "The lamp swayed – and a shadow\nwalked across the snow,\nas if ==someone were looking for a key==\nin my pocket."), "tender", tags = listOf(L("стихи", "verses"), L("снег", "snow")), vign = 20, gif = "gif/g_0.gif"),
            P("pocket", 0, 0, L("Подслушано в метро", "Overheard on the metro"), L("Девочка лет пяти маме: «Ты не уставшая, ты просто ==выключенная. Тебя надо зарядить обнимашкой==».",
                "A girl of about five to her mum: «You're not tired, you're just ==switched off. You need charging with a hug==»."), "joy", tags = listOf(L("подслушано", "overheard")), vign = 11, inbox = true),
        )
        ps.forEachIndexed { i, p ->
            dao.page(PageRow(book = p.book, chapter = ch[p.book]!![p.ch], day = t - p.ago, title = p.title, text = p.text, mood = p.mood, music = p.music, place = p.place,
                people = p.people.joinToString("\n"), tags = p.tags.joinToString("\n"), photo = p.photo?.let { "res:$it" }, gif = p.gif?.let { "asset:$it" },
                sticker = p.sticker, vignette = p.vign, inbox = p.inbox, created = i.toLong(),
                lat = p.at?.first, lon = p.at?.second, more = Shot.json(p.more), sealed = p.sealed?.let { t + it }))
        }
        listOf(1L to 2L, 4L to 10L, 3L to 5L, 1L to 7L, 9L to 11L, 8L to 4L).forEach { (a, b) -> dao.thread(ThreadRow(a, b)) }
        lib.setProfile { it.copy(ink = 142, coached = true) }
    }
}
