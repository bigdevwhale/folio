package app.folio

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import app.folio.domain.Kind
import app.folio.domain.L
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** The evening reminder: once a day at the chosen time a book asks for its page – unless one was already written today. */
object Remind {
    private const val CHANNEL = "evening"

    fun set(c: Context, minutes: Int) {
        c.getSharedPreferences("folio_bg", Context.MODE_PRIVATE).edit().putInt("remind", minutes).apply()
        schedule(c)
    }

    fun schedule(c: Context) {
        val m = c.getSharedPreferences("folio_bg", Context.MODE_PRIVATE).getInt("remind", -1)
        val am = c.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(c, 7, Intent(c, RemindReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        am.cancel(pi)
        if (m < 0) return
        var at = LocalDate.now().atTime(m / 60, m % 60)
        if (!at.isAfter(LocalDateTime.now().plusSeconds(30))) at = at.plusDays(1)
        val ms = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        // a window of ten minutes is kind to the battery and needs no exact-alarm permission
        am.setWindow(AlarmManager.RTC_WAKEUP, ms, 10 * 60_000L, pi)
    }

    fun notify(c: Context) {
        val bg = c.getSharedPreferences("folio_bg", Context.MODE_PRIVATE)
        if (bg.getLong("fed", -1) == LocalDate.now().toEpochDay()) return
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, L("Вечерняя страница", "Evening page"), NotificationManager.IMPORTANCE_DEFAULT))
        val kind = Kind.of((bg.getString("book", null) ?: "pocket").substringBefore('_'))
        val lines = listOf(
            L("${kind.title} ждёт страницу. ${kind.question}", "${kind.title} is waiting for a page. ${kind.question}"),
            L("Пара строк о сегодняшнем дне – и ${kind.title} будет сыт.", "A couple of lines about today and ${kind.title} is fed."),
            L("Чернила высыхают. Что сегодня было?", "The ink is drying. What happened today?"),
        )
        val open = PendingIntent.getActivity(c, 8, Intent(c, MainActivity::class.java).putExtra("open", "write").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_quill).setContentTitle(L("Фолиант", "Folio"))
            .setContentText(lines[(LocalDate.now().dayOfYear) % lines.size]).setStyle(NotificationCompat.BigTextStyle().bigText(lines[(LocalDate.now().dayOfYear) % lines.size]))
            .setContentIntent(open).setAutoCancel(true).build()
        runCatching { nm.notify(1, n) }
    }
}

class RemindReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == Intent.ACTION_BOOT_COMPLETED || i.action == Intent.ACTION_MY_PACKAGE_REPLACED) { Remind.schedule(c); return }
        Remind.notify(c)
        Remind.schedule(c)
    }
}
