package com.mycloset.domain

import com.mycloset.data.SortOrder
import com.mycloset.data.model.Occasion
import com.mycloset.data.model.OutfitSummary
import com.mycloset.data.model.Season
import com.mycloset.data.model.TemperatureBand
import com.mycloset.data.model.Wear
import java.text.Normalizer
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.min
import kotlin.random.Random

/** Closet filters: any value within a category matches; every used category must match. */
data class ClosetFilter(
    val query: String = "",
    val favoritesOnly: Boolean = false,
    val temperatures: Set<TemperatureBand> = emptySet(),
    val seasons: Set<Season> = emptySet(),
    val occasions: Set<Occasion> = emptySet(),
    val tagIds: Set<Long> = emptySet(),
) {
    /** Filters chosen in the filter sheet (search and favorites have their own controls). */
    val sheetCount: Int get() = temperatures.size + seasons.size + occasions.size + tagIds.size
    val isActive: Boolean get() = sheetCount > 0 || favoritesOnly || query.isNotBlank()

    fun matches(o: OutfitSummary, tagNames: Map<Long, String>): Boolean {
        if (favoritesOnly && !o.favorite) return false
        if (temperatures.isNotEmpty() && o.temperatures.none { it in temperatures }) return false
        if (seasons.isNotEmpty() && o.seasons.none { it in seasons }) return false
        if (occasions.isNotEmpty() && o.occasions.none { it in occasions }) return false
        if (tagIds.isNotEmpty() && o.tagIds.none { it in tagIds }) return false
        val q = query.trim().fold()
        if (q.isEmpty()) return true
        return o.name.fold().contains(q) || o.notes.fold().contains(q) ||
            o.tagIds.any { id -> tagNames[id]?.fold()?.contains(q) == true }
    }
}

/** Case- and accent-insensitive form, so "καλοκαιρι" finds "Καλοκαίρι". */
fun String.fold(): String =
    Normalizer.normalize(lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

fun List<OutfitSummary>.sortedBy(order: SortOrder): List<OutfitSummary> = when (order) {
    SortOrder.NEWEST -> sortedByDescending { it.createdAt }
    SortOrder.MOST_WORN -> sortedWith(compareByDescending<OutfitSummary> { it.wornCount }.thenByDescending { it.createdAt })
    SortOrder.LEAST_WORN -> sortedWith(compareBy<OutfitSummary> { it.wornCount }.thenByDescending { it.createdAt })
    SortOrder.RATING -> sortedWith(compareByDescending<OutfitSummary> { it.rating }.thenByDescending { it.wornCount })
    // Longest since last worn first; never-worn outfits lead.
    SortOrder.LAST_WORN -> sortedWith(compareBy<OutfitSummary, LocalDate?>(nullsFirst()) { it.lastWorn }.thenByDescending { it.createdAt })
}

/** Today's pick: outfits that fit the conditions, rested longest and rated highest first. */
object OutfitPicker {

    fun fits(o: OutfitSummary, band: TemperatureBand?, season: Season): Boolean =
        (band == null || o.temperatures.isEmpty() || band in o.temperatures) &&
            (o.seasons.isEmpty() || season in o.seasons)

    /** Tagged for exactly these conditions, not merely untagged. */
    fun fitsExactly(o: OutfitSummary, band: TemperatureBand?, season: Season): Boolean =
        band != null && band in o.temperatures && (o.seasons.isEmpty() || season in o.seasons)

    fun rank(outfits: List<OutfitSummary>, band: TemperatureBand?, season: Season, today: LocalDate): List<OutfitSummary> {
        val fitting = outfits.filter { fits(it, band, season) }.ifEmpty { outfits }
        return fitting.sortedByDescending { score(it, band, season, today) }
    }

    private fun score(o: OutfitSummary, band: TemperatureBand?, season: Season, today: LocalDate): Double {
        val daysRested = o.lastWorn?.let { ChronoUnit.DAYS.between(it, today).toDouble() } ?: 45.0
        val rest = min(daysRested, 45.0) / 45.0
        val rating = if (o.rating == 0) 0.6 else o.rating / 10.0
        val exact = if (fitsExactly(o, band, season)) 0.15 else 0.0
        val favorite = if (o.favorite) 0.08 else 0.0
        val wornRecently = if (daysRested < 2) -1.0 else 0.0
        // Varies the order of close scores from day to day, but stays stable within a day.
        val jitter = Random(today.toEpochDay() * 7919 + o.id).nextDouble() * 0.12
        return rest * 0.55 + rating * 0.3 + exact + favorite + wornRecently + jitter
    }
}

enum class StatsPeriod(val days: Long?) { DAYS_30(30), DAYS_90(90), YEAR(365), ALL(null) }

data class Stats(
    val outfitCount: Int,
    val wearCount: Int,
    val averageRating: Double?,
    val mostWorn: List<Pair<OutfitSummary, Int>>,
    val bySeason: Map<Season, Int>,
    val byOccasion: Map<Occasion, Int>,
    val neverWorn: List<OutfitSummary>,
)

fun computeStats(
    outfits: List<OutfitSummary>,
    wears: List<Wear>,
    period: StatsPeriod,
    today: LocalDate,
    southernHemisphere: Boolean = false,
): Stats {
    val from = period.days?.let { today.minusDays(it - 1) }
    val inPeriod = if (from == null) wears else wears.filter { !it.day.isBefore(from) }
    val byId = outfits.associateBy { it.id }
    val counts = inPeriod.groupingBy { it.outfitId }.eachCount()
    val rated = outfits.filter { it.rating > 0 }
    return Stats(
        outfitCount = outfits.size,
        wearCount = inPeriod.size,
        averageRating = rated.takeIf { it.isNotEmpty() }?.map { it.rating / 2.0 }?.average(),
        mostWorn = counts.entries
            .mapNotNull { (id, n) -> byId[id]?.let { it to n } }
            .sortedWith(compareByDescending<Pair<OutfitSummary, Int>> { it.second }.thenBy { it.first.name })
            .take(5),
        bySeason = Season.entries.associateWith { s ->
            inPeriod.count { Season.of(it.day, southernHemisphere) == s }
        },
        byOccasion = Occasion.entries.associateWith { occ ->
            inPeriod.count { w -> byId[w.outfitId]?.occasions?.contains(occ) == true }
        },
        neverWorn = outfits.filter { it.wornCount == 0 }.sortedByDescending { it.createdAt },
    )
}
