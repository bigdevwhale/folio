# Changelog

<!--
Telegram: end each version's section with a hidden block for the StillCraft chat. Start it with a
line "<!-- tg", then 2-4 short lines in Russian for users (what is new, what is fixed), no markdown,
then close it like any HTML comment. The release notes carry it, and the chat bot posts those lines.
-->

## [1.1.1] - 2027-01-01

### Changed
- **New package name: `app.folio.shelf`.** The old one, `app.folio`, is taken by another app on Google Play. Android treats this version as a separate app: it installs next to the old one and starts with an empty shelf.

**To move your library:** in the old Folio open the settings, «Library copy» → «save to a file». In the new one choose «restore» in the same place and pick that file. Check that everything is there before you remove the old app.

<!-- tg
У «Фолианта» новое имя пакета: старое в Google Play занято другим приложением
Эта версия ставится рядом со старой, и полка в ней пустая
Чтобы перенести книги, в старом приложении открой настройки: «Копия библиотеки» – «сохранить в файл». В новом там же нажми «восстановить» и выбери этот файл
Старое приложение удаляй, только когда проверишь, что всё на месте
-->

## [1.1.0] - 2026-12-28

### Added
- **A real marker (#8, #12).** Select words and pick a pen: five see-through marker colours, underline or strike-through. With nothing selected, the pen marks the word at the cursor or whatever you type next. The signs around the words are no longer shown; old pages keep their yellow marks.
- **Long entries turn sideways (#9).** An entry that does not fit the screen now lies on several pages, and no line or picture is cut in two. To scroll up and down as before, open «⋯ → The book's dress → Long entries»; every book has its own switch.
- **A map of places (#10).** Put a point under «where it was», or tap «I'm here now» to use the phone's location once. All points are on one map: in the Grimoire on the Spells screen, in a book's «⋯» menu and in the index of places. Tap a mark to open its page.
- **Up to five photos on a page (#11),** each with its own caption. Move, turn and resize them one by one.
- **A wax seal in the contents (#13)** next to every sealed entry.

### Changed
- Folio now asks for internet access, used only to load the OpenStreetMap map while you look at it, and for location, used only when you tap «I'm here now». Pages, photos and points stay on the phone.
- The search and the ledger no longer see the marker signs, and the search does not show words from sealed pages.

<!-- tg
Маркер теперь работает: выделите слова и выберите цвет. Цветов пять, а ещё можно подчеркнуть или зачеркнуть.
Длинные записи листаются вбок, как страницы книги. Если привычнее прокручивать – переключатель в оформлении каждой книги.
Появилась карта мест: ставьте точку к записи и смотрите все отметки сразу. Карта загружается из интернета, а записи и точки остаются в телефоне.
На страницу помещается до пяти фото, а запечатанные записи в оглавлении отмечены сургучом.
-->

## [1.0.5] - 2026-12-22

### Fixed
- **Several index words again (#6).** The field swallowed the comma as soon as it was typed, so the words ran together. After tapping a suggested word the cursor now stands at the end, ready for the next one.

<!-- tg
В «Словах для указателя» снова ставится запятая: можно перечислить сколько угодно слов.
После нажатия на подсказанное слово курсор встаёт в конец строки, и можно сразу писать дальше.
-->

## [1.0.4] - 2026-12-20

- Write your own caption under a photo. Tap the caption on the photo while writing.
- New sentences in the title and text start with a capital letter.
- Tap a thread under a page to turn to the page it is tied to, even in another book.
- Attach files to a page, such as plane tickets, theatre tickets and PDFs. Tap a file on the page to open it. Files go into backups and the Markdown export.

<!-- tg
«Фолиант» 1.0.4: под фото теперь можно написать свою подпись — нажмите на неё при записи.
Предложения начинаются с большой буквы, а нить под страницей ведёт прямо на связанную страницу.
К странице можно приложить файлы: билеты, PDF, документы. Они открываются одним нажатием и попадают в резервную копию.
-->

## [1.0.3] - 2026-12-19

- Read and write in portrait or landscape on tablets. On wide screens, browse the contents or index beside the open page.
- In the wide editor, tools and fields sit beside your draft. Your text and reading position carry over when you resize the window.
- The bookshelf, drawing canvas and bookplate grid now fit the available space. Phones keep the familiar portrait layout.

<!-- tg
«Фолиант» 1.0.3 теперь поддерживает обе ориентации экрана на планшетах.
На широком экране слева видно оглавление или указатель, справа — открытую страницу.
В редакторе вклейки и поля теперь рядом с текстом. При повороте экрана черновик сохраняется.
-->

## [1.0.2] - 2026-12-19

- Create a chapter while writing or from the table of contents. Tap an empty chapter to write its first page.
- Rename chapters or delete them and choose where to move their pages and draft.
- On a new shelf, Rover starts with one chapter. Georgia and Karelia are now demo examples only. Existing books keep their chapters.

<!-- tg
В «Фолианте» 1.0.2 можно добавить свою главу прямо во время записи.
Чтобы переименовать или удалить главу, откройте «Главы» → «Изменить главы».
При удалении выберите, куда перенести записи. Все страницы сохранятся.
-->

## [1.0.1] - 2026-12-18

- The sticker sets on the new-page screen are pills now, like the chapters, and wrap onto a second line: «Праздник» and «Мои» are no longer cut off at the edge, and the key of a locked set sits inside its pill.

<!-- tg
«Фолиант» 1.0.1: наборы наклеек на экране новой страницы больше не обрезаются у края.
Вкладки стали такими же, как у глав, а ключик закрытого набора теперь внутри вкладки.
-->

## [1.0.0] - 2026-12-18

First release.

- A shelf of living books (Old Tome, Rover, Ledger, Dreamy, Pip, Bun) that eat pages, pay drops of ink and grow from a jotter to a relic.
- Pages with a marker, photos, drawings, voice notes, gifs, stickers (six sets and your own) and a song file; moods as ink colours, your own moods too.
- Per-book margin fields, threads between pages picked from a list, pictures you can move with the text flowing around them.
- Paper-like page turning, contents and index, a book card, lettering and paper for each book, wax seals, quote postcards.
- The ledger, spells, ex libris, an evening reminder, a widget, a code or fingerprint lock, a library copy and Markdown export.
- Russian and English.

<!-- tg skip -->
