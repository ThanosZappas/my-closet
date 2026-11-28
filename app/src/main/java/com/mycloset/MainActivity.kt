package com.mycloset

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.mycloset.data.AppLanguage
import com.mycloset.data.AppLocale
import com.mycloset.data.ThemeMode
import com.mycloset.ui.ClosetApp

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        // Android 12 and older: apply the language chosen in Settings.
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Debug builds can be driven from adb for screenshots, e.g.
        //   adb shell am start -n com.mycloset/.MainActivity --es route outfit/3 --es theme OCEAN
        val route = if (BuildConfig.DEBUG) intent?.getStringExtra("route") else null
        if (BuildConfig.DEBUG) {
            intent?.getStringExtra("theme")?.let { runCatching { container.settings.setTheme(ThemeMode.valueOf(it)) } }
            intent?.getStringExtra("lang")?.let { tag ->
                val lang = AppLanguage.entries.firstOrNull { it.tag == tag } ?: AppLanguage.SYSTEM
                if (AppLocale.current(this) != lang) AppLocale.set(this, lang)
            }
        }
        setContent { ClosetApp(container, route) }
    }
}
