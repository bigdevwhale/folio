package app.folio

import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import app.folio.data.Library
import app.folio.domain.Lang
import app.folio.ui.FolioTheme
import app.folio.ui.Root
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : AppCompatActivity() {
    /** Text shared from another app («Поделиться») – it opens a new page in the pocket notebook. */
    private val shared = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (resources.configuration.smallestScreenWidthDp < 600 && !isInMultiWindowMode) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        if (BuildConfig.DEMO && BuildConfig.DEMO_LANG.isNotEmpty() && AppCompatDelegate.getApplicationLocales().toLanguageTags() != BuildConfig.DEMO_LANG) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(BuildConfig.DEMO_LANG)); return
        }
        Lang.ru = resources.configuration.locales[0].language == "ru"
        enableEdgeToEdge()
        val lib = Library(applicationContext)
        take(intent)
        // `adb shell am start -n … --es open book:elder|ledger|spells|plates|write|bind` opens a screen directly
        val open = intent.getStringExtra("open")
        // a long press on the icon: «New page»
        runCatching {
            androidx.core.content.pm.ShortcutManagerCompat.setDynamicShortcuts(this, listOf(
                androidx.core.content.pm.ShortcutInfoCompat.Builder(this, "write").setShortLabel(app.folio.domain.L("Новая страница", "New page"))
                    .setIcon(androidx.core.graphics.drawable.IconCompat.createWithResource(this, R.drawable.book_pocket_0))
                    .setIntent(Intent(this, MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra("open", "write").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)).build()))
        }
        Remind.schedule(this)
        Widget.refresh(this)
        setContent { FolioTheme { Root(lib, open, shared, reopen) } }
    }

    /** «open» from a notification, the widget or a shortcut while the app is already running. */
    private val reopen = MutableStateFlow<String?>(null)

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); take(intent); intent.getStringExtra("open")?.let { reopen.value = it } }

    override fun onStop() { super.onStop(); Widget.refresh(this) }

    private fun take(i: Intent?) {
        if (i?.action == Intent.ACTION_SEND) i.getStringExtra(Intent.EXTRA_TEXT)?.let { shared.value = it }
    }
}

/** Switches the app language: "" follows the phone, "ru" or "en" pins it. */
fun setLanguage(tag: String) = AppCompatDelegate.setApplicationLocales(if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag))
