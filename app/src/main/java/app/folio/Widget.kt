package app.folio

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import app.folio.domain.L
import java.time.LocalDate

/** A book on the home screen: it shows whether it has eaten today, and a tap opens a new page. */
class Widget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = draw(c, m, ids)

    companion object {
        fun refresh(c: Context) {
            val m = AppWidgetManager.getInstance(c)
            draw(c, m, m.getAppWidgetIds(ComponentName(c, Widget::class.java)))
        }

        private fun draw(c: Context, m: AppWidgetManager, ids: IntArray) {
            if (ids.isEmpty()) return
            val bg = c.getSharedPreferences("folio_bg", Context.MODE_PRIVATE)
            val kind = (bg.getString("book", null) ?: "pocket").substringBefore('_')
            val fedToday = bg.getLong("fed", -1) == LocalDate.now().toEpochDay()
            // a fed book is calm, a waiting one sulks a little
            val img = c.resources.getIdentifier("book_${kind}_${if (fedToday) 0 else 5}", "drawable", c.packageName).takeIf { it != 0 } ?: R.drawable.book_pocket_0
            val open = PendingIntent.getActivity(c, 9, Intent(c, MainActivity::class.java).putExtra("open", "write").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val v = RemoteViews(c.packageName, R.layout.widget).apply {
                setImageViewResource(R.id.w_book, img)
                setTextViewText(R.id.w_text, if (fedToday) L("сыт · ещё страницу?", "fed · one more?") else L("ждёт страницу", "waiting for a page"))
                setOnClickPendingIntent(R.id.w_root, open)
            }
            ids.forEach { m.updateAppWidget(it, v) }
        }
    }
}
