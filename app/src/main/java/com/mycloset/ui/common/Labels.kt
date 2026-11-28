package com.mycloset.ui.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Dehaze
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.FilterDrama
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.rounded.Work
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.mycloset.R
import com.mycloset.data.TempUnit
import com.mycloset.data.WeatherCondition
import com.mycloset.data.model.Occasion
import com.mycloset.data.model.Season
import com.mycloset.data.model.TemperatureBand
import java.text.Normalizer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

fun celsiusTo(unit: TempUnit, celsius: Double): Int = when (unit) {
    TempUnit.CELSIUS -> celsius.roundToInt()
    TempUnit.FAHRENHEIT -> (celsius * 9 / 5 + 32).roundToInt()
}

/** "12°" */
fun degrees(unit: TempUnit, celsius: Double): String = "${celsiusTo(unit, celsius)}°"

/** Short range label, e.g. "5–15°" or "Below 41°". */
@Composable
fun TemperatureBand.label(unit: TempUnit): String {
    val min = minC?.let { degrees(unit, it.toDouble()) }
    val max = maxC?.let { degrees(unit, it.toDouble()) }
    return when {
        min == null -> stringResource(R.string.temp_below, max!!)
        max == null -> stringResource(R.string.temp_above, min)
        else -> stringResource(R.string.temp_range, min.removeSuffix("°"), max)
    }
}

/** Range with the unit letter, e.g. "5–15°C". */
@Composable
fun TemperatureBand.labelWithUnit(unit: TempUnit): String =
    label(unit) + if (unit == TempUnit.CELSIUS) "C" else "F"

@Composable
fun TemperatureBand.name(): String = stringResource(
    when (this) {
        TemperatureBand.COLD -> R.string.temp_name_cold
        TemperatureBand.COOL -> R.string.temp_name_cool
        TemperatureBand.WARM -> R.string.temp_name_warm
        TemperatureBand.HOT -> R.string.temp_name_hot
    },
)

val TemperatureBand.icon: ImageVector
    get() = when (this) {
        TemperatureBand.COLD -> Icons.Rounded.AcUnit
        TemperatureBand.COOL -> Icons.Rounded.Air
        TemperatureBand.WARM -> Icons.Rounded.WbTwilight
        TemperatureBand.HOT -> Icons.Rounded.WbSunny
    }

@Composable
fun Season.label(): String = stringResource(
    when (this) {
        Season.WINTER -> R.string.season_winter
        Season.SPRING -> R.string.season_spring
        Season.SUMMER -> R.string.season_summer
        Season.AUTUMN -> R.string.season_autumn
    },
)

val Season.icon: ImageVector
    get() = when (this) {
        Season.WINTER -> Icons.Rounded.AcUnit
        Season.SPRING -> Icons.Rounded.LocalFlorist
        Season.SUMMER -> Icons.Rounded.WbSunny
        Season.AUTUMN -> Icons.Rounded.Eco
    }

@Composable
fun Occasion.label(): String = stringResource(
    when (this) {
        Occasion.CASUAL -> R.string.occasion_casual
        Occasion.EXERCISE -> R.string.occasion_exercise
        Occasion.SEMI_FORMAL -> R.string.occasion_semi_formal
        Occasion.FORMAL -> R.string.occasion_formal
    },
)

val Occasion.icon: ImageVector
    get() = when (this) {
        Occasion.CASUAL -> Icons.Rounded.LocalCafe
        Occasion.EXERCISE -> Icons.Rounded.FitnessCenter
        Occasion.SEMI_FORMAL -> Icons.Rounded.Work
        Occasion.FORMAL -> Icons.Rounded.Diamond
    }

@Composable
fun WeatherCondition.label(): String = stringResource(
    when (this) {
        WeatherCondition.CLEAR -> R.string.weather_clear
        WeatherCondition.PARTLY_CLOUDY -> R.string.weather_partly_cloudy
        WeatherCondition.CLOUDY -> R.string.weather_cloudy
        WeatherCondition.FOG -> R.string.weather_fog
        WeatherCondition.DRIZZLE -> R.string.weather_drizzle
        WeatherCondition.RAIN -> R.string.weather_rain
        WeatherCondition.SNOW -> R.string.weather_snow
        WeatherCondition.THUNDER -> R.string.weather_thunder
    },
)

fun WeatherCondition.icon(isDay: Boolean): ImageVector = when (this) {
    WeatherCondition.CLEAR -> if (isDay) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay
    WeatherCondition.PARTLY_CLOUDY -> Icons.Rounded.FilterDrama
    WeatherCondition.CLOUDY -> Icons.Rounded.Cloud
    WeatherCondition.FOG -> Icons.Rounded.Dehaze
    WeatherCondition.DRIZZLE -> Icons.Rounded.Grain
    WeatherCondition.RAIN -> Icons.Rounded.Umbrella
    WeatherCondition.SNOW -> Icons.Rounded.AcUnit
    WeatherCondition.THUNDER -> Icons.Rounded.Thunderstorm
}

/** "Seasons · occasions" line under a card, e.g. "Autumn · Casual". */
@Composable
fun metaLine(seasons: Set<Season>, occasions: Set<Occasion>): String {
    val season = when {
        seasons.size == Season.entries.size -> stringResource(R.string.all_year)
        else -> seasons.sortedBy { it.ordinal }.map { it.label() }.joinToString(", ")
    }
    val occasion = occasions.sortedBy { it.ordinal }.firstOrNull()?.label()
    return listOfNotNull(season.ifEmpty { null }, occasion).joinToString(" · ")
}

@Composable
fun relativeDay(date: LocalDate, today: LocalDate = LocalDate.now()): String {
    val days = ChronoUnit.DAYS.between(date, today).toInt()
    return when {
        days <= 0 -> stringResource(R.string.relative_today)
        days == 1 -> stringResource(R.string.relative_yesterday)
        days < 14 -> pluralStringResource(R.plurals.relative_days, days, days)
        days < 60 -> (days / 7).let { pluralStringResource(R.plurals.relative_weeks, it, it) }
        days < 365 -> (days / 30).let { pluralStringResource(R.plurals.relative_months, it, it) }
        else -> mediumDate(date)
    }
}

fun mediumDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault()))

/**
 * Small-caps labels. Greek capitals drop their accents ("Προτιμήσεις" → "ΠΡΟΤΙΜΗΣΕΙΣ"),
 * which plain uppercase() doesn't do.
 */
fun String.eyebrowCase(): String {
    val upper = uppercase(Locale.getDefault())
    val decomposed = Normalizer.normalize(upper, Normalizer.Form.NFD).replace("́", "")
    return Normalizer.normalize(decomposed, Normalizer.Form.NFC)
}

/** "4" or "4.5" ("4,5" in Greek) from a half-star rating. */
fun formatStars(halves: Int): String =
    if (halves % 2 == 0) "${halves / 2}" else String.format(Locale.getDefault(), "%.1f", halves / 2f)
