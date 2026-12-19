package app.folio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.folio.data.ChapterRow
import app.folio.domain.L

private enum class ChapterView { LIST, NAME, REMOVE }

/** In the writer, keep the page open behind the dialog, including unsaved edits. */
@Composable
fun ChapterControls(app: App, book: String, selected: Long? = null, select: (Long) -> Unit = {}) {
    val chapters = app.shelf.chaptersOf(book)
    var view by remember(book) { mutableStateOf<ChapterView?>(null) }
    var editing by remember(book) { mutableStateOf<ChapterRow?>(null) }
    val action = TextStyle(fontFamily = Serif, fontSize = 16.sp, color = if (C.dark) C.goldText else C.leather)
    fun name(c: ChapterRow?) { editing = c; view = ChapterView.NAME }

    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.weight(1f).border(1.dp, C.ink2.copy(alpha = .35f), RoundedCornerShape(8.dp))
            .clickable { view = ChapterView.LIST }.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (selected == null) BasicText(L("Изменить главы", "Edit chapters"), style = action)
            else {
                BasicText(L("Глава", "Chapter"), style = hand)
                BasicText(chapters.find { it.id == selected }?.title.orEmpty(), Modifier.weight(1f).padding(horizontal = 6.dp),
                    style = action, maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicText("▾", style = action)
            }
        }
        BasicText(L("+ Новая глава", "+ New chapter"), Modifier.clickable { name(null) }.padding(vertical = 12.dp, horizontal = 4.dp), style = action)
    }

    val screen = view ?: return
    var saving by remember { mutableStateOf(false) }
    fun back() {
        if (!saving) view = when (screen) {
            ChapterView.REMOVE -> ChapterView.NAME
            ChapterView.NAME -> if (editing == null) null else ChapterView.LIST
            ChapterView.LIST -> null
        }
    }
    Dialog(::back, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.widthIn(max = 440.dp).fillMaxWidth(.92f).heightIn(max = 600.dp)
            .background(C.paper, RoundedCornerShape(12.dp)).padding(horizontal = 20.dp, vertical = 12.dp)) {
            val c = editing
            key(screen) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(top = 8.dp)) {
                    when (screen) {
                        ChapterView.LIST -> {
                            SheetTitle(L("Главы", "Chapters"), app.shelf.name(book))
                            chapters.forEach { chapter ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    BasicText(chapter.title, Modifier.weight(1f)
                                        .background(if (chapter.id == selected) C.mark else C.paper, RoundedCornerShape(6.dp))
                                        .clickable {
                                            if (selected == null) name(chapter)
                                            else { select(chapter.id); view = null }
                                        }.padding(vertical = 12.dp, horizontal = 6.dp),
                                        style = TextStyle(fontFamily = Serif, fontSize = 18.sp, color = C.ink))
                                    BasicText(L("Изменить", "Edit"), Modifier.clickable { name(chapter) }.padding(12.dp), style = action)
                                }
                            }
                            BigButton(L("+ Новая глава", "+ New chapter")) { name(null) }
                        }
                        ChapterView.NAME -> {
                            var title by remember { mutableStateOf(c?.title.orEmpty()) }
                            val duplicate = chapters.any { it.id != c?.id && it.title.equals(title.trim(), ignoreCase = true) }
                            SheetTitle(if (c == null) L("Новая глава", "New chapter") else L("Изменить главу", "Edit chapter"), app.shelf.name(book))
                            Line(title, L("Название главы", "Chapter title"), null, { title = it.take(30) }, 20)
                            if (duplicate) BasicText(L("Такая глава уже есть", "This chapter already exists"), style = hand)
                            BigButton(if (c == null) L("Добавить", "Add") else L("Сохранить", "Save"),
                                enabled = !saving && title.isNotBlank() && !duplicate && title.trim() != c?.title) {
                                saving = true
                                app.run {
                                    if (c == null) select(addChapter(book, title)) else renameChapter(c, title)
                                    saving = false
                                    view = if (c == null) null else ChapterView.LIST
                                }
                            }
                            if (c != null && chapters.size > 1) {
                                BasicText(L("Удалить главу", "Delete chapter"), Modifier.clickable(enabled = !saving) {
                                    view = ChapterView.REMOVE
                                }.padding(vertical = 14.dp), style = action)
                            } else if (c != null) {
                                BasicText(L("Единственную главу можно переименовать. Чтобы удалить её, добавьте ещё одну.",
                                    "You can rename the only chapter. Add another chapter before deleting this one."),
                                    Modifier.padding(top = 12.dp), style = hand)
                            }
                        }
                        ChapterView.REMOVE -> if (c != null) {
                            val others = chapters.filter { it.id != c.id }
                            var target by remember { mutableStateOf(others.first()) }
                            SheetTitle(L("Удалить главу «${c.title}»?", "Delete chapter “${c.title}”?"))
                            val hasPages = app.shelf.pages.any { it.chapter == c.id }
                            val hasDraft = selected == c.id || remember { app.lib.draft()?.chapter == c.id }
                            if (hasPages || hasDraft) {
                                BasicText(L("Записи сохранятся. Выберите главу для переноса.", "Your writing will be kept. Choose a destination chapter."), style = hand)
                                others.forEach { other ->
                                    BasicText((if (target == other) "✓  " else "    ") + other.title,
                                        Modifier.fillMaxWidth().background(if (target == other) C.mark else C.paper, RoundedCornerShape(6.dp))
                                            .clickable(enabled = !saving) { target = other }.padding(12.dp), style = action)
                                }
                            }
                            BigButton(L("Удалить главу", "Delete chapter"), enabled = !saving) {
                                saving = true
                                app.run {
                                    if (removeChapter(c, target.id) && selected == c.id) select(target.id)
                                    saving = false
                                    view = ChapterView.LIST
                                }
                            }
                        }
                    }
                }
            }
            BasicText(if (screen == ChapterView.LIST) L("Готово", "Done") else L("Отмена", "Cancel"),
                Modifier.align(Alignment.CenterHorizontally).clickable(enabled = !saving, onClick = ::back)
                    .padding(horizontal = 24.dp, vertical = 12.dp), style = action)
        }
    }
}
