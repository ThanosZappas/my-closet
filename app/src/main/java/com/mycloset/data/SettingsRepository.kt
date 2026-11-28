package com.mycloset.data

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.core.content.edit
import com.mycloset.data.model.TemperatureBand
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.util.Locale

enum class ThemeMode { SYSTEM, WINE, OCEAN }

enum class TempUnit { CELSIUS, FAHRENHEIT }

enum class SortOrder { NEWEST, MOST_WORN, LEAST_WORN, RATING, LAST_WORN }

enum class AppLanguage(val tag: String?) { SYSTEM(null), ENGLISH("en"), GREEK("el") }

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val unit: TempUnit = TempUnit.CELSIUS,
    val weatherEnabled: Boolean = false,
    val sort: SortOrder = SortOrder.NEWEST,
    /** The conditions picked by hand on Today, valid for [manualBandDay] only. */
    val manualBand: TemperatureBand? = null,
    val manualBandDay: Long = 0,
    /** Saved place the weather is for. */
    val activePlaceId: Long? = null,
) {
    fun manualBandFor(day: LocalDate): TemperatureBand? = manualBand.takeIf { manualBandDay == day.toEpochDay() }
}

/**
 * Plain SharedPreferences, read synchronously at start-up so the first frame already has the
 * right theme (no flash of the wrong palette).
 */
class SettingsRepository(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun setTheme(theme: ThemeMode) = write { copy(theme = theme) }
    fun setUnit(unit: TempUnit) = write { copy(unit = unit) }
    fun setWeatherEnabled(enabled: Boolean) = write { copy(weatherEnabled = enabled) }
    fun setSort(sort: SortOrder) = write { copy(sort = sort) }
    fun setActivePlace(id: Long?) = write { copy(activePlaceId = id) }
    fun setManualBand(band: TemperatureBand?, day: LocalDate) =
        write { copy(manualBand = band, manualBandDay = day.toEpochDay()) }

    private fun write(change: AppSettings.() -> AppSettings) {
        _settings.update { old ->
            old.change().also { new ->
                prefs.edit {
                    putString(K_THEME, new.theme.name)
                    putString(K_UNIT, new.unit.name)
                    putBoolean(K_WEATHER, new.weatherEnabled)
                    putString(K_SORT, new.sort.name)
                    putString(K_MANUAL_BAND, new.manualBand?.name)
                    putLong(K_MANUAL_DAY, new.manualBandDay)
                    putLong(K_PLACE, new.activePlaceId ?: -1L)
                }
            }
        }
    }

    private fun read() = AppSettings(
        theme = enumOr(prefs.getString(K_THEME, null), ThemeMode.SYSTEM),
        unit = enumOr(prefs.getString(K_UNIT, null), defaultUnit()),
        weatherEnabled = prefs.getBoolean(K_WEATHER, false),
        sort = enumOr(prefs.getString(K_SORT, null), SortOrder.NEWEST),
        manualBand = prefs.getString(K_MANUAL_BAND, null)?.let { runCatching { TemperatureBand.valueOf(it) }.getOrNull() },
        manualBandDay = prefs.getLong(K_MANUAL_DAY, 0),
        activePlaceId = prefs.getLong(K_PLACE, -1L).takeIf { it > 0 },
    )

    private fun defaultUnit() =
        if (Locale.getDefault().country in setOf("US", "LR", "MM")) TempUnit.FAHRENHEIT else TempUnit.CELSIUS

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        name?.let { runCatching { enumValueOf<E>(it) }.getOrNull() } ?: default

    private companion object {
        const val PREFS = "settings"
        const val K_THEME = "theme"
        const val K_UNIT = "unit"
        const val K_WEATHER = "weather"
        const val K_SORT = "sort"
        const val K_MANUAL_BAND = "manual_band"
        const val K_MANUAL_DAY = "manual_band_day"
        const val K_PLACE = "active_place"
    }
}

/**
 * Per-app language. Android 13+ has it built in (and lists the app under system Settings →
 * Languages); older versions get the chosen locale applied to each Activity's context.
 */
object AppLocale {
    private const val PREFS = "locale"
    private const val KEY = "language"

    fun current(context: Context): AppLanguage {
        val tag = if (Build.VERSION.SDK_INT >= 33) {
            val locales = context.getSystemService(LocaleManager::class.java).applicationLocales
            if (locales.isEmpty) null else locales[0].language
        } else {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        }
        return AppLanguage.entries.firstOrNull { it.tag != null && it.tag == tag } ?: AppLanguage.SYSTEM
    }

    fun set(activity: Activity, language: AppLanguage) {
        if (Build.VERSION.SDK_INT >= 33) {
            activity.getSystemService(LocaleManager::class.java).applicationLocales =
                language.tag?.let { LocaleList.forLanguageTags(it) } ?: LocaleList.getEmptyLocaleList()
        } else {
            activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString(KEY, language.tag) }
            activity.recreate()
        }
    }

    /** For Activity.attachBaseContext on Android 12 and older. */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= 33) return base
        val tag = base.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return base
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration).apply { setLocale(locale) }
        return base.createConfigurationContext(config)
    }
}
